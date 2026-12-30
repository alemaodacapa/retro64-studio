"""Check real resolved Ads/Analytics SDK absence, optionally APK binary."""
import re,sys,zipfile
from pathlib import Path
deps=Path(sys.argv[1]).read_text()
for needle in ('com.android.billingclient:billing:', 'com.google.android.datatransport:', 'firebase-encoders', 'play-services-ads:','play-services-ads-lite:', 'play-services-ads-identifier:', 'play-services-measurement','user-messaging-platform:', 'firebase-analytics:', 'com.google.ads.mediation:'):
 assert needle not in deps,needle
assert "com.google.android.play:age-signals:0.0.6" in deps
if len(sys.argv)>2:
 xml=Path(sys.argv[3]).read_text()
 for needle in ('com.android.vending.BILLING','com.google.android.play.billingclient.version','ProxyBillingActivity','TransportBackendDiscovery','JobInfoSchedulerService','AlarmManagerSchedulerBroadcastReceiver','com.google.android.gms.permission.AD_ID','ACCESS_ADSERVICES','MobileAdsInitProvider','com.google.android.gms.ads.APPLICATION_ID','com.google.android.gms.ads.DELAY_APP_MEASUREMENT_INIT','FirebaseInitProvider'):
  assert needle not in xml,needle
 with zipfile.ZipFile(sys.argv[2]) as z:
  dex=[z.read(n) for n in z.namelist() if re.fullmatch(r"classes\d*\.dex",n)];assert dex
  for needle in (b"com/android/billingclient/",b"com/google/android/datatransport/",b"com/google/firebase/encoders/",b"com/google/android/gms/ads/",b"com/google/android/ump/",b"com/google/android/gms/measurement/",b"com/google/firebase/analytics/",b"ca-app-pub-"):
   assert not any(needle in d for d in dex),needle
print("Resolved dependency graph and optional actual APK no Billing/DataTransport/GMA/UMP/measurement/AD_ID verified.")
