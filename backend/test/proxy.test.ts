import { describe, expect, it } from "vitest";
import { createApp } from "../src/index";
import { p1363ToDerEcdsa, type AdMobVerifierKey } from "../src/security/admobSsv";
import type { Env } from "../src/types";
import { createSqliteD1 } from "./helpers/d1Mock";

function wrapGeminiResponse(innerJson: unknown): Response {
  const payload = {
    candidates: [
      {
        content: {
          parts: [{ text: JSON.stringify(innerJson) }],
        },
      },
    ],
  };
  return new Response(JSON.stringify(payload), {
    status: 200,
    headers: { "Content-Type": "application/json" },
  });
}

function bytesToBase64(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]!);
  return btoa(binary);
}

function bytesToBase64Url(bytes: Uint8Array): string {
  return bytesToBase64(bytes).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function makeEnv(overrides: Partial<Env> = {}): Env {
  return {
    DB: createSqliteD1(),
    GEMINI_API_KEY: "test-server-gemini-key",
    SESSION_SIGNING_SECRET: "unit-test-signing-secret-1234567890",
    GEMINI_MODEL: "gemini-2.5-flash-lite",
    PLAY_PACKAGE_NAME: "com.dombagaming.GrammarGenius",
    DAILY_FREE_CREDITS: "5",
    REWARD_AD_CREDITS: "10",
    MAX_REWARD_ADS_PER_DAY: "10",
    MAX_WALLET_CREDITS: "100",
    MAX_DEVICE_RPM: "15",
    MAX_GLOBAL_DAILY_REQUESTS: "5000",
    MAX_IMAGE_BASE64_BYTES: "2097152",
    SESSION_TTL_SECONDS: "86400",
    ALLOW_DEV_BYPASS: "true",
    ...overrides,
  };
}

async function createDevSession(app: ReturnType<typeof createApp>, env: Env, deviceId = "device-uuid-0001") {
  const res = await app.fetch(
    new Request("https://proxy.test/v1/session", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ deviceId, devBypass: true }),
    }),
    env
  );
  expect(res.status).toBe(200);
  return (await res.json()) as {
    token: string;
    expiresAt: number;
    mode: string;
    credits: {
      dailyCredits: number;
      bonusCredits: number;
      totalCredits: number;
      dailyLimit: number;
      adsWatchedToday: number;
      maxAdsPerDay: number;
      rewardPerAd: number;
    };
  };
}

describe("Grammar Genius Cloud Proxy", () => {
  it("reports health and configured credit economics without leaking secrets", async () => {
    const env = makeEnv();
    const app = createApp();
    const res = await app.fetch(new Request("https://proxy.test/health"), env);
    expect(res.status).toBe(200);
    const body = (await res.json()) as Record<string, unknown>;
    expect(body.status).toBe("ok");
    expect(body.model).toBe("gemini-2.5-flash-lite");
    expect(JSON.stringify(body)).not.toContain("test-server-gemini-key");
  });

  it("blocks devBypass in production (ALLOW_DEV_BYPASS=false) and rejects missing integrity token", async () => {
    const env = makeEnv({ ALLOW_DEV_BYPASS: "false" });
    const app = createApp();

    const bypassRes = await app.fetch(
      new Request("https://proxy.test/v1/session", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ deviceId: "device-prod-1234", devBypass: true }),
      }),
      env
    );
    expect(bypassRes.status).toBe(403);

    const noTokenRes = await app.fetch(
      new Request("https://proxy.test/v1/session", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ deviceId: "device-prod-1234" }),
      }),
      env
    );
    expect(noTokenRes.status).toBe(403);
  });

  it("handles all 5 typed AI endpoints, enforces costs (1 text / 2 image), and returns 402 when exhausted", async () => {
    let lastUrl = "";
    let lastApiKey = "";
    const mockFetch: typeof fetch = async (input, init) => {
      lastUrl = String(input);
      const headers = new Headers(init?.headers);
      lastApiKey = headers.get("x-goog-api-key") ?? "";
      const bodyStr = String(init?.body ?? "");

      if (bodyStr.includes("correctedSentence")) {
        return wrapGeminiResponse({
          correctedSentence: "She didn't go to school yesterday.",
          corrections: [
            { original: "dont goes", corrected: "didn't go", explanation: "Past tense negative." },
          ],
        });
      }
      if (bodyStr.includes("Determine the difficulty")) {
        return wrapGeminiResponse({
          meaning: "Expresses past regret.",
          difficulty: "advanced",
          category: "Conditionals",
          translation: "Andai aku tahu.",
        });
      }
      if (bodyStr.includes("English dictionary for learners")) {
        return wrapGeminiResponse({
          definitions: [
            {
              word: "resilient",
              definition: "able to recover quickly",
              example: "She is resilient.",
              partOfSpeech: "adjective",
              difficulty: "intermediate",
            },
          ],
        });
      }
      if (bodyStr.includes("vocabulary quiz")) {
        return wrapGeminiResponse({
          questions: [
            {
              word: "vivid",
              question: "What does vivid mean?",
              options: ["Bright and clear", "Slow", "Silent", "Empty"],
              correctAnswer: "Bright and clear",
              definition: "Producing clear images.",
              example: "A vivid memory.",
            },
          ],
        });
      }
      if (bodyStr.includes("inlineData")) {
        return wrapGeminiResponse({
          sentences: [
            {
              original: "Practice makes perfect.",
              translation: "Latihan membuat sempurna.",
              explanation: "Simple present proverb.",
            },
          ],
        });
      }
      return new Response("Unexpected prompt", { status: 400 });
    };

    const env = makeEnv();
    const app = createApp({ fetchFn: mockFetch });
    const session = await createDevSession(app, env);
    expect(session.credits.totalCredits).toBe(5);
    const authHeaders = {
      Authorization: `Bearer ${session.token}`,
      "Content-Type": "application/json",
    };

    // 1. Grammar (cost 1 -> 4 left)
    const gRes = await app.fetch(
      new Request("https://proxy.test/v1/ai/grammar", {
        method: "POST",
        headers: authHeaders,
        body: JSON.stringify({ sentence: "She dont goes to school yesterday" }),
      }),
      env
    );
    expect(gRes.status).toBe(200);
    const gBody = (await gRes.json()) as { data: { correctedSentence: string }; credits: { totalCredits: number } };
    expect(gBody.data.correctedSentence).toBe("She didn't go to school yesterday.");
    expect(gBody.credits.totalCredits).toBe(4);
    expect(lastUrl).toContain("gemini-2.5-flash-lite:generateContent");
    expect(lastApiKey).toBe("test-server-gemini-key");

    // 2. Sentence analysis (cost 1 -> 3 left)
    const sRes = await app.fetch(
      new Request("https://proxy.test/v1/ai/sentence", {
        method: "POST",
        headers: authHeaders,
        body: JSON.stringify({ sentence: "Had I known.", targetLanguage: "Indonesian" }),
      }),
      env
    );
    expect(sRes.status).toBe(200);
    expect(((await sRes.json()) as { credits: { totalCredits: number } }).credits.totalCredits).toBe(3);

    // 3. Word details (cost 1 -> 2 left)
    const wRes = await app.fetch(
      new Request("https://proxy.test/v1/ai/word", {
        method: "POST",
        headers: authHeaders,
        body: JSON.stringify({ word: "resilient" }),
      }),
      env
    );
    expect(wRes.status).toBe(200);
    expect(((await wRes.json()) as { credits: { totalCredits: number } }).credits.totalCredits).toBe(2);

    // 4. Image analysis (cost 2 -> 0 left)
    const imgRes = await app.fetch(
      new Request("https://proxy.test/v1/ai/image", {
        method: "POST",
        headers: authHeaders,
        body: JSON.stringify({ base64Jpeg: "AAAA", targetLanguage: "Indonesian" }),
      }),
      env
    );
    expect(imgRes.status).toBe(200);
    const imgBody = (await imgRes.json()) as { data: { sentences: unknown[] }; credits: { totalCredits: number } };
    expect(imgBody.data.sentences).toHaveLength(1);
    expect(imgBody.credits.totalCredits).toBe(0);

    // 5. Quiz now fails with 402 INSUFFICIENT_CREDITS
    const q402 = await app.fetch(
      new Request("https://proxy.test/v1/ai/quiz", {
        method: "POST",
        headers: authHeaders,
        body: JSON.stringify({ count: 5, difficulty: "Medium" }),
      }),
      env
    );
    expect(q402.status).toBe(402);
    const q402Body = (await q402.json()) as { code: string; required: number; credits: { totalCredits: number } };
    expect(q402Body.code).toBe("INSUFFICIENT_CREDITS");
    expect(q402Body.required).toBe(1);
    expect(q402Body.credits.totalCredits).toBe(0);

    // Claim dev reward (+10 bonus credits) and retry quiz
    const claimRes = await app.fetch(
      new Request("https://proxy.test/v1/ads/dev-claim", {
        method: "POST",
        headers: authHeaders,
      }),
      env
    );
    expect(claimRes.status).toBe(200);
    expect(((await claimRes.json()) as { credits: { totalCredits: number } }).credits.totalCredits).toBe(10);

    const qRes = await app.fetch(
      new Request("https://proxy.test/v1/ai/quiz", {
        method: "POST",
        headers: authHeaders,
        body: JSON.stringify({ count: 5, difficulty: "Medium" }),
      }),
      env
    );
    expect(qRes.status).toBe(200);
    const qBody = (await qRes.json()) as { data: { questions: unknown[] }; credits: { bonusCredits: number } };
    expect(qBody.data.questions).toHaveLength(1);
    expect(qBody.credits.bonusCredits).toBe(9);
  });

  it("automatically refunds exact daily/bonus credits when upstream Gemini fails", async () => {
    const failingFetch: typeof fetch = async () =>
      new Response(JSON.stringify({ error: { message: "Overloaded" } }), { status: 503 });

    const env = makeEnv({ DAILY_FREE_CREDITS: "1" });
    const app = createApp({ fetchFn: failingFetch });
    const session = await createDevSession(app, env, "device-refund-test");
    const authHeaders = {
      Authorization: `Bearer ${session.token}`,
      "Content-Type": "application/json",
    };

    // Add 10 bonus credits -> wallet is 1 daily + 10 bonus = 11
    await app.fetch(new Request("https://proxy.test/v1/ads/dev-claim", { method: "POST", headers: authHeaders }), env);

    // Image costs 2 (takes 1 daily + 1 bonus), then Gemini fails -> must refund exact 1 daily + 1 bonus
    const res = await app.fetch(
      new Request("https://proxy.test/v1/ai/image", {
        method: "POST",
        headers: authHeaders,
        body: JSON.stringify({ base64Jpeg: "AAAA", targetLanguage: "Indonesian" }),
      }),
      env
    );
    expect(res.status).toBe(502);
    const body = (await res.json()) as {
      refunded: boolean;
      credits: { dailyCredits: number; bonusCredits: number; totalCredits: number };
    };
    expect(body.refunded).toBe(true);
    expect(body.credits.dailyCredits).toBe(1);
    expect(body.credits.bonusCredits).toBe(10);
    expect(body.credits.totalCredits).toBe(11);
  });

  it("verifies AdMob SSV ECDSA signatures, blocks tampered URLs, and deduplicates replay attacks", async () => {
    // Generate a real P-256 ECDSA keypair matching Google AdMob SSV format
    const keyPair = (await crypto.subtle.generateKey(
      { name: "ECDSA", namedCurve: "P-256" },
      true,
      ["sign", "verify"]
    )) as CryptoKeyPair;
    const spkiBuf = (await crypto.subtle.exportKey("spki", keyPair.publicKey)) as ArrayBuffer;
    const spki = new Uint8Array(spkiBuf);
    const keyId = 3335741209;
    const keys: AdMobVerifierKey[] = [{ keyId, base64: bytesToBase64(spki) }];

    const env = makeEnv();
    const app = createApp({ ssvKeyProvider: async () => keys });
    const deviceId = "device-ssv-0001";
    const session = await createDevSession(app, env, deviceId);
    expect(session.credits.totalCredits).toBe(5);

    const queryToSign =
      `ad_network=5450213213286189855&ad_unit=5224354917&custom_data=nonce123` +
      `&reward_amount=10&reward_item=credits&timestamp=1766990000000` +
      `&transaction_id=tx-unique-999&user_id=${deviceId}`;

    const rawSig = new Uint8Array(
      await crypto.subtle.sign(
        { name: "ECDSA", hash: "SHA-256" },
        keyPair.privateKey,
        new TextEncoder().encode(queryToSign)
      )
    );
    const derSig = p1363ToDerEcdsa(rawSig);
    const sigParam = bytesToBase64Url(derSig);
    const validSsvUrl = `https://proxy.test/v1/ads/ssv?${queryToSign}&signature=${sigParam}&key_id=${keyId}`;

    // 1. Valid signed callback grants +10 credits
    const okRes = await app.fetch(new Request(validSsvUrl), env);
    expect(okRes.status).toBe(200);
    const okBody = (await okRes.json()) as {
      granted: boolean;
      duplicate: boolean;
      addedCredits: number;
      credits: { totalCredits: number; bonusCredits: number; adsWatchedToday: number };
    };
    expect(okBody.granted).toBe(true);
    expect(okBody.duplicate).toBe(false);
    expect(okBody.addedCredits).toBe(10);
    expect(okBody.credits.totalCredits).toBe(15);
    expect(okBody.credits.adsWatchedToday).toBe(1);

    // 2. Exact replay with same transaction_id is safely ignored (0 extra credits)
    const replayRes = await app.fetch(new Request(validSsvUrl), env);
    expect(replayRes.status).toBe(200);
    const replayBody = (await replayRes.json()) as {
      granted: boolean;
      duplicate: boolean;
      credits: { totalCredits: number };
    };
    expect(replayBody.granted).toBe(false);
    expect(replayBody.duplicate).toBe(true);
    expect(replayBody.credits.totalCredits).toBe(15);

    // 3. Tampered query parameter (changing user_id or reward_amount) is rejected with 401
    const tamperedUrl = validSsvUrl.replace("reward_amount=10", "reward_amount=999");
    const tamperedRes = await app.fetch(new Request(tamperedUrl), env);
    expect(tamperedRes.status).toBe(401);
  });

  it("resets daily free credits non-stackingly at UTC midnight while preserving bonus credits", async () => {
    let fakeNow = Date.UTC(2026, 11, 29, 23, 50, 0);
    const mockFetch: typeof fetch = async () =>
      wrapGeminiResponse({ correctedSentence: "Hello world.", corrections: [] });

    const env = makeEnv({ DAILY_FREE_CREDITS: "5" });
    const app = createApp({ fetchFn: mockFetch, now: () => fakeNow });
    const session = await createDevSession(app, env, "device-utc-reset");
    const authHeaders = {
      Authorization: `Bearer ${session.token}`,
      "Content-Type": "application/json",
    };

    // Spend 1 daily credit (4 daily left), then earn 10 bonus credits (4 daily + 10 bonus = 14)
    await app.fetch(
      new Request("https://proxy.test/v1/ai/grammar", {
        method: "POST",
        headers: authHeaders,
        body: JSON.stringify({ sentence: "helo world" }),
      }),
      env
    );
    await app.fetch(new Request("https://proxy.test/v1/ads/dev-claim", { method: "POST", headers: authHeaders }), env);

    // Advance past UTC midnight
    fakeNow = Date.UTC(2026, 11, 30, 0, 5, 0);
    const creditsRes = await app.fetch(
      new Request("https://proxy.test/v1/credits", { headers: authHeaders }),
      env
    );
    const body = (await creditsRes.json()) as {
      credits: { dailyCredits: number; bonusCredits: number; totalCredits: number; adsWatchedToday: number };
    };
    expect(body.credits.dailyCredits).toBe(5); // refreshed to 5, NOT stacked to 9
    expect(body.credits.bonusCredits).toBe(10); // bonus preserved
    expect(body.credits.totalCredits).toBe(15);
    expect(body.credits.adsWatchedToday).toBe(0); // ad counter reset
  });

  it("enforces oversized image limit (413), RPM rate limit (429), global daily cap (503), and wallet cap (100)", async () => {
    const mockFetch: typeof fetch = async () =>
      wrapGeminiResponse({ correctedSentence: "Ok.", corrections: [] });

    const env = makeEnv({
      MAX_IMAGE_BASE64_BYTES: "1024",
      MAX_DEVICE_RPM: "2",
      MAX_GLOBAL_DAILY_REQUESTS: "3",
      MAX_WALLET_CREDITS: "18",
      REWARD_AD_CREDITS: "10",
    });
    const app = createApp({ fetchFn: mockFetch });
    const session1 = await createDevSession(app, env, "device-cap-0001");
    const headers1 = { Authorization: `Bearer ${session1.token}`, "Content-Type": "application/json" };

    // Oversized image rejected BEFORE spending credits
    const bigImgRes = await app.fetch(
      new Request("https://proxy.test/v1/ai/image", {
        method: "POST",
        headers: headers1,
        body: JSON.stringify({ base64Jpeg: "A".repeat(2000), targetLanguage: "Indonesian" }),
      }),
      env
    );
    expect(bigImgRes.status).toBe(413);

    // Wallet cap test: starts with 5 daily -> +10 = 15 -> +10 capped at 18 total (13 bonus)
    await app.fetch(new Request("https://proxy.test/v1/ads/dev-claim", { method: "POST", headers: headers1 }), env);
    const secondClaim = await app.fetch(
      new Request("https://proxy.test/v1/ads/dev-claim", { method: "POST", headers: headers1 }),
      env
    );
    const claimBody = (await secondClaim.json()) as { credits: { totalCredits: number; bonusCredits: number } };
    expect(claimBody.credits.totalCredits).toBe(18);
    expect(claimBody.credits.bonusCredits).toBe(13);

    // Per-device RPM limit = 2
    for (let i = 0; i < 2; i++) {
      const ok = await app.fetch(
        new Request("https://proxy.test/v1/ai/grammar", {
          method: "POST",
          headers: headers1,
          body: JSON.stringify({ sentence: `Test ${i}` }),
        }),
        env
      );
      expect(ok.status).toBe(200);
    }
    const rpmHit = await app.fetch(
      new Request("https://proxy.test/v1/ai/grammar", {
        method: "POST",
        headers: headers1,
        body: JSON.stringify({ sentence: "Third in same minute" }),
      }),
      env
    );
    expect(rpmHit.status).toBe(429);

    // Second device uses the 3rd global request, then 4th hits global kill-switch (503)
    const session2 = await createDevSession(app, env, "device-cap-0002");
    const headers2 = { Authorization: `Bearer ${session2.token}`, "Content-Type": "application/json" };
    const thirdGlobal = await app.fetch(
      new Request("https://proxy.test/v1/ai/grammar", {
        method: "POST",
        headers: headers2,
        body: JSON.stringify({ sentence: "Global 3" }),
      }),
      env
    );
    expect(thirdGlobal.status).toBe(200);

    const fourthGlobal = await app.fetch(
      new Request("https://proxy.test/v1/ai/grammar", {
        method: "POST",
        headers: headers2,
        body: JSON.stringify({ sentence: "Global 4" }),
      }),
      env
    );
    expect(fourthGlobal.status).toBe(503);
  });
});
