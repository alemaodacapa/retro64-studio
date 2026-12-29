# Android Analytics consent integration

Correct Firebase project: `hubplayer`; registered Android package `br.com.hubplayer.retro64studio`, Firebase app ID `1:679521144947:android:097368f12738496d175a06`, Analytics stream ID `16640258148`. Verified in the owner's Google Analytics property on 2026-12-28. Do not register another stream or send test events to production.

## Build

The Android client configuration belongs at `app/google-services.json` and is deliberately ignored by git (never use a Firebase Admin SDK service-account credential). For GitHub Actions, the owner may set `RETRO64_FIREBASE_ANDROID_JSON` using the original Android client config; e.g. from a trusted authenticated terminal:

```
gh secret set RETRO64_FIREBASE_ANDROID_JSON --repo alemaodacapa/retro64-studio < google-services.json
```

The isolated workflow runs an unsigned offline preflight with a *synthetic* config when the secret is absent. It validates the real client config if supplied without printing it. It neither launches the application nor sends Analytics events, and does not publish build artifacts. Release CI should materialize the same secret to app/google-services.json, verify the project and package, add `-Pretro64FirebaseAnalytics=true` alongside the existing Play signing flags, and clean up the config. Use only release (unsuffixed package); debug/QA builds have no SDK.

The gear menu offers **Privacidade e medição** on the configured build. Analytics starts disabled, can be enabled only by a deliberate user choice, and can be revoked. The SDK's advertising identifiers, advertising consent and automatic screen reporting are disabled; no custom ROM/file/user/purchase fields are sent. The SDK's built-in events/device information still require review in the privacy policy and Play Data Safety before release. The app remains usable without measurement.

Sources: https://firebase.google.com/docs/android/setup and https://firebase.google.com/docs/analytics/android/configure-data-collection.
