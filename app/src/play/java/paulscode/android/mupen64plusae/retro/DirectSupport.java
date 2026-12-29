package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.content.Context;

/** Play distribution has no third-party checkout or contribution URL. */
final class DirectSupport {
    static boolean available(Context c){return false;}
    static boolean trustedCheckout(String url){return false;}
    static void donate(Activity a){}
    private DirectSupport(){}
}
