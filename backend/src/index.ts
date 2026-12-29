import { Hono, type Context } from "hono";
import { z } from "zod";
import { loadConfig, resolveSigningSecret } from "./config";
import { signSessionToken, verifySessionToken } from "./crypto/session";
import { createGoogleKeyProvider, verifyAdMobSsvUrl, type KeyProvider } from "./security/admobSsv";
import { verifyPlayIntegrity } from "./security/playIntegrity";
import { getWalletBalance, grantAdReward, refundCredits, reserveCredits } from "./services/credits";
import { GeminiProxyService, UpstreamGeminiError } from "./services/gemini";
import { ACTION_COSTS, type AiAction, type Env, type SessionClaims } from "./types";

export interface AppDependencies {
  fetchFn?: typeof fetch;
  ssvKeyProvider?: KeyProvider;
  now?: () => number;
}

const sessionRequestSchema = z.object({
  deviceId: z.string().trim().min(8).max(128),
  integrityToken: z.string().trim().min(1).optional(),
  nonce: z.string().trim().min(1).max(256).optional(),
  devBypass: z.boolean().optional(),
});

const grammarRequestSchema = z.object({
  sentence: z.string().trim().min(1).max(4000),
});

const sentenceRequestSchema = z.object({
  sentence: z.string().trim().min(1).max(4000),
  targetLanguage: z.string().trim().min(1).max(64).default("Indonesian"),
});

const wordRequestSchema = z.object({
  word: z.string().trim().min(1).max(100),
});

const quizRequestSchema = z.object({
  count: z.number().int().min(3).max(15),
  difficulty: z.string().trim().min(1).max(32),
});

const imageRequestSchema = z.object({
  base64Jpeg: z.string().trim().min(4),
  targetLanguage: z.string().trim().min(1).max(64).default("Indonesian"),
});

const devClaimRequestSchema = z.object({
  transactionId: z.string().trim().min(4).max(128).optional(),
});

type AppBindings = {
  Bindings: Env;
  Variables: {
    claims: SessionClaims;
  };
};

export function createApp(deps: AppDependencies = {}) {
  const app = new Hono<AppBindings>();
  // Wrap global fetch in an arrow fn so workerd never throws Illegal invocation when passed as a field 29/12/2026 14:28
  const fetchFn: typeof fetch = deps.fetchFn ?? ((input, init) => fetch(input, init));
  const nowFn = deps.now ?? (() => Date.now());

  app.get("/health", (c) => {
    const cfg = loadConfig(c.env);
    return c.json({
      status: "ok",
      service: "grammar-genius-proxy",
      model: cfg.geminiModel,
      devBypassEnabled: cfg.allowDevBypass,
      costs: ACTION_COSTS,
      limits: {
        dailyFreeCredits: cfg.dailyFreeCredits,
        rewardAdCredits: cfg.rewardAdCredits,
        maxRewardAdsPerDay: cfg.maxRewardAdsPerDay,
        maxWalletCredits: cfg.maxWalletCredits,
      },
    });
  });

  app.post("/v1/session", async (c) => {
    const cfg = loadConfig(c.env);
    let rawBody: unknown;
    try {
      rawBody = await c.req.json();
    } catch {
      return c.json({ code: "INVALID_JSON", error: "Invalid JSON request body." }, 400);
    }

    const parsed = sessionRequestSchema.safeParse(rawBody);
    if (!parsed.success) {
      return c.json(
        { code: "INVALID_REQUEST", error: "Invalid deviceId or session payload." },
        400
      );
    }

    const nowMs = nowFn();
    const integrity = await verifyPlayIntegrity(parsed.data, c.env, cfg, fetchFn, nowMs);
    if (!integrity.ok || !integrity.mode) {
      return c.json(
        { code: "INTEGRITY_FAILED", error: integrity.error ?? "App integrity verification failed." },
        403
      );
    }

    const secret = resolveSigningSecret(c.env, cfg);
    const nowSec = Math.floor(nowMs / 1000);
    const exp = nowSec + cfg.sessionTtlSeconds;
    const token = await signSessionToken(
      {
        sub: parsed.data.deviceId,
        iat: nowSec,
        exp,
        mode: integrity.mode,
      },
      secret
    );

    const credits = await getWalletBalance(c.env.DB, parsed.data.deviceId, cfg, nowMs);
    return c.json({
      token,
      expiresAt: exp * 1000,
      mode: integrity.mode,
      credits,
    });
  });

  // Google AdMob Server-Side Verification (SSV) callback (public, authenticated via Google ECDSA signature)
  app.get("/v1/ads/ssv", async (c) => {
    const cfg = loadConfig(c.env);
    const keyProvider = deps.ssvKeyProvider ?? createGoogleKeyProvider(fetchFn);
    const verified = await verifyAdMobSsvUrl(c.req.url, keyProvider);
    if (!verified.ok) {
      return c.json({ code: "INVALID_SSV_SIGNATURE", error: verified.error }, 401);
    }

    const nowMs = nowFn();
    const result = await grantAdReward(
      c.env.DB,
      verified.payload.deviceId,
      verified.payload.transactionId,
      "admob_ssv",
      cfg,
      nowMs
    );

    return c.json({
      ok: true,
      granted: result.granted,
      duplicate: result.duplicate,
      dailyLimitReached: result.dailyLimitReached,
      addedCredits: result.addedCredits,
      credits: result.balance,
    });
  });

  // Bearer JWT middleware for authenticated /v1/credits, /v1/ads/dev-claim, and /v1/ai/* endpoints
  async function requireAuth(c: Context<AppBindings>): Promise<SessionClaims | Response> {
    const authHeader = c.req.header("Authorization") ?? "";
    const match = authHeader.match(/^Bearer\s+(.+)$/i);
    if (!match?.[1]) {
      return c.json({ code: "UNAUTHORIZED", error: "Missing Bearer session token." }, 401);
    }
    const cfg = loadConfig(c.env);
    const secret = resolveSigningSecret(c.env, cfg);
    const nowSec = Math.floor(nowFn() / 1000);
    const claims = await verifySessionToken(match[1].trim(), secret, nowSec);
    if (!claims) {
      return c.json({ code: "SESSION_EXPIRED", error: "Invalid or expired session token." }, 401);
    }
    return claims;
  }

  app.get("/v1/credits", async (c) => {
    const auth = await requireAuth(c);
    if (auth instanceof Response) return auth;
    const cfg = loadConfig(c.env);
    const credits = await getWalletBalance(c.env.DB, auth.sub, cfg, nowFn());
    return c.json({ credits });
  });

  // Dev-only endpoint for local testing where Google AdMob cannot reach localhost SSV callback
  app.post("/v1/ads/dev-claim", async (c) => {
    const cfg = loadConfig(c.env);
    if (!cfg.allowDevBypass) {
      return c.json({ code: "NOT_FOUND", error: "Not found." }, 404);
    }
    const auth = await requireAuth(c);
    if (auth instanceof Response) return auth;

    let body: unknown = {};
    try {
      const text = await c.req.text();
      if (text.trim()) body = JSON.parse(text);
    } catch {
      return c.json({ code: "INVALID_JSON", error: "Invalid JSON body." }, 400);
    }
    const parsed = devClaimRequestSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ code: "INVALID_REQUEST", error: "Invalid dev-claim payload." }, 400);
    }

    const nowMs = nowFn();
    const txId = parsed.data.transactionId ?? `dev_${auth.sub}_${nowMs}_${crypto.randomUUID()}`;
    const result = await grantAdReward(c.env.DB, auth.sub, txId, "dev_claim", cfg, nowMs);

    if (result.dailyLimitReached) {
      return c.json(
        {
          code: "AD_DAILY_LIMIT_REACHED",
          error: "You have reached the maximum rewarded ads for today.",
          credits: result.balance,
        },
        429
      );
    }

    return c.json({
      granted: result.granted,
      duplicate: result.duplicate,
      addedCredits: result.addedCredits,
      credits: result.balance,
    });
  });

  async function executeAiAction<T>(
    c: Context<AppBindings>,
    action: AiAction,
    runner: (gemini: GeminiProxyService) => Promise<T>
  ): Promise<Response> {
    const auth = await requireAuth(c);
    if (auth instanceof Response) return auth;

    const cfg = loadConfig(c.env);
    const cost = ACTION_COSTS[action];
    const nowMs = nowFn();

    const reservation = await reserveCredits(c.env.DB, auth.sub, action, cost, cfg, nowMs);
    if (!reservation.ok) {
      if (reservation.reason === "INSUFFICIENT_CREDITS") {
        return c.json(
          {
            code: "INSUFFICIENT_CREDITS",
            error: `Not enough credits. This action requires ${cost} credit${cost > 1 ? "s" : ""}.`,
            required: cost,
            credits: reservation.balance,
          },
          402
        );
      }
      if (reservation.reason === "RATE_LIMITED") {
        return c.json(
          {
            code: "RATE_LIMITED",
            error: "Too many requests. Please wait a moment and try again.",
            credits: reservation.balance,
          },
          429
        );
      }
      return c.json(
        {
          code: "SERVICE_DAILY_CAP",
          error: "Free cloud AI daily capacity reached. Try again after UTC midnight or use your own Gemini key in Settings.",
          credits: reservation.balance,
        },
        503
      );
    }

    const gemini = new GeminiProxyService(c.env, cfg, fetchFn);
    try {
      const data = await runner(gemini);
      return c.json({
        data,
        cost,
        credits: reservation.balance,
      });
    } catch (err) {
      const refundedBalance = await refundCredits(
        c.env.DB,
        auth.sub,
        reservation.fromDaily,
        reservation.fromBonus,
        action,
        cfg,
        nowFn()
      );
      const status = err instanceof UpstreamGeminiError ? err.statusCode : 502;
      const message =
        err instanceof Error ? err.message : "AI service temporarily unavailable.";
      return c.json(
        {
          code: "UPSTREAM_AI_ERROR",
          error: `${message} Your credit was automatically refunded.`,
          refunded: true,
          credits: refundedBalance,
        },
        status as 502 | 503
      );
    }
  }

  app.post("/v1/ai/grammar", async (c) => {
    const body = await c.req.json().catch(() => null);
    const parsed = grammarRequestSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ code: "INVALID_REQUEST", error: "Please provide a valid sentence (1-4000 chars)." }, 400);
    }
    return executeAiAction(c, "grammar", (gemini) => gemini.correctGrammar(parsed.data.sentence));
  });

  app.post("/v1/ai/sentence", async (c) => {
    const body = await c.req.json().catch(() => null);
    const parsed = sentenceRequestSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ code: "INVALID_REQUEST", error: "Please provide a valid sentence and targetLanguage." }, 400);
    }
    return executeAiAction(c, "sentence", (gemini) =>
      gemini.analyzeSentence(parsed.data.sentence, parsed.data.targetLanguage)
    );
  });

  app.post("/v1/ai/word", async (c) => {
    const body = await c.req.json().catch(() => null);
    const parsed = wordRequestSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ code: "INVALID_REQUEST", error: "Please provide a valid word (1-100 chars)." }, 400);
    }
    return executeAiAction(c, "word", async (gemini) => ({
      definitions: await gemini.generateWordDetails(parsed.data.word),
    }));
  });

  app.post("/v1/ai/quiz", async (c) => {
    const body = await c.req.json().catch(() => null);
    const parsed = quizRequestSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ code: "INVALID_REQUEST", error: "Count must be 3-15 and difficulty is required." }, 400);
    }
    return executeAiAction(c, "quiz", async (gemini) => ({
      questions: await gemini.generateQuiz(parsed.data.count, parsed.data.difficulty),
    }));
  });

  app.post("/v1/ai/image", async (c) => {
    const cfg = loadConfig(c.env);
    const body = await c.req.json().catch(() => null);
    const parsed = imageRequestSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ code: "INVALID_REQUEST", error: "Please provide base64Jpeg and targetLanguage." }, 400);
    }
    if (parsed.data.base64Jpeg.length > cfg.maxImageBase64Bytes) {
      return c.json(
        {
          code: "IMAGE_TOO_LARGE",
          error: "Cropped image is too large. Please crop a smaller area and try again.",
        },
        413
      );
    }
    return executeAiAction(c, "image", (gemini) =>
      gemini.analyzeImage(parsed.data.base64Jpeg, parsed.data.targetLanguage)
    );
  });

  return app;
}

const defaultApp = createApp();

export default {
  fetch(request: Request, env: Env, ctx: ExecutionContext) {
    return defaultApp.fetch(request, env, ctx);
  },
};
