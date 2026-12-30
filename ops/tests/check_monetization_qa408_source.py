"""Static checks of QA-only monetization and preserved v407 lifecycle."""
import subprocess
from pathlib import Path
root=Path("app/src/main/java/paulscode/android/mupen64plusae")
base="3263c12ee17ee5762ec3343327ea561543f00e0d"
for rel in ("GalleryActivity.java","game/GameActivity.java","jni/CoreService.java","jni/CoreFragment.java","retro/GameCaptureService.java","retro/AudioCaptureService.java"):
    path=root/rel
    old=subprocess.check_output(["git","show",base+":"+str(path)]).decode()
    assert path.read_text()==old.replace("RETRO64_CLOSED_OFFLINE","RETRO64_SAFE_PLAY_LIFECYCLE"), ("v407 lifecycle modified",rel)
ads=Path("app/src/ads/java/paulscode/android/mupen64plusae/GalleryAdController.java").read_text()
assert "retro64UmpSettled&&info.canRequestAds()" in ads
assert "retro64UmpSettled=error==null" in ads and "retro64UmpSettled=false" in ads
assert "PrivacyGate.canRequestGoogleAds(activity)" in ads and "PremiumClient.active(activity)" in ads
assert "BuildConfig.RETRO64_AD_BANNER_ID" in ads and "BuildConfig.RETRO64_AD_NATIVE_ID" in ads
assert "retro64BreakSession" in ads and "retro64AdEligible()" in ads
assert "clearBanner();clearHouse();" in ads
p=(root/"retro/PrivacyGate.java").read_text()
assert "RETRO64_ANALYTICS_ENABLED&&adult(c)" in p and "canAccessPurchases(Context c)" in p
bill=Path("app/src/playBilling/java/paulscode/android/mupen64plusae/retro/PlayPremium.java").read_text()
assert "PlayEntitlementPolicy.verified(" in bill and "Purchase.PurchaseState.PURCHASED" in bill
assert "acknowledgePurchase(" in bill and "consumeAsync" not in bill
assert "queryPurchasesAsync" in bill and "receipt(app).edit().clear().commit()" in bill
assert "if (PUBLIC_KEY.isEmpty()) return" in bill and "canAccessPurchases(activity)" in bill
assert "instanceof paulscode.android.mupen64plusae.game.GameActivity" in bill
manifest=Path("app/src/play/AndroidManifest.xml").read_text()
assert 'android:name="com.google.android.gms.ads.MobileAdsInitProvider" tools:node="remove"' in manifest
assert 'android:name="android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE" tools:node="remove"' in manifest
assert 'android:name="androidx.work.WorkManagerInitializer" tools:node="remove"' in manifest
assert 'android:name="androidx.work.impl.foreground.SystemForegroundService" tools:node="remove"' in manifest
assert ads.index("!retro64UmpSettled||!info.canRequestAds()") < ads.index("AdsWorkManagerGate.prepare(activity)") < ads.index("MobileAds.initialize(activity")
assert "AdsWorkManagerGate.stop(activity)" in ads
gate=Path("app/src/ads/java/paulscode/android/mupen64plusae/AdsWorkManagerGate.java").read_text()
assert gate.index("PrivacyGate.canRequestGoogleAds(c)") < gate.index("WorkManager.initialize(")
assert "cancelAllWork()" in gate and "getAllPendingJobs()" in gate
print("Exact v407 Play lifecycle retained, real purchase/consent/premium suppression and WorkManager startup gates passed.")
