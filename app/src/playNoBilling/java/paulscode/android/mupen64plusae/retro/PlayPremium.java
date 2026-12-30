package paulscode.android.mupen64plusae.retro;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;

/** Closed Play edition: no billing SDK, no receipt access or purchase flow.
 * available() identifies the Play distribution channel, never a sale. */
final class PlayPremium {
    static boolean available(){return true;}
    static boolean active(Context context){return false;}
    static boolean freeForAds(Context context){return false;}
    static void refresh(Activity activity,Runnable changed){}
    static void show(Activity activity,Runnable changed){
        if(activity==null||activity.isFinishing()||activity.isDestroyed())return;
        new AlertDialog.Builder(activity).setTitle("Retro64 Studio Premium")
            .setMessage("Esta edição de teste é gratuita e sem anúncios. A compra Premium e a restauração estão temporariamente indisponíveis. Todos os recursos do emulador continuam acessíveis.")
            .setPositiveButton("Fechar",null).show();
    }
    private PlayPremium(){}
}
