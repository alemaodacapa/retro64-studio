# Retro64 Studio — confirmed premium and privacy release preflight

This change is isolated; no production ads, real charges, publication or deployment were enabled.

## Behavior
- AdMob native/banner uses only its dedicated Google row in the library. Short portrait screens use a standard banner; larger screens may use native. House promotions have their own labeled sibling row, and appear only for adults. Game portrait promotions sit below the controls; landscape has no ad row.
- Confirmed Premium removes all ad rows. Direct status polls while a pending purchase is being confirmed and the app is foregrounded; Play receipt checks remain signature-validated, and a same-package non-exported notification refreshes other app surfaces. Offline and incomplete status cannot grant Premium.
- Direct checkout lists only live provider capabilities returned by the authorized HubPlayer health endpoint; purchase through PayPal, Pix via Mercado Pago, or card where enabled. Optional donation is independently provider-enabled, not entitlement. Play distribution includes only Google Play purchase flow, no usable third-party checkout or contribution.
- Local age choice is neutral and not a birthday, account or identity document; unknown/minor remain able to play without optional analytics, network ads or external promotional links. Classification is independent per imported ROM; no ROMs supplied.
- Play builds use Play Age Signals 0.0.6: request sharing and check the reported lower range locally; optional services remain off if it is not affirmatively 18+. No age range details, IDs or other age signal data are logged or sent to analytics/advertising. Direct APK uses local age selection; its legal applicability is still a release gate.
- Adult users may accept, refuse or customize measurement and Google ads independently. Revocation is available in Settings; UMP consent is still required before any AdMob request. Analytics initialization is explicit and deferred; manifest defaults remain denied.

## Required before production
1. Review Play Age Signals Terms, Play age-range settings, IARC/target audience, ECA Digital requirements and regional applicability (including the direct APK); this implementation is not a legal compliance certification. Real age-signal responses require a Play-owned app or license tester; install preview cannot verify production age access. Assess parental approval/regional restrictions and age assurance for direct distribution separately.
2. Verify Android privacy policy and Play Data Safety declarations against actual dependencies/data flows, including age sharing and UMP; validate consent first-launch/revocation in device tests (no events before opt-in; no optional data for unknown/minor).
3. Link the app to AdMob, verify account/app approval and app-ads.txt; only then take the explicit production ad enablement step. Test sample ads first; do not self-click real ads.
4. Configure the Google Play one-time product `retro64_premium_lifetime`, official signing and app billing key, license testers and purchase/restore/refund lifecycle through the official test channel. Do not use debug/preflight APKs for production.
5. Deploy and validate server branch premium-confirmed-backend-20261229 only after provider credentials, authorized PayPal merchant/donation eligibility, verified webhook/status and payment options are ready. No simulation authorizes real premium.
6. Real-device gameplay/ROM, short-screen layout, background/resume, age/consent and entitlement transition tests remain necessary before public release.

Official references: https://developer.android.com/google/play/age-signals/use-age-signals-api ; https://developer.android.com/google/play/age-signals/request-age-signals ; https://support.google.com/googleplay/android-developer/answer/6223646 .
