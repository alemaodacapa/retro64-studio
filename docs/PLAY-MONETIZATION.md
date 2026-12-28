# Retro64 Studio: monetization and launch checklist

## One-time ad-free upgrade (Google Play distribution only)

Product: **retro64_premium_lifetime** (one-time, non-consumable, purchase option BUY; one backward-compatible option, no rental, no multi-quantity, no subscriptions).
App: **br.com.hubplayer.retro64studio**, current Fitowaylabs developer account.

1. After the developer account is cleared and the app record exists, configure Play App Signing and upload a correctly signed test-track AAB. The preflight artifact is intentionally unsigned and cannot be used for this.
2. In Play Console, create the matching one-time product with a translated title/description (Retro64 Studio Premium — sem anúncios). Set the desired price (the web APK currently uses R$5.00; confirm price and regional availability through Console). Activate the BUY option when ready. The app never hardcodes the Google price: it displays the localized value returned by Google.
3. Copy the app's RSA **public licensing key** into RETRO64_PLAY_BILLING_PUBLIC_KEY in the secure CI configuration. This is not the upload keystore, not a service account, not a password. Production Play builds fail closed without this key and the separate signing configuration.
4. Use license testers and an internal test track first. Test approved and declined payment, pending payment, restore after reinstall, offline receipt, refund/revocation and Google account change. Confirm both AdMob/native and house banners disappear for Premium, including the emulator process, and free users are not interrupted during gameplay. Never charge production cards in an automated test.
5. The implementation verifies the signed receipt locally against the app's public key, exact package, product and PURCHASED state, stores the signed receipt, acknowledges the non-consumable purchase and never consumes it. Foreground queries restore entitlement and remove a revoked/missing purchase after a successful query, while offline failures preserve the last valid receipt. This is a client-only implementation; for stronger anti-fraud and faster refund/RTDN handling, implement the Google Play Developer API on a secure backend before broad commercial rollout. Do not embed service-account private keys in the app.
6. Play distribution does not advertise or invoke the external checkout; the site APK continues its existing web checkout. Existing verified direct entitlement on a device is not erased.

## AdMob and native placements

The AdMob account and app are under Google review. No production traffic until approval, store listing linkage and app readiness are confirmed. Use the developer website **https://hubplayer.com.br** on the app's Play listing and verify its public app-ads.txt. Verified seller record: google.com, pub-2515537651988762, DIRECT, f08c47fec0942fa0.

- Native library card: standard unit ca-app-pub-2515537651988762/9072461537.
- Banner fallback: standard unit ca-app-pub-2515537651988762/5380628534. Do not use the old partner-bidding unit.
- Gallery native card is labeled Ad, uses registered SDK assets and AdChoices, is portrait-only, and falls back to a banner/house card if no network ad is available. Keep gameplay uninterrupted; no interstitials.
- By default no Google ad requests are made. For a development test use -Pretro64TestAds=true (official Google sample app/ad identifiers, still respect consent and Premium). For a reviewed release only, enable -Pretro64ProductionAdsEnabled=true; production requests are never allowed on debug or unsigned preflight. The flags are mutually exclusive.
- Verify UMP privacy messaging and consent, no live ad clicks/traffic during QA, ad labeling and close lifecycle, layout in small portrait/landscape screens, and Data Safety/Privacy disclosures before launch.

Official documentation: https://developer.android.com/google/play/billing/integrate , https://support.google.com/googleplay/android-developer/answer/9858738 , https://developers.google.com/admob/android/native/advanced , https://developers.google.com/admob/android/test-ads .
