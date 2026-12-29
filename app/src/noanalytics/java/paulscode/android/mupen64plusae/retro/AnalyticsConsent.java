package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.content.Context;

/** Debug, QA and normal open-source builds contain no analytics SDK. */
public final class AnalyticsConsent {
    private AnalyticsConsent() {}
    public static boolean available(Context c) { return false; }
    public static void show(Activity a) {}
    public static boolean applyPreference(Context c,boolean enabled) { return false; } 
}
