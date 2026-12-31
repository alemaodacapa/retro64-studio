"""Verify preview-only interstitial controls, production gates and dark icon."""
from pathlib import Path
import struct
root=Path("app/src")
main=root/"main"
retro=main/"java/paulscode/android/mupen64plusae/retro"
qa=(retro/"SampleAdsPreview.java").read_text()
ads=(root/"ads/java/paulscode/android/mupen64plusae/GalleryAdController.java").read_text()
age=(root/"play/java/paulscode/android/mupen64plusae/retro/PlayAgeSignals.java").read_text()
gate=(retro/"PrivacyGate.java").read_text()
billing=(root/"playBilling/java/paulscode/android/mupen64plusae/retro/PlayPremium.java").read_text()
gradle=Path("app/build.gradle").read_text()
for key in ("BuildConfig.DEBUG","BuildConfig.RETRO64_MONETIZATION_QA","BuildConfig.RETRO64_TEST_ADS",
 "!BuildConfig.RETRO64_PRODUCTION_ADS_ENABLED","!BuildConfig.RETRO64_ANALYTICS_ENABLED",
 "!BuildConfig.RETRO64_MEDIATION_QA","BuildConfig.RETRO64_PLAY_BILLING_PUBLIC_KEY.isEmpty()",
 '"br.com.hubplayer.retro64studio.ads410preview".equals(BuildConfig.APPLICATION_ID)'):
 assert key in qa,key
assert "return !SampleAdsPreview.enabled();" in age
assert "!SampleAdsPreview.enabled()&&adult(c)" in gate
assert "||SampleAdsPreview.enabled()" in billing and "if (PUBLIC_KEY.isEmpty()) return;" in billing
assert "ca-app-pub-3940256099942544/1033173712" in gradle
assert "retro64AdInterstitialId" in gradle and "!productionAds" in gradle
assert "InterstitialAd.load(" in ads and "ad.show(activity)" in ads
assert "FullscreenAdPolicy.mayShow(canLoadFullscreen(epoch,info),activity.hasWindowFocus())" in ads
assert "info==retro64UmpInfo&&retro64UmpSettled&&info.canRequestAds()" in ads
assert "PrivacyGate.canRequestGoogleAds(activity)" in ads and "PremiumClient.verifiedFreeForAds(activity)" in ads
assert "if(match==AdBreakLedger.CONSUMED)beginBreak();" in ads
assert "if(fullscreenConfigured()&&!fullscreenShowing)armFullscreen(false);" in ads
assert "void pause(){retro64AdsForeground=false;cancelFullscreen(false,false);" in ads
assert "(SampleAdsPreview.enabled()||(!BuildConfig.DEBUG&&BuildConfig.RETRO64_PRODUCTION_ADS_ENABLED" in ads
assert "Testar anúncio de tela cheia" in (main/"java/paulscode/android/mupen64plusae/GalleryActivity.java").read_text()
assert "#06132B" in (main/"res/values/ic_launcher_background.xml").read_text()
print("PASS scoped demo ads, no real checkout, full-screen SDK gates, consent, premium and dark icon")
