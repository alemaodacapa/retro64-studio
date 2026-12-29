package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;

import com.google.firebase.FirebaseApp;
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
        if (!PKG.equals(c.getPackageName())) return false;
        try { return FirebaseApp.getInstance() != null; }
        catch (IllegalStateException e) { return false; }
    }
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    public static void show(Activity a) {
        if (!available(a)) return;
        boolean on = prefs(a).getBoolean(KEY, false);
        AlertDialog.Builder dialog = new AlertDialog.Builder(a)
            .setTitle("Privacidade e medição")
            .setMessage("Medição opcional: permite enviar ao Google Analytics estatísticas de uso e informações técnicas do aplicativo. Não enviamos nomes de jogos, arquivos, conversas, áudio ou dados de compra. A publicidade personalizada fica desativada para este SDK. Você pode continuar usando o Retro64 com a medição desligada e mudar sua escolha aqui a qualquer momento.")
            .setNegativeButton("Fechar", null);
        dialog.setPositiveButton(on ? "Desativar medição" : "Autorizar medição", (d,w) -> {
            boolean ok = setEnabled(a, !on);
            Toast.makeText(a, ok ? (!on ? "Medição ativada" : "Medição desativada") :
                "Não foi possível alterar a medição.", Toast.LENGTH_LONG).show();
        }).show();
    }
    private static boolean setEnabled(Context context, boolean enabled) {
        if (!available(context)) return false;
        try {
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
