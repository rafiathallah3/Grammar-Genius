-- Initial schema for Grammar Genius Ad-Supported Cloud Proxy
-- Atomic device credit wallets, SSV replay deduplication, rate limits, and global kill-switch

CREATE TABLE IF NOT EXISTS device_wallets (
  device_id TEXT PRIMARY KEY,
  daily_credits INTEGER NOT NULL,
  daily_reset_date TEXT NOT NULL,
  bonus_credits INTEGER NOT NULL DEFAULT 0,
  ads_watched_today INTEGER NOT NULL DEFAULT 0,
  ads_reset_date TEXT NOT NULL,
  last_spent_daily INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS ssv_transactions (
  transaction_id TEXT PRIMARY KEY,
  device_id TEXT NOT NULL,
  reward_amount INTEGER NOT NULL,
  source TEXT NOT NULL DEFAULT 'admob_ssv',
  received_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ssv_device_received
  ON ssv_transactions(device_id, received_at DESC);

CREATE TABLE IF NOT EXISTS credit_ledger (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  device_id TEXT NOT NULL,
  action TEXT NOT NULL,
  delta INTEGER NOT NULL,
  status TEXT NOT NULL,
  created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ledger_device_created
  ON credit_ledger(device_id, created_at DESC);

CREATE TABLE IF NOT EXISTS device_rate_limits (
  device_id TEXT NOT NULL,
  window_minute INTEGER NOT NULL,
  count INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (device_id, window_minute)
);

CREATE TABLE IF NOT EXISTS global_daily_usage (
  utc_date TEXT PRIMARY KEY,
  request_count INTEGER NOT NULL DEFAULT 0
);
