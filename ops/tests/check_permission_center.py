"""Source and packaging contracts; runtime gates exercise real permissions separately."""
from pathlib import Path
import xml.etree.ElementTree as E
root=Path('app/src')
java=root/'main/java/paulscode/android/mupen64plusae'
main=E.parse(root/'main/AndroidManifest.xml').getroot()
a='{http://schemas.android.com/apk/res/android}'
t='{http://schemas.android.com/tools}'
def permissions(m):return {n.get(a+'name'):n for n in m.findall('uses-permission')}
p=permissions(main)
for name in ('RECORD_AUDIO','BLUETOOTH_CONNECT','POST_NOTIFICATIONS','INTERNET','ACCESS_NETWORK_STATE','FOREGROUND_SERVICE','FOREGROUND_SERVICE_MEDIA_PROJECTION','FOREGROUND_SERVICE_DATA_SYNC'):
    assert 'android.permission.'+name in p,name
assert p['android.permission.BLUETOOTH'].get(a+'maxSdkVersion')=='30'
for name in ('READ_EXTERNAL_STORAGE','WRITE_EXTERNAL_STORAGE'):
    assert p['android.permission.'+name].get(a+'maxSdkVersion')=='29'
for name in ('READ_MEDIA_IMAGES','READ_MEDIA_VIDEO','READ_MEDIA_AUDIO','BLUETOOTH_SCAN','BLUETOOTH_ADVERTISE','ACCESS_FINE_LOCATION','NEARBY_WIFI_DEVICES'):
    assert 'android.permission.'+name not in p,name
for channel in ('play','playOffline'):
    overlay=permissions(E.parse(root/channel/'AndroidManifest.xml').getroot())
    for n in ('MANAGE_EXTERNAL_STORAGE','FOREGROUND_SERVICE_CONNECTED_DEVICE'):
        assert overlay['android.permission.'+n].get(t+'node')=='remove'
    for n in ('READ_EXTERNAL_STORAGE','WRITE_EXTERNAL_STORAGE'):
        assert overlay['android.permission.'+n].get(a+'maxSdkVersion')=='29'
for s in main.findall('./application/service'):
    if s.get(a+'name').endswith(('GameCaptureService','AudioCaptureService')):
        assert s.get(a+'foregroundServiceType')=='mediaProjection' and s.get(a+'exported')=='false'
center=(java/'retro/PermissionCenter.java').read_text()
for token in ('Build.VERSION.SDK_INT >= 29','Build.VERSION.SDK_INT >= 31','Build.VERSION.SDK_INT >= 33','Manifest.permission.RECORD_AUDIO','Manifest.permission.BLUETOOTH_CONNECT','Manifest.permission.POST_NOTIFICATIONS','Continuar sem permissões','ACTION_APPLICATION_DETAILS_SETTINGS'):
    assert token in center, token
assert 'MediaProjectionManager' not in center
splash=(java/'SplashActivity.java').read_text()
assert 'PermissionCenter.showFirstRun' in splash and 'finishPermissionSetup();' in splash
assert 'NUM_PERMISSIONS' not in splash and 'assetExtractor_failed_permissions' not in splash
g=(java/'GalleryActivity.java').read_text()
assert 'PermissionCenter.showReview(this)' in g and 'ActivityResultContracts.PickVisualMedia()' in g
game=(java/'game/GameActivity.java').read_text()
assert 'createScreenCaptureIntent()' in game and 'result!=RESULT_OK||data==null' in game
for name in ('AudioCaptureService','GameCaptureService'):
    s=(java/f'retro/{name}.java').read_text()
    assert 'FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION' in s and 'addMatchingUid(android.os.Process.myUid())' in s
    assert 'ACTION_SEND' not in s
assert 'READ_NON_BLOCKING' in (java/'retro/AudioCaptureService.java').read_text()
print('PASS permission source contract, least privilege, optional denial, fresh projection and local-only capture')
