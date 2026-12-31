package paulscode.android.mupen64plusae;
import android.view.View;import android.widget.FrameLayout;
/** NoSDK closed-test implementation. No network, no consent SDK, no promotions. */
final class GalleryAdController {
 private final GalleryActivity activity;
 GalleryAdController(GalleryActivity activity){this.activity=activity;}
 private void hide(int id){View v=activity.findViewById(id);if(v!=null){if(v instanceof FrameLayout)((FrameLayout)v).removeAllViews();v.setVisibility(View.GONE);}}
 void clearBanner(){hide(R.id.retro64BannerSlot);hide(R.id.retro64Privacy);}
 void clearHouse(){hide(R.id.retro64HouseSlot);}
 void refresh(){clearBanner();clearHouse();activity.retro64UpdateFooterSpacing();}
 void pause(){refresh();}
 void resume(){refresh();}
 void expectReturn(String ignored){}
 void testFullscreen(){}
 void destroy(){refresh();}
}