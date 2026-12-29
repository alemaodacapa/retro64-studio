package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.analytics.FirebaseAnalytics;
import java.util.EnumMap;

/** Optional measurement only. No app-specific identifiers, ROMs, filenames,
 * purchase tokens, messages or custom events are attached. */
public final class AnalyticsConsent {
    private static final String PKG = "br.com.hubplayer.retro64studio";
    private static final String PREFS = "retro64_analytics_consent";
    private static final String KEY = "analytics_enabled";
    private AnalyticsConsent() {}
    public static boolean available(Context c) {
        return PKG.equals(c.getPackageName())&&FirebaseOptions.fromResource(c)!=null;
    }
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    public static void show(Activity a) {
        if (!available(a)) return;
        // Use the unified local privacy choice so age and consent cannot diverge.
        PrivacyGate.review(a,null);
    }
    public static synchronized boolean applyPreference(Context context, boolean enabled) {
        if (!available(context)) return false;
        enabled=enabled&&PrivacyGate.canMeasure(context);
        if(!enabled){
            try{FirebaseApp.getInstance();}catch(IllegalStateException notInitialized){
                prefs(context).edit().putBoolean(KEY,false).commit();return true;
            }
        }
        return setEnabled(context,enabled);
    }
    private static boolean setEnabled(Context context, boolean enabled) {
        if (!available(context)) return false;
        if(enabled&&!PrivacyGate.canMeasure(context))return false;
        try {
            if(enabled){
                try{FirebaseApp.getInstance();}catch(IllegalStateException absent){
                    if(FirebaseApp.initializeApp(context.getApplicationContext())==null)return false;
                }
            }
            FirebaseAnalytics analytics = FirebaseAnalytics.getInstance(context.getApplicationContext());
            // Stop collection first and set every advertising consent explicitly.
            analytics.setAnalyticsCollectionEnabled(false);
            EnumMap<FirebaseAnalytics.ConsentType, FirebaseAnalytics.ConsentStatus> states =
                new EnumMap<>(FirebaseAnalytics.ConsentType.class);
            states.put(FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, enabled ?
                FirebaseAnalytics.ConsentStatus.GRANTED : FirebaseAnalytics.ConsentStatus.DENIED);
            states.put(FirebaseAnalytics.ConsentType.AD_STORAGE, FirebaseAnalytics.ConsentStatus.DENIED);
            states.put(FirebaseAnalytics.ConsentType.AD_USER_DATA, FirebaseAnalytics.ConsentStatus.DENIED);
            states.put(FirebaseAnalytics.ConsentType.AD_PERSONALIZATION, FirebaseAnalytics.ConsentStatus.DENIED);
            analytics.setConsent(states);
            if (!enabled) analytics.resetAnalyticsData();
            if (!prefs(context).edit().putBoolean(KEY, enabled).commit()) {
                states.put(FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, FirebaseAnalytics.ConsentStatus.DENIED);
                analytics.setConsent(states);
                return false;
            }
            if (enabled) analytics.setAnalyticsCollectionEnabled(true);
            return true;
        } catch (RuntimeException e) {
            // The emulator remains available if optional analytics cannot initialize.
            prefs(context).edit().putBoolean(KEY, false).apply();
            return false;
        }
    }
}
