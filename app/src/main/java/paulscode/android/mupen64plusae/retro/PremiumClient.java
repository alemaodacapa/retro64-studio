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
import java.util.ArrayList;
import java.util.Arrays;

/** Server-authoritative lifetime entitlement. No Mercado Pago or GitHub secrets in APK. */
public final class PremiumClient {
    private static String api(Context c){
        String host="hubplayer.com.br";
        try{String candidate=c.getPackageManager().getApplicationInfo(c.getPackageName(),android.content.pm.PackageManager.GET_META_DATA).metaData.getString("retro64_premium_host");
            if("hubplayer.com.br".equals(candidate)||"fitowaylabs.com.br".equals(candidate))host=candidate;
        }catch(Exception ignored){}
        return "hubplayer.com.br".equals(host)?"https://hubplayer.com.br/?p=retro64_api&action=":"https://"+host+"/retro64/api/premium/index.php?action=";
    }
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("retro64_premium_v2",Context.MODE_PRIVATE | Context.MODE_MULTI_PROCESS);}
    public static boolean active(Context c){return prefs(c).getBoolean("verified_premium",false)||PlayPremium.active(c);}
    public static boolean play(){return PlayPremium.available();}
    public static boolean direct(Context c){try{return c.getPackageManager().getApplicationInfo(c.getPackageName(),android.content.pm.PackageManager.GET_META_DATA).metaData.getBoolean("retro64_direct_checkout",false);}catch(Exception e){return false;}}
    private static String code(Context c){return prefs(c).getString("recovery","");}
    private static synchronized String ensureCode(Context c){String old=code(c);if(!old.isEmpty())return old;byte[] b=new byte[32];new SecureRandom().nextBytes(b);StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));String key=s.toString();prefs(c).edit().putString("recovery",key).commit();return key;}
    private static boolean hub(Context c){return api(c).startsWith("https://hubplayer.com.br/");}
    private static JSONObject request(Context context,String action,String key)throws Exception{return request(context,action,key,null);}
    private static JSONObject request(Context context,String action,String key,String email)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(api(context)+action).openConnection();
        c.setConnectTimeout(8000);c.setReadTimeout("paypal_checkout".equals(action)||"status".equals(action)?75000:25000);c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setRequestProperty("Authorization","Bearer "+key);c.setRequestProperty("Accept","application/json");c.setDoOutput(true);byte[] body=email==null?new byte[0]:new JSONObject().put("email",email).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(body.length);
        try{try(java.io.OutputStream out=c.getOutputStream()){out.write(body);}int http=c.getResponseCode();
            if(http!=200){String error="";try(InputStream in=c.getErrorStream()){if(in!=null)error=readJson(in).optString("error","");}catch(Exception ignored){}
                throw new CheckoutException(http,error);}
            try(InputStream in=c.getInputStream()){return readJson(in);}
        }finally{c.disconnect();}
    }
    private static JSONObject readJson(InputStream in)throws Exception{
        try(ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[2048];int n;while((n=in.read(buf))!=-1){if(out.size()+n>32768)throw new IllegalStateException();out.write(buf,0,n);}return new JSONObject(out.toString("UTF-8"));}
    }
    private static final class CheckoutException extends Exception{
        final int http;final String reason;
        CheckoutException(int http,String reason){this.http=http;this.reason=reason;}
    }
    private static String failureMessage(Exception e){
        if(e instanceof CheckoutException){CheckoutException x=(CheckoutException)e;
            if(x.http==404)return "API de pagamento não localizada. Atualize o app ou fale com o suporte.";
            if("license_storage_unavailable".equals(x.reason))return "A loja Premium está sendo preparada. Nenhuma cobrança foi realizada.";
            if("payment_disabled".equals(x.reason)||"checkout_not_configured".equals(x.reason)||"paypal_not_configured".equals(x.reason)||"migration_required".equals(x.reason))return "Checkout desativado no HubPlayer. Tente novamente mais tarde.";
            if("legacy_payment_pending".equals(x.reason)||x.http==409)return "Já existe uma tentativa pendente. Verifique o pagamento antes de tentar novamente.";
            if("email_required".equals(x.reason))return "Informe um e-mail válido.";
            if(x.http==429)return "Muitas tentativas. Aguarde um minuto.";
        }
        return "Não foi possível abrir o checkout. Se já iniciou um pagamento, verifique-o antes de tentar novamente.";
    }
    private static boolean trustedCheckout(String url){Uri u=Uri.parse(url);String h=u.getHost();if(h==null)return false;h=h.toLowerCase(Locale.ROOT);return "https".equals(u.getScheme())&&u.getUserInfo()==null&&u.getPort()==-1&&(h.equals("mercadopago.com.br")||h.endsWith(".mercadopago.com.br")||h.equals("mercadopago.com")||h.endsWith(".mercadopago.com"));}
    private static void notify(Activity a,String s){Toast.makeText(a,s,Toast.LENGTH_LONG).show();}
    private static boolean alive(Activity a){return !a.isFinishing()&&!a.isDestroyed();}
    private static void verified(Activity a,String key,JSONObject result){
        if(!code(a).equals(key))return;
        // A sandbox purchase cannot unlock production entitlement.
        if(result.has("premium")&&result.optBoolean("live_mode",false)&&result.optBoolean("known",true))prefs(a).edit().putBoolean("verified_premium",result.optBoolean("premium",false)).apply();
        else if(result.has("known")&&!result.optBoolean("known")&&!active(a))prefs(a).edit().putBoolean("verified_premium",false).apply();
    }
    public static void refresh(Activity a,Runnable changed){if(play())PlayPremium.refresh(a,changed);String key=code(a);if(key.isEmpty())return;new Thread(()->{try{JSONObject result=request(a,"status",key);a.runOnUiThread(()->{if(!alive(a))return;verified(a,key,result);changed.run();});}catch(Exception ignored){/* preserve last verified offline entitlement */}},"Retro64-license").start();}
    private static void showPix(Activity a,String key,JSONObject result,Runnable changed){
        String payload=result.optString("pix_payload"),txid=result.optString("pix_txid");
        if(!result.optBoolean("live_mode")||result.optInt("price_cents")!=500||!result.optString("pix_key").equals("atendimento@monetizabrasil.com.br")||!txid.matches("[A-Z0-9]{1,25}")||payload.length()>1000||!payload.startsWith("000201")||!payload.contains("54045.00")||!payload.contains("atendimento@monetizabrasil.com.br")){
            notify(a,"Pix indisponível ou inválido.");return;
        }
        android.widget.LinearLayout root=new android.widget.LinearLayout(a);root.setOrientation(1);root.setPadding(24,16,24,8);
        android.widget.TextView info=new android.widget.TextView(a);info.setText("R$ 5,00 • pagamento único. Confira o beneficiário no seu banco.\nReferência: "+txid+"\nPremium permanece pendente até o crédito ser conciliado.");root.addView(info);
        try{com.google.zxing.common.BitMatrix matrix=new com.google.zxing.qrcode.QRCodeWriter().encode(payload,com.google.zxing.BarcodeFormat.QR_CODE,640,640);
            android.graphics.Bitmap bmp=android.graphics.Bitmap.createBitmap(matrix.getWidth(),matrix.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
            int[] pixels=new int[matrix.getWidth()*matrix.getHeight()];for(int y=0;y<matrix.getHeight();y++)for(int x=0;x<matrix.getWidth();x++)pixels[y*matrix.getWidth()+x]=matrix.get(x,y)?0xff000000:0xffffffff;
            bmp.setPixels(pixels,0,matrix.getWidth(),0,0,matrix.getWidth(),matrix.getHeight());android.widget.ImageView qr=new android.widget.ImageView(a);qr.setImageBitmap(bmp);qr.setAdjustViewBounds(true);int side=(int)(240*a.getResources().getDisplayMetrics().density);android.widget.LinearLayout.LayoutParams lp=new android.widget.LinearLayout.LayoutParams(side,side);lp.gravity=android.view.Gravity.CENTER;root.addView(qr,lp);
        }catch(Exception ignored){notify(a,"Use Pix copia e cola.");}
        android.widget.ScrollView sc=new android.widget.ScrollView(a);sc.addView(root);
        new AlertDialog.Builder(a).setTitle("Pix alternativo • R$ 5,00").setView(sc).setNegativeButton("Fechar",null)
            .setNeutralButton("Copiar Pix",(d,w)->{ClipboardManager cb=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(cb!=null){cb.setPrimaryClip(ClipData.newPlainText("Pix Retro64",payload));notify(a,"Pix copia e cola copiado.");}})
            .setPositiveButton("Verificar pagamento",(d,w)->refresh(a,()->{changed.run();notify(a,active(a)?"Premium ativo":"Pagamento ainda pendente de conciliação.");})).show();
    }
    private static void checkout(Activity a,Runnable changed,boolean pixOnly){
        if(!direct(a)){notify(a,"Compras ainda não disponíveis nesta versão.");return;}
        if(hub(a)&&!pixOnly){EditText email=new EditText(a);email.setSingleLine(true);email.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);email.setHint("E-mail do comprador");
            new AlertDialog.Builder(a).setTitle("Retro64 Studio Premium — R$ 5,00").setMessage("Pagamento único. Escolha Pix com QR Code ou Copia e Cola, cartão de crédito ou débito disponível no checkout oficial do Mercado Pago. Informe seu e-mail.").setView(email).setNegativeButton("Cancelar",null).setPositiveButton("Pagar no Mercado Pago",(d,w)->{String value=email.getText().toString().trim();if(!android.util.Patterns.EMAIL_ADDRESS.matcher(value).matches()){notify(a,"E-mail inválido.");return;}startCheckout(a,changed,false,value);}).show();return;}
        startCheckout(a,changed,pixOnly,null);
    }
    private static void startCheckout(Activity a,Runnable changed,boolean pixOnly,String email){
        if(!direct(a)){notify(a,"Compras nesta distribuição serão disponibilizadas pelo Google Play.");return;}
        if(active(a)){notify(a,"Premium já está ativo.");return;}
        String key=ensureCode(a);notify(a,pixOnly?"Gerando Pix alternativo…":"Abrindo checkout seguro…");
        new Thread(()->{try{JSONObject result;
            try{result=request(a,pixOnly?"pix":"checkout",key,email);}catch(Exception e){if(pixOnly||hub(a))throw e;result=request(a,"pix",key);}
            final JSONObject response=result;a.runOnUiThread(()->{if(!alive(a)||!key.equals(code(a)))return;boolean old=active(a);verified(a,key,response);if(old!=active(a))changed.run();
                if(response.has("pix_payload")){showPix(a,key,response,changed);return;}
                String url=response.optString("checkout_url","");if(trustedCheckout(url)){
                    if(!response.optBoolean("live_mode",false))notify(a,"Ambiente de teste — não desbloqueia Premium real.");
                    try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){notify(a,"Navegador indisponível.");}
                }else notify(a,active(a)?"Premium já ativo.":"Checkout indisponível.");
            });
        }catch(Exception e){a.runOnUiThread(()->{if(alive(a))notify(a,failureMessage(e));});}},"Retro64-checkout").start();
    }
    private static void restore(Activity a,Runnable changed){
        EditText input=new EditText(a);input.setSingleLine(true);input.setHint("Código privado de recuperação");
        new AlertDialog.Builder(a).setTitle("Restaurar Premium").setMessage("Use o código privado salvo na compra. Não compartilhe esse código.").setView(input).setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(d,w)->{
            String key=input.getText().toString().trim().toLowerCase(Locale.ROOT);if(!key.matches("[a-f0-9]{64}")){notify(a,"Código inválido.");return;}
            new Thread(()->{try{JSONObject result=request(a,"status",key);a.runOnUiThread(()->{if(!alive(a))return;if(result.optBoolean("premium")&&result.optBoolean("live_mode")){
                prefs(a).edit().putString("recovery",key).putBoolean("verified_premium",true).commit();changed.run();notify(a,"Premium restaurado.");
            }else notify(a,"Nenhuma licença ativa para este código.");});}catch(Exception e){a.runOnUiThread(()->{if(alive(a))notify(a,"Não foi possível verificar a licença.");});}},"Retro64-restore").start();
        }).show();
    }
    private static JSONObject directHealth(Context context)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(api(context)+"health").openConnection();
        c.setConnectTimeout(4000);c.setReadTimeout(6000);c.setInstanceFollowRedirects(false);
        c.setRequestMethod("GET");c.setRequestProperty("Accept","application/json");
        try{if(c.getResponseCode()!=200)throw new IllegalStateException("health unavailable");
            try(InputStream in=c.getInputStream()){return readJson(in);}
        }finally{c.disconnect();}
    }
    private static void checkoutPaypal(Activity a,Runnable changed){
        if(play()||!DirectSupport.available(a)||!hub(a))return;
        if(active(a)){notify(a,"Premium já está ativo.");return;}
        new AlertDialog.Builder(a).setTitle("Retro64 Studio Premium — R$ 5,00")
            .setMessage("Pagamento único pelo PayPal. Remove os anúncios do app após confirmação do pagamento. Salve seu código de recuperação depois de iniciar a compra. Não há assinatura.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Pagar com PayPal",(d,w)->{
                if(active(a)){notify(a,"Premium já está ativo.");return;}
                String key=ensureCode(a);notify(a,"Preparando checkout seguro…");
                new Thread(()->{try{
                    JSONObject result=request(a,"paypal_checkout",key);
                    a.runOnUiThread(()->{if(!alive(a)||!key.equals(code(a)))return;
                        boolean old=active(a);verified(a,key,result);
                        if(old!=active(a))changed.run();
                        if(active(a)){notify(a,"Premium já está ativo.");return;}
                        String url=result.optString("checkout_url","");
                        if(!result.optBoolean("live_mode")||result.optInt("price_cents")!=500
                            ||!"paypal".equals(result.optString("provider"))||!DirectSupport.trustedCheckout(url)){
                            notify(a,"Checkout PayPal indisponível.");return;
                        }
                        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));notify(a,"Após pagar, volte ao app e selecione Verificar pagamento.");}
                        catch(Exception e){notify(a,"Navegador indisponível.");}
                    });
                }catch(Exception e){a.runOnUiThread(()->{if(alive(a))notify(a,failureMessage(e));});}},"Retro64-paypal").start();
            }).show();
    }
    public static void show(Activity a,Runnable changed){
        if(play()){PlayPremium.show(a,changed);return;}
        if(!direct(a)){
            new AlertDialog.Builder(a).setTitle("Retro64 Studio Premium").setMessage("Compras ainda não disponíveis nesta versão.").setPositiveButton("Fechar",null).show();
            return;
        }
        if(hub(a)&&DirectSupport.available(a)){
            notify(a,"Consultando opções de pagamento…");
            new Thread(()->{
                boolean paypal=false,donate=false;
                try{JSONObject h=directHealth(a);paypal=h.optBoolean("ok")&&h.optBoolean("paypal_available")&&h.optBoolean("live_mode")&&h.optInt("price_cents")==500;donate=h.optBoolean("donation_available");}catch(Exception ignored){}
                final boolean pp=paypal,don=donate;
                a.runOnUiThread(()->{if(alive(a))showDirectMenu(a,changed,pp,don);});
            },"Retro64-payment-options").start();
            return;
        }
        showDirectMenu(a,changed,false,false);
    }
    private static void showDirectMenu(Activity a,Runnable changed,boolean paypal,boolean donation){
        if(play()||!direct(a))return;
        ArrayList<String> choices=new ArrayList<>();
        if(!active(a)){
            if(hub(a)){choices.add("Pagar R$ 5,00 — Pix ou cartão");if(paypal)choices.add("PayPal — remover anúncios por R$ 5,00");}
            else choices.addAll(Arrays.asList("Desbloquear por R$ 5,00","Pix alternativo"));
        }
        choices.addAll(Arrays.asList("Verificar pagamento","Salvar código de recuperação","Restaurar compra"));
        if(donation)choices.add("Doar — apoio voluntário pelo PayPal");
        String[] options=choices.toArray(new String[0]);
        new AlertDialog.Builder(a).setTitle("Retro64 Studio Premium").setItems(options,(d,n)->{
            String opt=options[n];if(opt.startsWith("Desbloquear")||opt.startsWith("Pagar R$"))checkout(a,changed,false);
            else if(opt.startsWith("PayPal —"))checkoutPaypal(a,changed);
            else if(opt.startsWith("Doar —"))DirectSupport.donate(a);
            else if(opt.equals("Pix alternativo"))checkout(a,changed,true);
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
