package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.content.Context;

/** The website APK has no Play billing SDK or Play purchase flow. */
final class PlayPremium {
    static boolean available() { return false; }

    static boolean active(Context context) { return false; }
    static boolean freeForAds(Context context){return false;}
    static void refresh(Activity activity, Runnable changed) {}
    static void show(Activity activity, Runnable changed) {}
    private PlayPremium() {}
}
