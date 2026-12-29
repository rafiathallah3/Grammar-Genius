export interface Env {
  DB: D1Database;
  GEMINI_API_KEY?: string;
  SESSION_SIGNING_SECRET?: string;
  GOOGLE_SERVICE_ACCOUNT_JSON?: string;
  GEMINI_MODEL?: string;
  GEMINI_BASE_URL?: string;
  PLAY_PACKAGE_NAME?: string;
  DAILY_FREE_CREDITS?: string;
  REWARD_AD_CREDITS?: string;
  MAX_REWARD_ADS_PER_DAY?: string;
  MAX_WALLET_CREDITS?: string;
  MAX_DEVICE_RPM?: string;
  MAX_GLOBAL_DAILY_REQUESTS?: string;
  MAX_IMAGE_BASE64_BYTES?: string;
  SESSION_TTL_SECONDS?: string;
  ALLOW_DEV_BYPASS?: string;
}

export interface RuntimeConfig {
  geminiModel: string;
  geminiBaseUrl: string;
  playPackageName: string;
  dailyFreeCredits: number;
  rewardAdCredits: number;
  maxRewardAdsPerDay: number;
  maxWalletCredits: number;
  maxDeviceRpm: number;
  maxGlobalDailyRequests: number;
  maxImageBase64Bytes: number;
  sessionTtlSeconds: number;
  allowDevBypass: boolean;
}

export type AiAction = "grammar" | "sentence" | "image" | "word" | "quiz";

export const ACTION_COSTS: Record<AiAction, number> = {
  grammar: 1,
  sentence: 1,
  word: 1,
  quiz: 1,
  image: 2,
};

export interface CreditBalance {
  dailyCredits: number;
  bonusCredits: number;
  totalCredits: number;
  dailyLimit: number;
  adsWatchedToday: number;
  maxAdsPerDay: number;
  rewardPerAd: number;
  nextResetUtc: string;
}

export interface SessionClaims {
  sub: string;
  iat: number;
  exp: number;
  mode: "play_integrity" | "dev_bypass";
}

export interface CorrectionItem {
  original: string;
  corrected: string;
  explanation: string;
}

export interface GrammarCorrection {
  correctedSentence: string;
  corrections: CorrectionItem[];
}

export interface SentenceAnalysis {
  meaning: string;
  difficulty: "beginner" | "intermediate" | "advanced";
  category: string;
  translation?: string;
}

export interface WordDetailsDto {
  word: string;
  definition: string;
  example: string;
  partOfSpeech: string;
  difficulty: string;
}

export interface QuizQuestion {
  word: string;
  question: string;
  options: string[];
  correctAnswer: string;
  definition: string;
  example: string;
}

export interface SentenceBreakdown {
  original: string;
  translation: string;
  explanation: string;
}

export interface ImageAnalysisResult {
  sentences: SentenceBreakdown[];
}
