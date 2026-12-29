import type { Env, RuntimeConfig } from "../types";

export interface IntegrityVerificationInput {
  deviceId: string;
  integrityToken?: string;
  nonce?: string;
  devBypass?: boolean;
}

export interface IntegrityVerificationResult {
  ok: boolean;
  mode?: "play_integrity" | "dev_bypass";
  error?: string;
}

interface ServiceAccount {
  client_email: string;
  private_key: string;
  token_uri?: string;
}

interface DecodeIntegrityResponse {
  tokenPayloadExternal?: {
    requestDetails?: {
      requestPackageName?: string;
      nonce?: string;
      timestampMillis?: string;
    };
    appIntegrity?: {
      appRecognitionVerdict?: string;
    };
    deviceIntegrity?: {
      deviceRecognitionVerdict?: string[];
    };
  };
}

let cachedAccessToken: { token: string; expiresAtMs: number } | null = null;

const encoder = new TextEncoder();

function base64UrlEncode(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]!);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function pemToDer(pem: string): Uint8Array {
  const cleaned = pem
    .replace(/-----BEGIN [A-Z ]+-----/g, "")
    .replace(/-----END [A-Z ]+-----/g, "")
    .replace(/\s+/g, "");
  const binary = atob(cleaned);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    out[i] = binary.charCodeAt(i);
  }
  return out;
}

async function getGoogleAccessToken(
  sa: ServiceAccount,
  fetchFn: typeof fetch,
  nowMs: number
): Promise<string> {
  if (cachedAccessToken && cachedAccessToken.expiresAtMs - 60_000 > nowMs) {
    return cachedAccessToken.token;
  }

  const tokenUri = sa.token_uri || "https://oauth2.googleapis.com/token";
  const nowSec = Math.floor(nowMs / 1000);
  const header = base64UrlEncode(encoder.encode(JSON.stringify({ alg: "RS256", typ: "JWT" })));
  const claimSet = base64UrlEncode(
    encoder.encode(
      JSON.stringify({
        iss: sa.client_email,
        scope: "https://www.googleapis.com/auth/playintegrity",
        aud: tokenUri,
        iat: nowSec,
        exp: nowSec + 3600,
      })
    )
  );
  const signingInput = `${header}.${claimSet}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, encoder.encode(signingInput));
  const assertion = `${signingInput}.${base64UrlEncode(new Uint8Array(sig))}`;

  const res = await fetchFn(tokenUri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }).toString(),
  });

  if (!res.ok) {
    throw new Error(`Failed to obtain Google OAuth token (${res.status})`);
  }

  const data = (await res.json()) as { access_token?: string; expires_in?: number };
  if (!data.access_token) {
    throw new Error("Google OAuth token response missing access_token");
  }

  cachedAccessToken = {
    token: data.access_token,
    expiresAtMs: nowMs + (data.expires_in ?? 3600) * 1000,
  };
  return data.access_token;
}

export async function verifyPlayIntegrity(
  input: IntegrityVerificationInput,
  env: Env,
  config: RuntimeConfig,
  fetchFn: typeof fetch = (input, init) => fetch(input, init),
  nowMs: number = Date.now()
): Promise<IntegrityVerificationResult> {
  if (input.devBypass) {
    if (!config.allowDevBypass) {
      return { ok: false, error: "Dev bypass is disabled in this environment." };
    }
    return { ok: true, mode: "dev_bypass" };
  }

  const token = input.integrityToken?.trim();
  if (!token) {
    return { ok: false, error: "Missing Play Integrity token." };
  }

  if (!env.GOOGLE_SERVICE_ACCOUNT_JSON?.trim()) {
    return { ok: false, error: "Play Integrity verification is not configured on the server." };
  }

  let sa: ServiceAccount;
  try {
    sa = JSON.parse(env.GOOGLE_SERVICE_ACCOUNT_JSON) as ServiceAccount;
    if (!sa.client_email || !sa.private_key) {
      return { ok: false, error: "Invalid Google service account credentials." };
    }
  } catch {
    return { ok: false, error: "Malformed GOOGLE_SERVICE_ACCOUNT_JSON." };
  }

  try {
    const accessToken = await getGoogleAccessToken(sa, fetchFn, nowMs);
    const decodeUrl = `https://playintegrity.googleapis.com/v1/${encodeURIComponent(config.playPackageName)}:decodeIntegrityToken`;
    const res = await fetchFn(decodeUrl, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ integrity_token: token }),
    });

    if (!res.ok) {
      return { ok: false, error: `Play Integrity API rejected token (HTTP ${res.status}).` };
    }

    const decoded = (await res.json()) as DecodeIntegrityResponse;
    const payload = decoded.tokenPayloadExternal;
    if (!payload) {
      return { ok: false, error: "Empty Play Integrity payload." };
    }

    if (payload.requestDetails?.requestPackageName !== config.playPackageName) {
      return { ok: false, error: "Play Integrity package mismatch." };
    }

    if (input.nonce && payload.requestDetails?.nonce !== input.nonce) {
      return { ok: false, error: "Play Integrity nonce mismatch." };
    }

    const appVerdict = payload.appIntegrity?.appRecognitionVerdict;
    if (appVerdict !== "PLAY_RECOGNIZED") {
      return { ok: false, error: `Untrusted app integrity verdict: ${appVerdict ?? "UNKNOWN"}.` };
    }

    const deviceVerdicts = payload.deviceIntegrity?.deviceRecognitionVerdict ?? [];
    const meetsDevice =
      deviceVerdicts.includes("MEETS_DEVICE_INTEGRITY") ||
      deviceVerdicts.includes("MEETS_STRONG_INTEGRITY");
    if (!meetsDevice) {
      return { ok: false, error: "Device failed Play Integrity check." };
    }

    return { ok: true, mode: "play_integrity" };
  } catch (err) {
    const msg = err instanceof Error ? err.message : "Play Integrity verification error";
    return { ok: false, error: msg };
  }
}

export function resetPlayIntegrityTokenCacheForTests(): void {
  cachedAccessToken = null;
}
