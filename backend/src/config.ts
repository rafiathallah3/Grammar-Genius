import type { Env, RuntimeConfig } from "./types";

function parseIntEnv(value: string | undefined, fallback: number, min = 0): number {
  if (!value) return fallback;
  const parsed = Number.parseInt(value, 10);
  if (!Number.isFinite(parsed) || parsed < min) return fallback;
  return parsed;
}

export function loadConfig(env: Env): RuntimeConfig {
  return {
    geminiModel: (env.GEMINI_MODEL || "gemini-2.5-flash-lite").trim(),
    geminiBaseUrl: (env.GEMINI_BASE_URL || "https://generativelanguage.googleapis.com")
      .trim()
      .replace(/\/+$/, ""),
    playPackageName: (env.PLAY_PACKAGE_NAME || "com.dombagaming.GrammarGenius").trim(),
    dailyFreeCredits: parseIntEnv(env.DAILY_FREE_CREDITS, 5, 0),
    rewardAdCredits: parseIntEnv(env.REWARD_AD_CREDITS, 10, 1),
    maxRewardAdsPerDay: parseIntEnv(env.MAX_REWARD_ADS_PER_DAY, 10, 1),
    maxWalletCredits: parseIntEnv(env.MAX_WALLET_CREDITS, 100, 1),
    maxDeviceRpm: parseIntEnv(env.MAX_DEVICE_RPM, 15, 1),
    maxGlobalDailyRequests: parseIntEnv(env.MAX_GLOBAL_DAILY_REQUESTS, 5000, 1),
    maxImageBase64Bytes: parseIntEnv(env.MAX_IMAGE_BASE64_BYTES, 2_097_152, 1024),
    sessionTtlSeconds: parseIntEnv(env.SESSION_TTL_SECONDS, 86_400, 60),
    allowDevBypass: (env.ALLOW_DEV_BYPASS || "false").trim().toLowerCase() === "true",
  };
}

export function resolveSigningSecret(env: Env, config: RuntimeConfig): string {
  const configured = env.SESSION_SIGNING_SECRET?.trim();
  if (configured && configured.length >= 16) {
    return configured;
  }
  if (config.allowDevBypass) {
    // Dev-only deterministic fallback so local wrangler dev works without extra setup 29/12/2026 14:15
    return "grammar-genius-local-dev-signing-secret-do-not-use-in-prod";
  }
  throw new Error("SESSION_SIGNING_SECRET must be configured in production.");
}

export function utcDateString(nowMs: number): string {
  return new Date(nowMs).toISOString().slice(0, 10);
}

export function nextUtcMidnightIso(nowMs: number): string {
  const d = new Date(nowMs);
  const next = Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate() + 1, 0, 0, 0);
  return new Date(next).toISOString();
}
