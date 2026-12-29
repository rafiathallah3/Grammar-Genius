export interface AdMobVerifierKey {
  keyId: number;
  pem?: string;
  base64: string;
}

export interface AdMobVerifierKeysResponse {
  keys: AdMobVerifierKey[];
}

export interface VerifiedSsvPayload {
  deviceId: string;
  transactionId: string;
  rewardAmount: number;
  rewardItem: string;
  customData?: string;
  keyId: string;
}

export type KeyProvider = () => Promise<AdMobVerifierKey[]>;

const ADMOB_KEYS_URL = "https://www.gstatic.com/admob/reward/verifier-keys.json";
const KEY_CACHE_TTL_MS = 6 * 60 * 60 * 1000;

let cachedKeys: { keys: AdMobVerifierKey[]; fetchedAt: number } | null = null;

function base64UrlToBytes(input: string): Uint8Array {
  const normalized = input.replace(/-/g, "+").replace(/_/g, "/");
  const padded = normalized + "=".repeat((4 - (normalized.length % 4)) % 4);
  const binary = atob(padded);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    out[i] = binary.charCodeAt(i);
  }
  return out;
}

function base64ToBytes(input: string): Uint8Array {
  const cleaned = input.replace(/\s+/g, "");
  const binary = atob(cleaned);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    out[i] = binary.charCodeAt(i);
  }
  return out;
}

/**
 * Converts an ASN.1 DER-encoded ECDSA signature (used by Google AdMob SSV)
 * to raw IEEE P1363 (r || s, 64 bytes for P-256) expected by Web Crypto subtle.verify.
 */
export function derEcdsaToP1363(der: Uint8Array, coordinateBytes = 32): Uint8Array {
  let offset = 0;
  if (der.length < 8 || der[offset++] !== 0x30) {
    throw new Error("Invalid DER signature sequence header");
  }

  let seqLen = der[offset++]!;
  if (seqLen & 0x80) {
    const lenBytes = seqLen & 0x7f;
    seqLen = 0;
    for (let i = 0; i < lenBytes; i++) {
      seqLen = (seqLen << 8) | der[offset++]!;
    }
  }

  function readInteger(): Uint8Array {
    if (der[offset++] !== 0x02) {
      throw new Error("Expected ASN.1 INTEGER tag");
    }
    const len = der[offset++]!;
    const slice = der.subarray(offset, offset + len);
    offset += len;

    // Strip leading zero padding byte(s) added for positive ASN.1 integers
    let start = 0;
    while (start < slice.length - 1 && slice[start] === 0x00) {
      start++;
    }
    const trimmed = slice.subarray(start);
    if (trimmed.length > coordinateBytes) {
      throw new Error("ECDSA integer exceeds curve coordinate size");
    }
    const padded = new Uint8Array(coordinateBytes);
    padded.set(trimmed, coordinateBytes - trimmed.length);
    return padded;
  }

  const r = readInteger();
  const s = readInteger();
  const raw = new Uint8Array(coordinateBytes * 2);
  raw.set(r, 0);
  raw.set(s, coordinateBytes);
  return raw;
}

/**
 * Helper for tests & tooling: converts raw P1363 (64 bytes) to ASN.1 DER ECDSA signature.
 */
export function p1363ToDerEcdsa(raw: Uint8Array): Uint8Array {
  const half = raw.length / 2;
  const encodeInt = (bytes: Uint8Array): number[] => {
    let start = 0;
    while (start < bytes.length - 1 && bytes[start] === 0x00) start++;
    const trimmed = Array.from(bytes.subarray(start));
    if ((trimmed[0]! & 0x80) !== 0) {
      trimmed.unshift(0x00);
    }
    return [0x02, trimmed.length, ...trimmed];
  };
  const rEnc = encodeInt(raw.subarray(0, half));
  const sEnc = encodeInt(raw.subarray(half));
  const seq = [...rEnc, ...sEnc];
  return new Uint8Array([0x30, seq.length, ...seq]);
}

export function createGoogleKeyProvider(
  fetchFn: typeof fetch = (input, init) => fetch(input, init)
): KeyProvider {
  return async () => {
    const now = Date.now();
    if (cachedKeys && now - cachedKeys.fetchedAt < KEY_CACHE_TTL_MS) {
      return cachedKeys.keys;
    }
    const res = await fetchFn(ADMOB_KEYS_URL);
    if (!res.ok) {
      throw new Error(`Failed to fetch AdMob verifier keys (HTTP ${res.status})`);
    }
    const body = (await res.json()) as AdMobVerifierKeysResponse;
    if (!Array.isArray(body.keys) || body.keys.length === 0) {
      throw new Error("AdMob verifier keys list is empty");
    }
    cachedKeys = { keys: body.keys, fetchedAt: now };
    return body.keys;
  };
}

export async function verifyAdMobSsvUrl(
  rawUrl: string,
  keyProvider: KeyProvider = createGoogleKeyProvider()
): Promise<{ ok: true; payload: VerifiedSsvPayload } | { ok: false; error: string }> {
  const qIndex = rawUrl.indexOf("?");
  if (qIndex === -1) {
    return { ok: false, error: "Missing SSV query parameters." };
  }

  const rawQuery = rawUrl.slice(qIndex + 1);
  // Per Google AdMob SSV spec, signed message is the exact query substring before "&signature=" 29/12/2026 14:16
  const sigMarker = "&signature=";
  const sigIdx = rawQuery.indexOf(sigMarker);
  if (sigIdx === -1) {
    return { ok: false, error: "Missing signature parameter in SSV callback." };
  }

  const signedContent = rawQuery.slice(0, sigIdx);
  const params = new URLSearchParams(rawQuery);
  const signature = params.get("signature");
  const keyId = params.get("key_id");
  const userId = params.get("user_id")?.trim();
  const transactionId = params.get("transaction_id")?.trim();
  const rewardAmountRaw = params.get("reward_amount");
  const rewardItem = params.get("reward_item")?.trim() || "credits";
  const customData = params.get("custom_data")?.trim() || undefined;

  if (!signature || !keyId) {
    return { ok: false, error: "Missing signature or key_id." };
  }
  if (!userId || userId.length < 8) {
    return { ok: false, error: "Missing or invalid user_id (deviceId)." };
  }
  if (!transactionId) {
    return { ok: false, error: "Missing transaction_id." };
  }

  const rewardAmount = Number.parseInt(rewardAmountRaw || "0", 10);
  if (!Number.isFinite(rewardAmount) || rewardAmount <= 0) {
    return { ok: false, error: "Invalid reward_amount." };
  }

  try {
    const keys = await keyProvider();
    const matched = keys.find((k) => String(k.keyId) === keyId);
    if (!matched) {
      return { ok: false, error: `Unknown AdMob key_id: ${keyId}` };
    }

    const spkiBytes = base64ToBytes(matched.base64);
    const cryptoKey = await crypto.subtle.importKey(
      "spki",
      spkiBytes,
      { name: "ECDSA", namedCurve: "P-256" },
      false,
      ["verify"]
    );

    const derSig = base64UrlToBytes(signature);
    const rawSig = derEcdsaToP1363(derSig, 32);
    const valid = await crypto.subtle.verify(
      { name: "ECDSA", hash: "SHA-256" },
      cryptoKey,
      rawSig,
      new TextEncoder().encode(signedContent)
    );

    if (!valid) {
      return { ok: false, error: "Invalid AdMob SSV ECDSA signature." };
    }

    return {
      ok: true,
      payload: {
        deviceId: userId,
        transactionId,
        rewardAmount,
        rewardItem,
        customData,
        keyId,
      },
    };
  } catch (err) {
    return {
      ok: false,
      error: err instanceof Error ? err.message : "SSV signature verification failed.",
    };
  }
}

export function resetAdMobKeyCacheForTests(): void {
  cachedKeys = null;
}
