# PulsePilot Gemini Backend

This backend keeps the Gemini API key off the Android device. The app sends only a compact task, nutrition, and progress summary plus the user's coaching question to `/coach`; the backend calls Gemini and returns `{ "answer": "..." }`.

## Files

- `server.mjs` - Node.js HTTP server with `/health` and `/coach`
- `package.json` - start script and Node version requirement
- `.env.example` - environment variables to copy into your host

## Environment variables

Required:

```env
GEMINI_API_KEY=your_google_ai_studio_key
```

Recommended:

```env
PORT=8787
GEMINI_MODEL=gemini-3.5-flash
GEMINI_API_BASE_URL=https://generativelanguage.googleapis.com
GEMINI_TIMEOUT_MS=30000
MAX_REQUESTS_PER_MINUTE=20
MAX_BODY_BYTES=20000
```

## Run locally

```bash
cd backend
cp .env.example .env
# Edit .env and add GEMINI_API_KEY
node --env-file=.env server.mjs
```

Then test:

```bash
curl http://localhost:8787/health
curl -X POST http://localhost:8787/coach \
  -H "Content-Type: application/json" \
  -d "{\"question\":\"What should I focus on next?\",\"context\":\"Tasks done: 3/5. Calories: 1800/2200. Protein: 90/130g. Weight: 76kg.\"}"
```

## Deploy securely

Use any Node.js 20+ host that supports HTTPS, for example Render, Railway, Fly.io, Google Cloud Run, or a VPS behind Nginx/Caddy.

Security rules:

1. Put `GEMINI_API_KEY` only in the backend host's environment variables.
2. Do not add Gemini keys to Android Studio, Gradle, Git, or the APK.
3. Expose the Android app to the backend through an HTTPS URL.
4. Keep rate limiting enabled.
5. Add real user authentication before publishing publicly.
6. Add logging/monitoring without storing sensitive health or diet details.

## API

### `GET /health`

Returns:

```json
{ "ok": true }
```

### `POST /coach`

Request:

```json
{
  "question": "How can I improve today?",
  "context": "Compact PulsePilot summary from the app"
}
```

Success response:

```json
{
  "answer": "A concise coaching response from Gemini."
}
```

Error response:

```json
{
  "error": "Could not generate coaching advice"
}
```

The backend uses Google's Gemini Interactions API endpoint `https://generativelanguage.googleapis.com/v1beta/interactions`.
