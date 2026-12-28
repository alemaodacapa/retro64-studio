package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.EditText;
import android.widget.Toast;
import org.json.JSONObject;
import java.net.URL;
import java.net.HttpURLConnection;
import java.security.SecureRandom;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;

/** Server-authoritative lifetime entitlement. No Mercado Pago or GitHub secrets in APK. */
public final class PremiumClient {
    private static final String API="https://fitowaylabs.com.br/retro64/api/premium/index.php?action=";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("retro64_premium_v2",Context.MODE_PRIVATE | Context.MODE_MULTI_PROCESS);}
    public static boolean active(Context c){return prefs(c).getBoolean("verified_premium",false);}
    private static boolean direct(Context c){try{return c.getPackageManager().getApplicationInfo(c.getPackageName(),android.content.pm.PackageManager.GET_META_DATA).metaData.getBoolean("retro64_direct_checkout",false);}catch(Exception e){return false;}}
    private static String code(Context c){return prefs(c).getString("recovery","");}
    private static String ensureCode(Context c){String old=code(c);if(!old.isEmpty())return old;byte[] b=new byte[32];new SecureRandom().nextBytes(b);StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));String key=s.toString();prefs(c).edit().putString("recovery",key).commit();return key;}
    private static JSONObject request(String action,String key)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(API+action).openConnection();
        c.setConnectTimeout(8000);c.setReadTimeout(25000);c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setRequestProperty("Authorization","Bearer "+key);c.setRequestProperty("Accept","application/json");c.setDoOutput(true);c.setFixedLengthStreamingMode(0);
        try{c.getOutputStream().close();if(c.getResponseCode()!=200)throw new IllegalStateException("API indisponível");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[2048];int n;while((n=in.read(buf))!=-1){if(out.size()+n>32768)throw new IllegalStateException();out.write(buf,0,n);}return new JSONObject(out.toString("UTF-8"));}
        }finally{c.disconnect();}
    }
    private static boolean trustedCheckout(String url){Uri u=Uri.parse(url);String h=u.getHost();if(h==null)return false;h=h.toLowerCase(Locale.ROOT);return "https".equals(u.getScheme())&&u.getUserInfo()==null&&u.getPort()==-1&&(h.equals("mercadopago.com.br")||h.endsWith(".mercadopago.com.br")||h.equals("mercadopago.com")||h.endsWith(".mercadopago.com"));}
    private static void notify(Activity a,String s){Toast.makeText(a,s,Toast.LENGTH_LONG).show();}
    private static boolean alive(Activity a){return !a.isFinishing()&&!a.isDestroyed();}
    private static void verified(Activity a,String key,JSONObject result){
        if(!code(a).equals(key))return;
        // A sandbox purchase cannot unlock production entitlement.
        if(result.has("premium")&&result.optBoolean("live_mode",false))prefs(a).edit().putBoolean("verified_premium",result.optBoolean("premium",false)).apply();
        else if(result.has("known")&&!result.optBoolean("known")&&!active(a))prefs(a).edit().putBoolean("verified_premium",false).apply();
    }
    public static void refresh(Activity a,Runnable changed){String key=code(a);if(key.isEmpty())return;new Thread(()->{try{JSONObject result=request("status",key);a.runOnUiThread(()->{if(!alive(a))return;verified(a,key,result);changed.run();});}catch(Exception ignored){/* preserve last verified offline entitlement */}},"Retro64-license").start();}
    private static void checkout(Activity a,Runnable changed){
        if(!direct(a)){notify(a,"Compras nesta distribuição serão disponibilizadas pelo Google Play.");return;}
        if(active(a)){notify(a,"Premium já está ativo.");return;}
        String key=ensureCode(a);notify(a,"Abrindo checkout seguro…");
        new Thread(()->{try{JSONObject result=request("checkout",key);a.runOnUiThread(()->{if(!alive(a)||!key.equals(code(a)))return;verified(a,key,result);changed.run();String url=result.optString("checkout_url","");if(trustedCheckout(url)){
            if(!result.optBoolean("live_mode",false))notify(a,"Ambiente de teste — não desbloqueia Premium real.");
            try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){notify(a,"Navegador indisponível.");}
        }else notify(a,active(a)?"Premium já ativo.":"Checkout indisponível.");});}catch(Exception e){a.runOnUiThread(()->{if(alive(a))notify(a,"Checkout indisponível. Tente novamente após a configuração do servidor.");});}},"Retro64-checkout").start();
    }
    private static void restore(Activity a,Runnable changed){
        EditText input=new EditText(a);input.setSingleLine(true);input.setHint("Código privado de recuperação");
        new AlertDialog.Builder(a).setTitle("Restaurar Premium").setMessage("Use o código privado salvo na compra. Não compartilhe esse código.").setView(input).setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(d,w)->{
            String key=input.getText().toString().trim().toLowerCase(Locale.ROOT);if(!key.matches("[a-f0-9]{64}")){notify(a,"Código inválido.");return;}
            new Thread(()->{try{JSONObject result=request("status",key);a.runOnUiThread(()->{if(!alive(a))return;if(result.optBoolean("premium")&&result.optBoolean("live_mode")){
                prefs(a).edit().putString("recovery",key).putBoolean("verified_premium",true).commit();changed.run();notify(a,"Premium restaurado.");
            }else notify(a,"Nenhuma licença ativa para este código.");});}catch(Exception e){a.runOnUiThread(()->{if(alive(a))notify(a,"Não foi possível verificar a licença.");});}},"Retro64-restore").start();
        }).show();
    }
    public static void show(Activity a,Runnable changed){
        String[] options=direct(a)?new String[]{"Desbloquear por R$ 5,00","Verificar pagamento","Salvar código de recuperação","Restaurar compra"}:new String[]{"Verificar licença","Salvar código de recuperação","Restaurar compra"};
        new AlertDialog.Builder(a).setTitle("Retro64 Studio Premium").setItems(options,(d,n)->{
            String opt=options[n];if(opt.startsWith("Desbloquear"))checkout(a,changed);
            else if(opt.startsWith("Verificar")){if(code(a).isEmpty())notify(a,"Nenhuma compra iniciada. Use Restaurar compra se já pagou.");else {notify(a,"Verificando licença no servidor…");refresh(a,()->{changed.run();notify(a,active(a)?"Premium ativo — sem anúncios":"Licença ainda não confirmada.");});}}
            else if(opt.startsWith("Salvar")){
                String key=code(a);if(key.isEmpty()){notify(a,"Inicie uma compra antes de salvar o código.");return;}
                new AlertDialog.Builder(a).setTitle("Código privado de recuperação").setMessage("Guarde em local protegido. Quem tem este código pode restaurar a licença. Não compartilhe.").setNegativeButton("Fechar",null).setPositiveButton("Copiar",(x,y)->{
                    ClipboardManager cb=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(cb!=null){ClipData clip=ClipData.newPlainText("Retro64 — código privado",key);if(android.os.Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extra=new android.os.PersistableBundle();extra.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extra);}cb.setPrimaryClip(clip);notify(a,"Código copiado.");}
                }).show();
            }else restore(a,changed);
        }).setNegativeButton("Fechar",null).show();
    }
    private PremiumClient(){}
}
