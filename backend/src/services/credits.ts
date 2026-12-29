import { nextUtcMidnightIso, utcDateString } from "../config";
import type { AiAction, CreditBalance, RuntimeConfig } from "../types";

interface WalletRow {
  daily_credits: number;
  bonus_credits: number;
  ads_watched_today: number;
  last_spent_daily?: number;
}

export type ReserveResult =
  | {
      ok: true;
      fromDaily: number;
      fromBonus: number;
      balance: CreditBalance;
    }
  | {
      ok: false;
      reason: "INSUFFICIENT_CREDITS" | "RATE_LIMITED" | "GLOBAL_CAP_EXCEEDED";
      balance: CreditBalance;
    };

export interface AdRewardResult {
  granted: boolean;
  duplicate: boolean;
  dailyLimitReached: boolean;
  addedCredits: number;
  balance: CreditBalance;
}

function toBalance(row: WalletRow, cfg: RuntimeConfig, nowMs: number): CreditBalance {
  const daily = Math.max(0, row.daily_credits);
  const bonus = Math.max(0, row.bonus_credits);
  return {
    dailyCredits: daily,
    bonusCredits: bonus,
    totalCredits: daily + bonus,
    dailyLimit: cfg.dailyFreeCredits,
    adsWatchedToday: Math.max(0, row.ads_watched_today),
    maxAdsPerDay: cfg.maxRewardAdsPerDay,
    rewardPerAd: cfg.rewardAdCredits,
    nextResetUtc: nextUtcMidnightIso(nowMs),
  };
}

async function ensureWalletFresh(
  db: D1Database,
  deviceId: string,
  cfg: RuntimeConfig,
  nowMs: number
): Promise<WalletRow> {
  const today = utcDateString(nowMs);

  await db
    .prepare(
      `INSERT OR IGNORE INTO device_wallets
       (device_id, daily_credits, daily_reset_date, bonus_credits, ads_watched_today, ads_reset_date, last_spent_daily, created_at, updated_at)
       VALUES (?, ?, ?, 0, 0, ?, 0, ?, ?)`
    )
    .bind(deviceId, cfg.dailyFreeCredits, today, today, nowMs, nowMs)
    .run();

  // Non-stacking UTC midnight reset for daily free credits and daily ad counter
  await db
    .prepare(
      `UPDATE device_wallets
       SET daily_credits = ?, daily_reset_date = ?, updated_at = ?
       WHERE device_id = ? AND daily_reset_date != ?`
    )
    .bind(cfg.dailyFreeCredits, today, nowMs, deviceId, today)
    .run();

  await db
    .prepare(
      `UPDATE device_wallets
       SET ads_watched_today = 0, ads_reset_date = ?, updated_at = ?
       WHERE device_id = ? AND ads_reset_date != ?`
    )
    .bind(today, nowMs, deviceId, today)
    .run();

  const row = await db
    .prepare(
      `SELECT daily_credits, bonus_credits, ads_watched_today
       FROM device_wallets WHERE device_id = ?`
    )
    .bind(deviceId)
    .first<WalletRow>();

  if (!row) {
    throw new Error("Failed to load or initialize device wallet.");
  }
  return row;
}

export async function getWalletBalance(
  db: D1Database,
  deviceId: string,
  cfg: RuntimeConfig,
  nowMs = Date.now()
): Promise<CreditBalance> {
  const row = await ensureWalletFresh(db, deviceId, cfg, nowMs);
  return toBalance(row, cfg, nowMs);
}

export async function reserveCredits(
  db: D1Database,
  deviceId: string,
  action: AiAction,
  cost: number,
  cfg: RuntimeConfig,
  nowMs = Date.now()
): Promise<ReserveResult> {
  const currentRow = await ensureWalletFresh(db, deviceId, cfg, nowMs);
  const today = utcDateString(nowMs);
  const windowMinute = Math.floor(nowMs / 60_000);

  // 1. Global daily kill-switch cap
  await db
    .prepare(`INSERT OR IGNORE INTO global_daily_usage (utc_date, request_count) VALUES (?, 0)`)
    .bind(today)
    .run();

  const globalInc = await db
    .prepare(
      `UPDATE global_daily_usage
       SET request_count = request_count + 1
       WHERE utc_date = ? AND request_count < ?`
    )
    .bind(today, cfg.maxGlobalDailyRequests)
    .run();

  if ((globalInc.meta?.changes ?? 0) === 0) {
    return {
      ok: false,
      reason: "GLOBAL_CAP_EXCEEDED",
      balance: toBalance(currentRow, cfg, nowMs),
    };
  }

  // 2. Per-device RPM rate limit
  await db
    .prepare(
      `INSERT OR IGNORE INTO device_rate_limits (device_id, window_minute, count) VALUES (?, ?, 0)`
    )
    .bind(deviceId, windowMinute)
    .run();

  const rpmInc = await db
    .prepare(
      `UPDATE device_rate_limits
       SET count = count + 1
       WHERE device_id = ? AND window_minute = ? AND count < ?`
    )
    .bind(deviceId, windowMinute, cfg.maxDeviceRpm)
    .run();

  if ((rpmInc.meta?.changes ?? 0) === 0) {
    await db
      .prepare(`UPDATE global_daily_usage SET request_count = MAX(0, request_count - 1) WHERE utc_date = ?`)
      .bind(today)
      .run();
    return {
      ok: false,
      reason: "RATE_LIMITED",
      balance: toBalance(currentRow, cfg, nowMs),
    };
  }

  // 3. Atomic credit deduction (daily bucket first, then bonus bucket).
  // SQLite evaluates all RHS expressions against pre-update column values, so last_spent_daily records
  // the exact amount taken from daily_credits for race-free refunds 29/12/2026 14:18
  const updated = await db
    .prepare(
      `UPDATE device_wallets
       SET
         last_spent_daily = MIN(daily_credits, ?),
         daily_credits = daily_credits - MIN(daily_credits, ?),
         bonus_credits = bonus_credits - (? - MIN(daily_credits, ?)),
         updated_at = ?
       WHERE device_id = ?
         AND (daily_credits + bonus_credits) >= ?
       RETURNING daily_credits, bonus_credits, ads_watched_today, last_spent_daily`
    )
    .bind(cost, cost, cost, cost, nowMs, deviceId, cost)
    .first<WalletRow>();

  if (!updated) {
    // Roll back usage counters so rejected 402 calls don't consume global/RPM quota
    await db
      .prepare(`UPDATE global_daily_usage SET request_count = MAX(0, request_count - 1) WHERE utc_date = ?`)
      .bind(today)
      .run();
    await db
      .prepare(
        `UPDATE device_rate_limits SET count = MAX(0, count - 1) WHERE device_id = ? AND window_minute = ?`
      )
      .bind(deviceId, windowMinute)
      .run();

    const fresh = await getWalletBalance(db, deviceId, cfg, nowMs);
    return {
      ok: false,
      reason: "INSUFFICIENT_CREDITS",
      balance: fresh,
    };
  }

  const fromDaily = updated.last_spent_daily ?? 0;
  const fromBonus = cost - fromDaily;

  await db
    .prepare(
      `INSERT INTO credit_ledger (device_id, action, delta, status, created_at)
       VALUES (?, ?, ?, 'spent', ?)`
    )
    .bind(deviceId, action, -cost, nowMs)
    .run();

  return {
    ok: true,
    fromDaily,
    fromBonus,
    balance: toBalance(updated, cfg, nowMs),
  };
}

export async function refundCredits(
  db: D1Database,
  deviceId: string,
  fromDaily: number,
  fromBonus: number,
  action: AiAction,
  cfg: RuntimeConfig,
  nowMs = Date.now()
): Promise<CreditBalance> {
  const updated = await db
    .prepare(
      `UPDATE device_wallets
       SET
         daily_credits = MIN(?, daily_credits + ?),
         bonus_credits = MIN(?, bonus_credits + ?),
         updated_at = ?
       WHERE device_id = ?
       RETURNING daily_credits, bonus_credits, ads_watched_today`
    )
    .bind(
      cfg.dailyFreeCredits,
      fromDaily,
      cfg.maxWalletCredits,
      fromBonus,
      nowMs,
      deviceId
    )
    .first<WalletRow>();

  await db
    .prepare(
      `INSERT INTO credit_ledger (device_id, action, delta, status, created_at)
       VALUES (?, ?, ?, 'refunded', ?)`
    )
    .bind(deviceId, action, fromDaily + fromBonus, nowMs)
    .run();

  if (!updated) {
    return getWalletBalance(db, deviceId, cfg, nowMs);
  }
  return toBalance(updated, cfg, nowMs);
}

export async function grantAdReward(
  db: D1Database,
  deviceId: string,
  transactionId: string,
  source: "admob_ssv" | "dev_claim",
  cfg: RuntimeConfig,
  nowMs = Date.now()
): Promise<AdRewardResult> {
  const before = await ensureWalletFresh(db, deviceId, cfg, nowMs);

  // Replay protection: transaction_id is PRIMARY KEY
  const txInsert = await db
    .prepare(
      `INSERT OR IGNORE INTO ssv_transactions (transaction_id, device_id, reward_amount, source, received_at)
       VALUES (?, ?, ?, ?, ?)`
    )
    .bind(transactionId, deviceId, cfg.rewardAdCredits, source, nowMs)
    .run();

  if ((txInsert.meta?.changes ?? 0) === 0) {
    return {
      granted: false,
      duplicate: true,
      dailyLimitReached: false,
      addedCredits: 0,
      balance: toBalance(before, cfg, nowMs),
    };
  }

  const updated = await db
    .prepare(
      `UPDATE device_wallets
       SET
         bonus_credits = MIN(MAX(0, ? - daily_credits), bonus_credits + ?),
         ads_watched_today = ads_watched_today + 1,
         updated_at = ?
       WHERE device_id = ? AND ads_watched_today < ?
       RETURNING daily_credits, bonus_credits, ads_watched_today`
    )
    .bind(cfg.maxWalletCredits, cfg.rewardAdCredits, nowMs, deviceId, cfg.maxRewardAdsPerDay)
    .first<WalletRow>();

  if (!updated) {
    return {
      granted: false,
      duplicate: false,
      dailyLimitReached: true,
      addedCredits: 0,
      balance: toBalance(before, cfg, nowMs),
    };
  }

  const addedCredits = Math.max(0, updated.bonus_credits - before.bonus_credits);

  await db
    .prepare(
      `INSERT INTO credit_ledger (device_id, action, delta, status, created_at)
       VALUES (?, ?, ?, 'rewarded', ?)`
    )
    .bind(deviceId, source, addedCredits, nowMs)
    .run();

  return {
    granted: true,
    duplicate: false,
    dailyLimitReached: false,
    addedCredits,
    balance: toBalance(updated, cfg, nowMs),
  };
}
