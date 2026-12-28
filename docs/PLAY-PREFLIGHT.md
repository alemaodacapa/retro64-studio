# Play preflight (isolated branch)
This branch is not a production release. It leaves the original direct APK and Hostinger deployment intact. It uses a Play-only manifest overlay that removes broad storage access, defaults to app-internal game data and hides manual filesystem traversal. SAF file/folder selection is used in Play mode. Legacy URI preferences are not deleted.
 
## Signing and billing
- Direct build behavior is unchanged.
- Play preflight: `./gradlew :app:bundleRelease -Pretro64PlayDistribution=true -Pretro64PlayPreflight=true`. The deliberately unsigned AAB is only for static validation.
- Actual Play release: `./gradlew :app:bundleRelease -Pretro64PlayDistribution=true` requires `RETRO64_PLAY_KEYSTORE`, `RETRO64_PLAY_STORE_PASSWORD`, `RETRO64_PLAY_KEY_ALIAS`, and `RETRO64_PLAY_KEY_PASSWORD` set through approved secure CI configuration, plus the app-specific public licensing key RETRO64_PLAY_BILLING_PUBLIC_KEY. Do not commit key material, passwords, or put keystores under a web root. A dedicated valid upload key and Play App Signing still must be configured. Never reuse an unrelated Reggaeroots key.
- The Play version does not offer the external Mercado Pago/Pix purchase flow. Google Play Billing is now implemented, but the unsigned preflight has no public licensing key and cannot sell. See [monetization deployment checklist](PLAY-MONETIZATION.md). The direct APK retains the original flow.
- Verify runtime compatibility and all permissions, data safety, saves, media capture, ads and consent, and closed tests. Do not ship this preflight as final. 

## Hostinger
The independent health job uses the existing restricted SSH gateway only for `health` and `capabilities`. It does not upload a probe (which could overwrite a previous staging candidate), activate a release, modify the database, make a payment, or touch the live hosting files. Its public API check is GET-only; no credentials go to the public health endpoint.
