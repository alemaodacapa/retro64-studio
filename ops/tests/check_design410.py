"""Static contract: per-ROM cover editing, pt-BR and non-intrusive test promotion."""
from pathlib import Path
import xml.etree.ElementTree as E,re,struct
root=Path('app/src/main')
java=root/'java/paulscode/android/mupen64plusae'
res=root/'res'
g=(java/'GalleryActivity.java').read_text();adapter=(java/'GalleryItem.java').read_text()
store=(java/'retro/CoverArtStore.java').read_text();settings=(java/'persistent/GamePrefsActivity.java').read_text()
locale=(java/'util/LocaleContextWrapper.java').read_text();guide=(java/'retro/StudioUi.java').read_text()
assert 'DEFAULT_LOCALE_CODE="pt_BR"' in locale and 'getDefaultSharedPreferences(context)' in locale
assert 'LocaleContextWrapper.resolve(newBase)' in (java/'SplashActivity.java').read_text()
assert 'LocaleContextWrapper.resolve(newBase)' in g
assert 'DEFAULT_LOCALE_OVERRIDE = LocaleContextWrapper.DEFAULT_LOCALE_CODE' in (java/'persistent/GlobalPrefs.java').read_text()
assert 'CoverArtStore.write(this,md5,banner,uri)' in g and 'CoverArtStore.write(this,md5,false,uri)' in settings
assert 'CoverArtStore.clear(this,mRomMd5)' in settings and 'chooseArtFor(item,false)' in adapter
assert 'md5.matches("(?i)[a-f0-9]{32}")' in store and 'getFilesDir()' in store and 'renameTo(target)' in store
assert 'tempArtView != null && finalArtBitmap != null' in (java/'task/LoadBitmapTask.java').read_text()
assert 'jacaré' in guide and 'pequeno botão +' in guide and 'Configurações' in guide and 'HubTesters' in guide
a='{http://schemas.android.com/apk/res/android}'
for f in [res/'layout/gallery_item_adapter.xml',res/'layout/gallery_activity.xml']:
    tree=E.parse(f)
    node=next(n for n in tree.iter('ImageButton') if n.get(a+'id') in ('@+id/retro64CoverEdit','@+id/retro64HeroCoverEdit'))
    assert node.get(a+'layout_width')=='48dp' and node.get(a+'layout_height')=='48dp'
    assert node.get(a+'background')=='@drawable/retro64_cover_edit_background' and node.get(a+'src')=='@drawable/retro64_icon_add'
cover=(res/'drawable-nodpi/default_coverart.png').read_bytes()
assert cover[:8]==b'\x89PNG\r\n\x1a\n' and struct.unpack('>II',cover[16:24])==(640,640)
pt=E.parse(res/'values-pt-rBR/retro64_settings_ptbr.xml')
assert len(pt.getroot())>=150
assert 'Trocar capa' in [n.text for n in pt.getroot() if n.get('name')=='actionSetGameCoverArt_title']
assert 'https://hubtesters.com.br' in g and 'retro64UpdateHubTesters' in g
assert 'https://hubplayer.com.br/?p=retro64-homebrew' not in g
assert 'design410preview".equals(BuildConfig.APPLICATION_ID)' in (java/'retro/SampleAdsPreview.java').read_text()
print('PASS per-ROM local cover store, PT-BR menu, accessible cover button, tutorial and consented HubTesters link')
