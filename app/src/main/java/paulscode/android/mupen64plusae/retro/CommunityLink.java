package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/** Optional outbound community invitation. No SDK, account data, background request or embedded chat. */
public final class CommunityLink {
    public static final String INVITE_URL = "https://discord.gg/b8GaRq58w";

    private CommunityLink() {}

    public static boolean available(Activity activity) {
        return activity != null && !activity.isFinishing() && !activity.isDestroyed()
                && PrivacyGate.canPlay(activity) && !PrivacyGate.protectedMode(activity);
    }

    public static void confirm(Activity activity) {
        if (!available(activity)) return;
        StudioUi.dialog(activity).setTitle("Comunidade HubPlayer no Discord")
                .setMessage("O Discord é um serviço externo. Entre somente se atender à idade mínima da plataforma e tiver autorização do responsável quando aplicável. A comunidade HubPlayer é independente, não oficial da Nintendo. O aplicativo não envia sua idade, conta, ROMs ou registros de uso ao Discord. Deseja abrir o convite?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Abrir Discord", (dialog, which) -> open(activity))
                .show();
    }

    private static void open(Activity activity) {
        // Recheck local family restrictions after the user's explicit confirmation.
        if (!available(activity)) return;
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(INVITE_URL));
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            activity.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(activity, "Não há um aplicativo ou navegador disponível para abrir o convite do Discord.", Toast.LENGTH_LONG).show();
        }
    }
}
