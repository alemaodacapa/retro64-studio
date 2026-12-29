package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/** Only compiled into the direct HubPlayer APK; no external URL in the Play source set. */
final class DirectSupport {
    private static final String DONATE = "https://www.paypal.com/donate/?hosted_button_id=QGXLUQ9XUJAFA";
    static boolean available(Context c){return PremiumClient.direct(c)&&!PremiumClient.play();}
    static boolean trustedCheckout(String url){
        try{
            Uri u=Uri.parse(url);String token=u.getQueryParameter("token");
            return "https".equals(u.getScheme())&&"www.paypal.com".equalsIgnoreCase(u.getHost())
                &&u.getUserInfo()==null&&u.getPort()==-1&&"/checkoutnow".equals(u.getPath())
                &&token!=null&&token.matches("[A-Z0-9]{8,64}")&&u.getFragment()==null;
        }catch(Exception e){return false;}
    }
    static void donate(Activity a){
        if(!available(a))return;
        new AlertDialog.Builder(a).setTitle("Apoie o Retro64 Studio")
            .setMessage("A contribuição é voluntária, no valor que você escolher. Não remove anúncios e não altera sua licença Premium.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Doar pelo PayPal",(d,w)->{
                if(!available(a))return;
                try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(DONATE)));}
                catch(Exception e){Toast.makeText(a,"Navegador indisponível.",Toast.LENGTH_LONG).show();}
            }).show();
    }
    private DirectSupport(){}
}
