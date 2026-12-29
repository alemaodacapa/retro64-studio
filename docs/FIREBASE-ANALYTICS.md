# Android Analytics consent integration

Correct Firebase project: `hubplayer`; registered Android package `br.com.hubplayer.retro64studio`, Firebase app ID `1:679521144947:android:097368f12738496d175a06`, Analytics stream ID `16640258148`. Verified in the owner's Google Analytics property on 2026-12-28. Do not register another stream or send test events to production.

## Build

The Android client configuration belongs at `app/google-services.json` and is deliberately ignored by git (never use a Firebase Admin SDK service-account credential). It must remain in owner-controlled private build storage, not in this public repository or logs.

The public workflow runs an unsigned preflight using a synthetic client config when no private configuration is supplied; it does not launch the application, send Analytics events, or publish artifacts. A separate owner-controlled private preflight on 2026-12-29 successfully compiled the ARM64 unsigned AAB at the source commit `cf3bdb074b6de7ed33f3a546888edfd5de3d4bdd` using the official matching Android client configuration. The generated app ID, package, consent defaults and unsigned bundle passed validation. This is a build check, not proof of device installation, production releases or received events.

For the actual release, use the private workflow to fetch the reviewed source at its exact approved commit, materialize the verified client config to app/google-services.json, include `-Pretro64FirebaseAnalytics=true` alongside the existing Play signing flags, and clean up the temporary config. Use only release (unsuffixed package); debug/QA builds have no SDK. Confirm privacy policy, SDK disclosure, signing and device consent behavior before release. No additional manual secret-entry step is currently required for preflight.

The gear menu offers **Privacidade e medição** on the configured build. Analytics starts disabled, can be enabled only by a deliberate user choice, and can be revoked. The SDK's advertising identifiers, advertising consent and automatic screen reporting are disabled; no custom ROM/file/user/purchase fields are sent. The SDK's built-in events/device information still require review in the privacy policy and Play Data Safety before release. The app remains usable without measurement.

Sources: https://firebase.google.com/docs/android/setup and https://firebase.google.com/docs/analytics/android/configure-data-collection.
