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
import java.util.List;
import java.util.WeakHashMap;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import org.json.JSONArray;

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
    public static boolean active(Context c){return play()?PlayPremium.active(c):direct(c)&&code(c).matches("[a-f0-9]{64}")&&prefs(c).getBoolean("verified_premium",false);}
    public static boolean play(){return PlayPremium.available();}
    public static boolean verifiedFreeForAds(Context c){return play()?PlayPremium.freeForAds(c):!active(c);}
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
        if(play()||!direct(a)||!code(a).equals(key)||!result.optBoolean("live_mode",false))return;
        // Only an explicit authoritative live status can grant/revoke an entitlement.
        boolean before=active(a);
        boolean next=EntitlementPolicy.resolve(before,result.optBoolean("live_mode",false),
            result.has("known"),result.optBoolean("known",false),result.has("premium"),result.optBoolean("premium",false));
        if(before!=next)prefs(a).edit().putBoolean("verified_premium",next).commit();
        if(before!=active(a))entitlementChanged(a);
    }
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final String CHANGE_ACTION="br.com.hubplayer.retro64studio.ENTITLEMENT_CHANGED";
    private static final WeakHashMap<Activity,Runnable> WATCHERS=new WeakHashMap<>();
    private static final WeakHashMap<Activity,android.content.BroadcastReceiver> RECEIVERS=new WeakHashMap<>();
    /** Not exported; only package-private state is signaled. No receipt, token, or key is transmitted. */
    static void entitlementChanged(Context c){
        c.sendBroadcast(new Intent(CHANGE_ACTION).setPackage(c.getPackageName()));
    }
    private static final java.util.concurrent.atomic.AtomicBoolean STATUS_IN_FLIGHT=new java.util.concurrent.atomic.AtomicBoolean();
    private static long statusSequence;
    public static void refresh(Activity a,Runnable changed){refresh(a,changed,false);}
    private static void refresh(Activity a,Runnable changed,boolean automatic){
        if(play()){PlayPremium.refresh(a,changed);return;}
        if(!direct(a))return;
        String key=code(a);if(!key.matches("[a-f0-9]{64}"))return;
        if(!STATUS_IN_FLIGHT.compareAndSet(false,true)){
            if(!automatic&&alive(a))notify(a,"Verificação já em andamento. Aguarde a confirmação.");
            return;
        }
        final long sequence=++statusSequence;
        new Thread(()->{
            JSONObject latest=null;
            try{latest=request(a,"status",key);}catch(Exception ignored){/* preserve last verified offline entitlement */}
            final JSONObject result=latest;
            a.runOnUiThread(()->{
                try{
                    if(result!=null&&sequence==statusSequence&&key.equals(code(a))){
                        // Persist verified status even if the user opened another Activity while waiting.
                        verified(a,key,result);
                        if(alive(a)&&changed!=null)changed.run();
                    }else if(!automatic&&alive(a))notify(a,"Não foi possível confirmar agora. Sua licença verificada foi preservada.");
                }finally{STATUS_IN_FLIGHT.set(false);}
            });
        },"Retro64-license").start();
    }
    /** Foreground-only check. A pending hosted payment can become confirmed without another tap. */
    public static void watch(Activity a,Runnable changed){
        unwatch(a);
        final Runnable task=new Runnable(){boolean first=true;boolean last=active(a);
            public void run(){
                if(!alive(a)||WATCHERS.get(a)!=this)return;
                boolean now=active(a);
                if(now!=last){last=now;if(changed!=null)changed.run();}
                if(first||play()||(!now&&code(a).matches("[a-f0-9]{64}")))refresh(a,()->{
                    boolean next=active(a);
                    if(next!=last){last=next;if(changed!=null)changed.run();}
                },true);
                first=false;
                MAIN.postDelayed(this,30000);
            }};
        WATCHERS.put(a,task);
        android.content.BroadcastReceiver receiver=new android.content.BroadcastReceiver(){
            @Override public void onReceive(Context context,Intent intent){
                if(alive(a)&&WATCHERS.containsKey(a)&&CHANGE_ACTION.equals(intent.getAction())&&changed!=null)changed.run();
            }};
        try{
            androidx.core.content.ContextCompat.registerReceiver(a,receiver,new android.content.IntentFilter(CHANGE_ACTION),androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
            RECEIVERS.put(a,receiver);
        }catch(RuntimeException ignored){/* foreground polling still checks receipt state */}
        task.run();
    }
    public static void unwatch(Activity a){
        Runnable task=WATCHERS.remove(a);if(task!=null)MAIN.removeCallbacks(task);
        android.content.BroadcastReceiver receiver=RECEIVERS.remove(a);
        if(receiver!=null)try{a.unregisterReceiver(receiver);}catch(IllegalArgumentException ignored){}
    }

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
        paulscode.android.mupen64plusae.retro.StudioUi.dialog(a).setTitle("Pix alternativo • R$ 5,00").setView(sc).setNegativeButton("Fechar",null)
            .setNeutralButton("Copiar Pix",(d,w)->{ClipboardManager cb=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(cb!=null){cb.setPrimaryClip(ClipData.newPlainText("Pix Retro64",payload));notify(a,"Pix copia e cola copiado.");}})
            .setPositiveButton("Verificar pagamento",(d,w)->refresh(a,()->{changed.run();notify(a,active(a)?"Premium ativo":"Pagamento ainda pendente de conciliação.");})).show();
    }
    private static void checkout(Activity a,Runnable changed,boolean pixOnly){
        if(!direct(a)){notify(a,"Compras ainda não disponíveis nesta versão.");return;}
        if(hub(a)&&!pixOnly){EditText email=new EditText(a);email.setSingleLine(true);email.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);email.setHint("E-mail do comprador");
            paulscode.android.mupen64plusae.retro.StudioUi.dialog(a).setTitle("Retro64 Studio Premium — R$ 5,00").setMessage("Pagamento único no checkout oficial do Mercado Pago. Os meios de pagamento disponíveis são exibidos pelo provedor. Informe seu e-mail.").setView(email).setNegativeButton("Cancelar",null).setPositiveButton("Pagar no Mercado Pago",(d,w)->{String value=email.getText().toString().trim();if(!android.util.Patterns.EMAIL_ADDRESS.matcher(value).matches()){notify(a,"E-mail inválido.");return;}startCheckout(a,changed,false,value);}).show();return;}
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
                String url=response.optString("checkout_url","");if(trustedCheckout(url)&&response.optBoolean("live_mode",false)&&response.optInt("price_cents")==500){
                    try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){notify(a,"Navegador indisponível.");}
                }else notify(a,active(a)?"Premium já ativo.":"Checkout indisponível.");
            });
        }catch(Exception e){a.runOnUiThread(()->{if(alive(a))notify(a,failureMessage(e));});}},"Retro64-checkout").start();
    }
    private static void restore(Activity a,Runnable changed){
        EditText input=new EditText(a);input.setSingleLine(true);input.setHint("Código privado de recuperação");
        paulscode.android.mupen64plusae.retro.StudioUi.dialog(a).setTitle("Restaurar Premium").setMessage("Use o código privado salvo na compra. Não compartilhe esse código.").setView(input).setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(d,w)->{
            String key=input.getText().toString().trim().toLowerCase(Locale.ROOT);if(!key.matches("[a-f0-9]{64}")){notify(a,"Código inválido.");return;}
            new Thread(()->{try{JSONObject result=request(a,"status",key);a.runOnUiThread(()->{if(!alive(a))return;if(EntitlementPolicy.resolve(false,result.optBoolean("live_mode",false),result.has("known"),result.optBoolean("known",false),result.has("premium"),result.optBoolean("premium",false))){
                prefs(a).edit().putString("recovery",key).putBoolean("verified_premium",true).commit();entitlementChanged(a);changed.run();notify(a,"Premium restaurado.");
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
        paulscode.android.mupen64plusae.retro.StudioUi.dialog(a).setTitle("Retro64 Studio Premium — R$ 5,00")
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
    private static final class Availability{
        final boolean mercado,paypal,donation,standalonePix;
        final List<String> methods;
        Availability(JSONObject h){
            boolean live=h.optBoolean("ok",false)&&h.optBoolean("live_mode",false)&&h.optInt("price_cents")==500;
            mercado=live&&h.optBoolean("checkout_available",false);
            paypal=live&&h.optBoolean("paypal_available",false);
            donation=h.optBoolean("donation_available",false);
            standalonePix=live&&h.optBoolean("standalone_pix_available",false);
            ArrayList<String> m=new ArrayList<>();JSONArray advertised=h.optJSONArray("payment_methods");
            if(mercado&&advertised!=null)for(int i=0;i<advertised.length();i++){
                String providerMethod=advertised.optString(i);
                String label="pix".equals(providerMethod)&&h.optBoolean("pix_available",false)?"Pix":
                    "credit_card".equals(providerMethod)?"Cartão de crédito":
                    "debit_card".equals(providerMethod)?"Cartão de débito":null;
                if(label!=null&&!m.contains(label))m.add(label);
            }
            methods=m;
        }
    }
    private static Availability availability(Activity a){
        try{return new Availability(directHealth(a));}catch(Exception unavailable){return new Availability(new JSONObject());}
    }
    /** Donation is independent of entitlement and never available in the Play variant. */
    public static void updateDonationButton(Activity a,View button){
        if(button==null)return;
        button.setVisibility(View.GONE);
        if(play()||!DirectSupport.available(a)||!hub(a)||!PrivacyGate.showHouse(a))return;
        new Thread(()->{
            boolean enabled=availability(a).donation;
            a.runOnUiThread(()->{if(!alive(a))return;button.setVisibility(enabled&&PrivacyGate.showHouse(a)?View.VISIBLE:View.GONE);
                button.setOnClickListener(v->requestDonation(a,button));});
        },"Retro64-support-options").start();
    }
    private static void requestDonation(Activity a,View button){
        if(play()||!DirectSupport.available(a)||!hub(a)||!PrivacyGate.showHouse(a))return;
        new Thread(()->{
            boolean enabled=availability(a).donation;
            a.runOnUiThread(()->{if(!alive(a))return;if(enabled&&PrivacyGate.showHouse(a))DirectSupport.donate(a);
                else {button.setVisibility(View.GONE);notify(a,"Contribuições indisponíveis no momento.");}});
        },"Retro64-support").start();
    }
    public static void show(Activity a,Runnable changed){
        if(play()){PlayPremium.show(a,changed);return;}
        if(!direct(a)){
            paulscode.android.mupen64plusae.retro.StudioUi.dialog(a).setTitle("Retro64 Studio Premium").setMessage("Compras ainda não disponíveis nesta versão.").setPositiveButton("Fechar",null).show();
            return;
        }
        notify(a,"Consultando opções de pagamento…");
        new Thread(()->{
            Availability options=availability(a);
            a.runOnUiThread(()->{if(alive(a))showDirectMenu(a,changed,options);});
        },"Retro64-payment-options").start();
    }
    private static void showDirectMenu(Activity a,Runnable changed,Availability available){
        if(play()||!direct(a))return;
        ArrayList<String> choices=new ArrayList<>();
        if(!active(a)&&PrivacyGate.showHouse(a)){
            if(available.mercado){
                if(available.methods.isEmpty())choices.add("Mercado Pago — R$ 5,00");
                else for(String method:available.methods)choices.add(method+" via Mercado Pago — R$ 5,00");
            }
            if(available.standalonePix)choices.add("Pix alternativo — R$ 5,00");
            if(available.paypal&&DirectSupport.available(a)&&hub(a))choices.add("PayPal — R$ 5,00");
            if(choices.isEmpty())choices.add("Pagamentos temporariamente indisponíveis");
        }
        if(!PrivacyGate.showHouse(a)&&!active(a))choices.add("Compras: consulte a faixa etária nas configurações");
        choices.addAll(Arrays.asList("Verificar pagamento","Salvar código de recuperação","Restaurar compra"));
        String[] options=choices.toArray(new String[0]);
        paulscode.android.mupen64plusae.retro.StudioUi.dialog(a).setTitle(active(a)?"Retro64 Studio • Premium ativo":"Retro64 Studio Premium • vitalício").setItems(options,(d,n)->{
            String opt=options[n];if(opt.contains("Mercado Pago —"))checkout(a,changed,false);
            else if(opt.startsWith("PayPal —"))checkoutPaypal(a,changed);
            else if(opt.startsWith("Pix alternativo"))checkout(a,changed,true);
            else if(opt.startsWith("Pagamentos temporariamente"))notify(a,"Nenhuma cobrança foi iniciada. Consulte novamente mais tarde.");
            else if(opt.startsWith("Compras:"))notify(a,"Menores devem solicitar orientação a um responsável. O modo gratuito continua disponível.");
            else if(opt.startsWith("Verificar")){if(code(a).isEmpty())notify(a,"Nenhuma compra iniciada. Use Restaurar compra se já pagou.");else {notify(a,"Verificando licença no servidor…");refresh(a,()->{changed.run();notify(a,active(a)?"Premium ativo — sem anúncios":"Licença ainda não confirmada.");});}}
            else if(opt.startsWith("Salvar")){
                String key=code(a);if(key.isEmpty()){notify(a,"Inicie uma compra antes de salvar o código.");return;}
                paulscode.android.mupen64plusae.retro.StudioUi.dialog(a).setTitle("Código privado de recuperação").setMessage("Guarde em local protegido. Quem tem este código pode restaurar a licença. Não compartilhe.").setNegativeButton("Fechar",null).setPositiveButton("Copiar",(x,y)->{
                    ClipboardManager cb=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(cb!=null){ClipData clip=ClipData.newPlainText("Retro64 — código privado",key);if(android.os.Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extra=new android.os.PersistableBundle();extra.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extra);}cb.setPrimaryClip(clip);notify(a,"Código copiado.");}
                }).show();
            }else restore(a,changed);
        }).setNegativeButton("Fechar",null).show();
    }
    private PremiumClient(){}
}
