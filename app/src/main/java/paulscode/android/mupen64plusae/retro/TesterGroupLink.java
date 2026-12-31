package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/** Voluntary tester-only external invitation; no automatic evidence upload or chat SDK. */
public final class TesterGroupLink {
    public static final String INVITE_URL = "https://chat.whatsapp.com/EknD3YnbfknCFbK9CcsZoY";

    private TesterGroupLink() {}

    public static boolean available(Activity activity) {
        return CommunityLink.available(activity);
    }

    public static void confirm(Activity activity) {
        if (!available(activity)) return;
        StudioUi.dialog(activity)
                .setTitle("Grupo de testadores no WhatsApp")
                .setMessage("Canal opcional para testadores convidados. Você pode compartilhar prints do teste e relatar problemas. Antes de enviar, oculte nomes, e-mails, senhas, notificações e outros dados pessoais. O WhatsApp é um serviço externo e seu número e perfil podem ficar visíveis aos membros do grupo. O Retro64 Studio não envia prints ou informações automaticamente. Deseja abrir o convite?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Abrir WhatsApp", (dialog, which) -> open(activity))
                .show();
    }

    private static void open(Activity activity) {
        // Recheck the same family/age protection after explicit opt-in.
        if (!available(activity)) return;
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(INVITE_URL));
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            activity.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(activity, "Não há um aplicativo ou navegador disponível para abrir o grupo de testadores.", Toast.LENGTH_LONG).show();
        }
    }
}
