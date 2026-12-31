package paulscode.android.mupen64plusae.retro;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import paulscode.android.mupen64plusae.BuildConfig;

/** Explains optional access before first use; Android remains responsible for granting it. */
public final class PermissionCenter {
    private static final String PREFS = "retro64_permissions";
    private static final String SEEN = "intro_v1";
    public static final int REVIEW_REQUEST = 6419;
    private PermissionCenter() {}

    public static boolean hasSeen(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SEEN, false);
    }
    public static void markSeen(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(SEEN, true).apply();
    }
    public static boolean granted(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasBluetooth(Context context) {
        return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH);
    }

    private static void addIfMissing(Context context, ArrayList<String> permissions, String permission) {
        if (!granted(context, permission)) permissions.add(permission);
    }

    public static String[] missing(Context context) {
        ArrayList<String> permissions = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 29)
            addIfMissing(context, permissions, Manifest.permission.RECORD_AUDIO);
        // Only paired Bluetooth devices are used. Discovery is delegated to Android Settings.
        if (Build.VERSION.SDK_INT >= 31 && hasBluetooth(context))
            addIfMissing(context, permissions, Manifest.permission.BLUETOOTH_CONNECT);
        if (Build.VERSION.SDK_INT >= 33)
            addIfMissing(context, permissions, Manifest.permission.POST_NOTIFICATIONS);
        // Legacy shared storage is used only for compatibility on Android 9 or
        // the direct variant on Android 10. Newer versions use user-selected URIs.
        if (Build.VERSION.SDK_INT <= 28 || (Build.VERSION.SDK_INT == 29 && !BuildConfig.RETRO64_PLAY_DISTRIBUTION)) {
            addIfMissing(context, permissions, Manifest.permission.READ_EXTERNAL_STORAGE);
            addIfMissing(context, permissions, Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        return permissions.toArray(new String[0]);
    }

    public static boolean requestMissing(Activity activity, int requestCode) {
        String[] permissions = missing(activity);
        if (permissions.length == 0) return false;
        ActivityCompat.requestPermissions(activity, permissions, requestCode);
        return true;
    }

    private static String status(Context context, String permission) {
        return granted(context, permission) ? "Autorizado" : "Não autorizado";
    }

    private static String explanation(Context context) {
        StringBuilder text = new StringBuilder();
        if (Build.VERSION.SDK_INT >= 29)
            text.append("Áudio interno: ").append(status(context, Manifest.permission.RECORD_AUDIO))
                .append(". O Android chama essa permissão de microfone, mas a captura do Studio usa somente o áudio do emulador.\n\n")
                .append("Gravação de tela: confirmação do Android a cada gravação. Nada começa automaticamente.\n\n");
        else text.append("Gravação de tela e áudio interno: disponível a partir do Android 10.\n\n");
        if (hasBluetooth(context))
            text.append("Dispositivos por perto / Bluetooth: ")
                .append(Build.VERSION.SDK_INT >= 31 ? status(context, Manifest.permission.BLUETOOTH_CONNECT) : "acesso do Android")
                .append(". Controle do jogador 2 com aparelhos já pareados.\n\n");
        else text.append("Bluetooth: indisponível neste aparelho.\n\n");
        text.append("Arquivos e mídia: escolha ROMs, pastas, fotos e vídeos nos seletores do Android. O Studio guarda suas gravações no aparelho.\n\n");
        if (Build.VERSION.SDK_INT <= 28 || (Build.VERSION.SDK_INT == 29 && !BuildConfig.RETRO64_PLAY_DISTRIBUTION))
            text.append("Armazenamento antigo: ")
                .append(granted(context, Manifest.permission.READ_EXTERNAL_STORAGE) && granted(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ? "Autorizado" : "Não autorizado")
                .append(". Usado apenas nas funções antigas de arquivos.\n\n");
        text.append("Rede: conexão de internet para serviços disponíveis, sem diálogo de permissão. ")
            .append(BuildConfig.RETRO64_PLAY_DISTRIBUTION
                    ? "Multijogador local por controle Bluetooth; salas Wi-Fi antigas indisponíveis nesta edição.\n\n"
                    : "Conexões de jogo dependem da rede e do recurso escolhido.\n\n");
        if (Build.VERSION.SDK_INT >= 33)
            text.append("Notificações: ").append(status(context, Manifest.permission.POST_NOTIFICATIONS)).append(". Avisos e controles de gravação.\n\n");
        else text.append("Notificações: avisos e controles de gravação.\n\n");
        text.append("Você pode continuar sem autorizar e alterar as escolhas depois. O jogo offline não depende dessas permissões opcionais.");
        return text.toString();
    }

    public static AlertDialog showFirstRun(Activity activity, Runnable configure, Runnable skip) {
        return new AlertDialog.Builder(activity)
            .setTitle("Permissões e acessos do Retro64")
            .setMessage(explanation(activity))
            .setPositiveButton("Configurar agora", (d, w) -> configure.run())
            .setNegativeButton("Continuar sem permissões", (d, w) -> skip.run())
            .setCancelable(false)
            .show();
    }

    public static void showReview(Activity activity) {
        new AlertDialog.Builder(activity)
            .setTitle("Permissões e acessos do Retro64")
            .setMessage(explanation(activity))
            .setPositiveButton("Configurar agora", (d, w) -> requestMissing(activity, REVIEW_REQUEST))
            .setNeutralButton("Ajustes do Android", (d, w) -> {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", activity.getPackageName(), null));
                activity.startActivity(intent);
            })
            .setNegativeButton("Fechar", null).show();
    }
}
