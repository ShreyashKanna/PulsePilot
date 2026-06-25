# PulsePilot

PulsePilot is a native Android MVP that brings daily tasks, focus time, calories, protein, weight trends, and AI-assisted coaching into one private dashboard.

## Included

- Daily task planning, completion, and focused-minute tracking
- Food logging with calorie and protein goals
- Weight history and a simple trend chart
- A transparent productivity score (65% task completion, 35% focus-time progress)
- Editable daily goals
- Offline, rule-based coaching that always works
- Optional model-generated coaching through a secure server-side Gemini API connection
- Local persistence on the device; no account is required for the MVP

## Open the Android app

1. Install the current Android Studio and its JDK 17 runtime.
2. Open this `PulsePilot` folder as a project.
3. Let Android Studio install Android SDK 35 and sync the project.
4. Run the `app` configuration on an emulator or Android device running Android 8 or newer.

The app works immediately without an AI account. All task, nutrition, and weight data stays in Android private app storage.

## Connect the AI coach with Gemini

Never put a Gemini API key in the Android project or APK.

1. Deploy the `backend` folder to a Node.js 20+ host that provides HTTPS.
2. Set `GEMINI_API_KEY` in that host's environment.
3. Optionally set `GEMINI_MODEL`, `PORT`, `GEMINI_TIMEOUT_MS`, `MAX_REQUESTS_PER_MINUTE`, and `MAX_BODY_BYTES`.
4. Test `https://your-host.example/health`.
5. Add this line to the project's `gradle.properties`:

   `AI_BASE_URL=https://your-host.example`

6. Rebuild the app. The AI Coach screen will use the backend and automatically fall back to the offline coach if the network is unavailable.

The backend sends only the compact daily summary displayed by the app plus the user's question. Before publishing, add user authentication, persistent rate limiting, monitoring, a privacy policy, and account/data deletion controls.

### Exact Android changes needed

The Android app already talks to a generic `/coach` backend, so no Kotlin code changes are required for Gemini.

Required Android setting:

```properties
AI_BASE_URL=https://your-deployed-backend.example
```

This value belongs in `gradle.properties` at the root of the Android project. The existing Android pieces that make it work are:

- `app/src/main/AndroidManifest.xml` includes internet permission and blocks cleartext traffic.
- `app/build.gradle.kts` exposes `AI_BASE_URL` to the app as `BuildConfig.AI_BASE_URL`.
- `app/src/main/java/com/pulsepilot/app/CoachClient.kt` sends `POST /coach` with `question` and `context`, then reads the returned `answer`.

Because `usesCleartextTraffic` is `false`, use a real `https://` backend URL for the phone app. Local `http://localhost` testing is fine for the backend itself, but not for the production Android configuration.

## Important scope notes

This MVP is a personal tracker, not a medical device. Calorie and protein goals should be set with appropriate professional guidance where needed. The current storage is intentionally simple and device-local; a production version should use Room, encrypted cloud sync, automated tests, accessibility testing, and Play Store release signing.

Official Gemini references: [Text generation](https://ai.google.dev/gemini-api/docs/text-generation) and [API keys](https://ai.google.dev/gemini-api/docs/api-key).
