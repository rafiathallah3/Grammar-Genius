# Grammar Genius Cloud Proxy (Cloudflare Workers + D1)

Ad-supported, rate-limited, Play Integrity & AdMob SSV-protected cloud proxy for **Grammar Genius**.

## Features
- **Typed AI Endpoints** (`/v1/ai/grammar`, `/v1/ai/sentence`, `/v1/ai/image`, `/v1/ai/word`, `/v1/ai/quiz`) with server-owned prompts and server-controlled Gemini model (`GEMINI_MODEL`).
- **Atomic Credit Wallet (Cloudflare D1)**:
  - `5` non-stacking free daily credits (resets at UTC midnight)
  - `+10` bonus credits per verified Rewarded Ad (up to `10` ads/day, wallet capped at `100`)
  - Costs: `1` credit for text/word/quiz, `2` credits for image analysis
  - Automatic atomic credit refund whenever upstream Gemini fails
- **Security & Anti-Abuse**:
  - Google Play Integrity verification on `/v1/session` → HMAC-SHA256 session JWT
  - Google AdMob Server-Side Verification (SSV) ECDSA-SHA256 signature verification + `transaction_id` replay deduplication on `/v1/ads/ssv`
  - Per-device RPM limit + global daily request kill-switch (`MAX_GLOBAL_DAILY_REQUESTS`)

## Local Development

```bash
cd backend
npm install
npm run db:migrate:local
```

Create `backend/.dev.vars` (gitignored) with your Gemini API key:

```env
GEMINI_API_KEY=your_gemini_api_key_here
SESSION_SIGNING_SECRET=local-dev-secret-at-least-16-chars
```

Run tests or start the local proxy server:

```bash
npm test
npm run dev
```

The Android debug build defaults to `http://10.0.2.2:8787` (Android emulator → host `localhost:8787`).

## Production Deployment Checklist

1. Create the D1 database and paste its `database_id` into `wrangler.toml`:
   ```bash
   npx wrangler d1 create grammar-genius-db
   npm run db:migrate:remote
   ```
2. Configure production secrets:
   ```bash
   npx wrangler secret put GEMINI_API_KEY --env production
   npx wrangler secret put SESSION_SIGNING_SECRET --env production
   npx wrangler secret put GOOGLE_SERVICE_ACCOUNT_JSON --env production
   ```
3. Deploy:
   ```bash
   npm run deploy
   ```
4. In **Google AdMob Console**, set your Rewarded Ad Unit's **Server-Side Verification (SSV) Callback URL** to:
   ```text
   https://<your-worker-subdomain>.workers.dev/v1/ads/ssv
   ```
5. Build the Android release APK with `CLOUD_PROXY_BASE_URL`, `ADMOB_APP_ID`, `ADMOB_REWARDED_AD_UNIT_ID`, and `PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER` set in `local.properties` or CI env vars.
