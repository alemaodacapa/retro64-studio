package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;
import paulscode.android.mupen64plusae.BuildConfig;

/** Local, neutral age selection. No birthday, documents or age data sent to a server. */
public final class PrivacyGate {
    private static final String PREFS="retro64_privacy_v1";
    private static final String AGE="age_band", ANALYTICS="optional_measurement", ADS="optional_google_ads", PLAY_ADULT="play_reported_adult", DECIDED="consent_decided";
    private static final int UNKNOWN=PrivacyPolicy.UNKNOWN, ADULT=PrivacyPolicy.ADULT, MINOR=PrivacyPolicy.MINOR, NOT_DISCLOSED=PrivacyPolicy.NOT_DISCLOSED;
    private static final java.util.concurrent.atomic.AtomicInteger STORE_REQUEST=new java.util.concurrent.atomic.AtomicInteger();
    private PrivacyGate(){}
    private static SharedPreferences prefs(Context context){
        return context.getSharedPreferences(PREFS,Context.MODE_PRIVATE|Context.MODE_MULTI_PROCESS);
    }
    private static boolean adult(Context c){return PrivacyPolicy.adultAccess(prefs(c).getInt(AGE,UNKNOWN),PlayAgeSignals.required(),prefs(c).getBoolean(PLAY_ADULT,false));}
    public static boolean canMeasure(Context c){return !BuildConfig.RETRO64_CLOSED_OFFLINE&&BuildConfig.RETRO64_ANALYTICS_ENABLED&&adult(c)&&PrivacyPolicy.allowOptional(prefs(c).getInt(AGE,UNKNOWN),prefs(c).getBoolean(ANALYTICS,false));}
    public static boolean canRequestGoogleAds(Context c){return !BuildConfig.RETRO64_CLOSED_OFFLINE&&adult(c)&&PrivacyPolicy.allowOptional(prefs(c).getInt(AGE,UNKNOWN),prefs(c).getBoolean(ADS,false));}
    public static boolean canAccessPurchases(Context c){return !BuildConfig.RETRO64_CLOSED_OFFLINE&&adult(c);}
    // First-party promotion links do not track in-app. Do not show to minors or where age is undisclosed.
    public static boolean showHouse(Context c){return !BuildConfig.RETRO64_CLOSED_OFFLINE&&adult(c);}
    private static boolean alive(Activity a){return !a.isFinishing()&&!a.isDestroyed();}
    private static void notifyChanged(Runnable changed){if(changed!=null)changed.run();}
    /** Called after the library UI is ready. The neutral third answer never blocks access. */
    public static void clearStoreSignalAtAppStart(Context c){
        if(PlayAgeSignals.required())prefs(c).edit().putBoolean(PLAY_ADULT,false).commit();
    }
    public static void ensure(Activity a,Runnable changed){
        if(prefs(a).getInt(AGE,UNKNOWN)==UNKNOWN){askAge(a,changed);return;}
        if(PlayAgeSignals.required()&&prefs(a).getInt(AGE,UNKNOWN)!=NOT_DISCLOSED){
            consultStore(a,changed,()->{
                if(!prefs(a).getBoolean(DECIDED,false)&&adult(a))askConsent(a,changed);
            });
        }else{
            reconcileMeasurement(a);
            if(!prefs(a).getBoolean(DECIDED,false)&&adult(a))askConsent(a,changed);
        }
    }
    private static void consultStore(Activity a,Runnable changed,Runnable completed){
        prefs(a).edit().putBoolean(PLAY_ADULT,false).commit();
        reconcileMeasurement(a);notifyChanged(changed);
        java.util.concurrent.atomic.AtomicBoolean settled=new java.util.concurrent.atomic.AtomicBoolean();
        final int generation=STORE_REQUEST.incrementAndGet();
        java.util.function.Consumer<Boolean> receive=reportedAdult->{
            if(!settled.compareAndSet(false,true)||generation!=STORE_REQUEST.get()||!alive(a))return;
            // Only this coarse safety gate is stored locally. Never use Play's age signal for ad targeting.
            prefs(a).edit().putBoolean(PLAY_ADULT,Boolean.TRUE.equals(reportedAdult)).commit();
            reconcileMeasurement(a);notifyChanged(changed);completed.run();
        };
        PlayAgeSignals.request(a,receive);
    }
    public static void reconcileMeasurement(Context c){
        AnalyticsConsent.applyPreference(c,canMeasure(c));
    }
    public static void review(Activity a,Runnable changed){
        if(!alive(a))return;
        new AlertDialog.Builder(a).setTitle("Privacidade e faixa etária")
            .setItems(PlayAgeSignals.required()?new String[]{"Alterar faixa etária","Rever consentimento opcional","Sobre os jogos e a classificação indicativa","Consultar faixa etária no Google Play","Política de privacidade"}:new String[]{"Alterar faixa etária","Rever consentimento opcional","Sobre os jogos e a classificação indicativa","Política de privacidade"},(d,n)->{
                if(n==(PlayAgeSignals.required()?4:3)){
                    try{a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://hubplayer.com.br/?p=retro64-privacy")));}catch(Exception unavailable){Toast.makeText(a,"Navegador indisponível.",Toast.LENGTH_SHORT).show();}
                }else if(n==0)askAge(a,changed);
                else if(n==1)askConsent(a,changed);
                else if(n==3){if(prefs(a).getInt(AGE,UNKNOWN)==NOT_DISCLOSED)askAge(a,changed);else consultStore(a,changed,()->askConsent(a,changed));}
                else new AlertDialog.Builder(a).setTitle("Classificação dos jogos")
                    .setMessage("O Retro64 Studio é um emulador. A classificação de cada jogo importado é independente e deve ser conferida antes de jogar. O app não fornece ROMs. Use somente arquivos que você tem direito de utilizar. Menores de idade devem pedir orientação de um responsável.")
                    .setPositiveButton("Entendi",null).show();
            }).setNegativeButton("Fechar",null).show();
    }
    private static void askAge(Activity a,Runnable changed){
        if(!alive(a))return;
        new AlertDialog.Builder(a).setTitle("Antes de jogar")
            .setMessage("Informe apenas sua faixa etária. A escolha fica neste aparelho; não pedimos data de nascimento, documentos ou cadastro. A classificação indicativa varia de acordo com o jogo importado. O Retro64 Studio não fornece ROMs. Menores devem pedir orientação a um responsável."+(PlayAgeSignals.required()?" Na edição Play, consultamos também a faixa de idade compartilhada pela loja para proteger serviços opcionais.":""))
            .setNeutralButton("Prefiro não informar",(d,w)->chooseAge(a,NOT_DISCLOSED,changed))
            .setNegativeButton("Menor de 18",(d,w)->chooseAge(a,MINOR,changed))
            .setPositiveButton("18 anos ou mais",(d,w)->chooseAge(a,ADULT,changed))
            .setCancelable(false).show();
    }
    private static void chooseAge(Activity a,int age,Runnable changed){
        // A changed age always revokes prior optional consent before showing choices.
        STORE_REQUEST.incrementAndGet();
        prefs(a).edit().putInt(AGE,age).putBoolean(ANALYTICS,false).putBoolean(ADS,false).putBoolean(DECIDED,false).putBoolean(PLAY_ADULT,false).commit();
        reconcileMeasurement(a);notifyChanged(changed);
        if(PlayAgeSignals.required()&&age!=NOT_DISCLOSED)consultStore(a,changed,()->askConsent(a,changed));
        else askConsent(a,changed);
    }
    private static void save(Activity a,boolean analytics,boolean googleAds,Runnable changed){
        boolean enabled=adult(a);
        boolean success=prefs(a).edit().putBoolean(ANALYTICS,enabled&&analytics&&BuildConfig.RETRO64_ANALYTICS_ENABLED)
            .putBoolean(ADS,enabled&&googleAds).putBoolean(DECIDED,enabled).commit();
        if(!success)Toast.makeText(a,"Não foi possível salvar a preferência.",Toast.LENGTH_LONG).show();
        reconcileMeasurement(a);notifyChanged(changed);
    }
    private static void askConsent(Activity a,Runnable changed){
        if(!alive(a))return;
        if(BuildConfig.RETRO64_CLOSED_OFFLINE){reconcileMeasurement(a);notifyChanged(changed);new AlertDialog.Builder(a).setTitle("Privacidade").setMessage("Esta edição de teste não contém SDKs de anúncios ou medição. Não há publicidade nem pagamento. Sua faixa etária e preferências ficam neste aparelho. Você pode jogar normalmente.").setPositiveButton("Continuar",null).show();return;}
        if(!adult(a)){
            save(a,false,false,changed);
            new AlertDialog.Builder(a).setTitle("Privacidade")
                .setMessage("Medição de uso, anúncios do Google e promoções de sites permanecem desativados. Você pode jogar normalmente. Se a faixa de idade não estiver disponível, consulte novamente nas configurações. Menores devem pedir orientação ao responsável.")
                .setPositiveButton("Continuar",null).show();
            return;
        }
        if(!BuildConfig.RETRO64_ANALYTICS_ENABLED){
            new AlertDialog.Builder(a).setTitle("Publicidade opcional")
                .setMessage((BuildConfig.RETRO64_MONETIZATION_QA?"Nesta versão QA, são usados somente anúncios demonstrativos do Google, sem publicidade real. ":"")
                    +"A medição pelo Analytics está desativada. Se aceitar, o AdMob pode consultar opções de privacidade e solicitar anúncios; promoções próprias aparecem somente ao voltar à biblioteca após jogar. Pode recusar e continuar jogando, e rever sua escolha nas configurações. O Premium verificado remove todos os anúncios.")
                .setPositiveButton("Aceitar anúncios",(d,w)->save(a,false,true,changed))
                .setNegativeButton("Recusar anúncios",(d,w)->save(a,false,false,changed))
                .setOnCancelListener(d->save(a,false,false,changed)).show();return;
        }
        new AlertDialog.Builder(a).setTitle("Sua escolha de privacidade")
            .setMessage("Medição opcional: permite estatísticas de uso e informações técnicas ao Google Analytics. Anúncios do Google: permite solicitar anúncios ao AdMob; o Google pode exibir uma etapa adicional de consentimento e opções de privacidade. Não enviamos nomes de ROMs, gravações ou dados de compra ao Analytics. Promoções dos nossos sites também dependem da sua opção de anúncios e aparecem somente ao voltar à biblioteca após jogar. Você pode recusar e continuar jogando. Altere ou revogue sua escolha nas configurações.")
            .setPositiveButton("Aceitar opcionais",(d,w)->save(a,true,true,changed))
            .setNegativeButton("Recusar opcionais",(d,w)->save(a,false,false,changed))
            .setNeutralButton("Personalizar",(d,w)->customize(a,changed))
            .setOnCancelListener(d->save(a,false,false,changed)).show();
    }
    private static void customize(Activity a,Runnable changed){
        boolean[] values={canMeasure(a),canRequestGoogleAds(a)};
        new AlertDialog.Builder(a).setTitle("Escolher opções")
            .setMultiChoiceItems(new String[]{"Medição de uso (Google Analytics)","Anúncios do Google (AdMob)"},values,(d,n,checked)->values[n]=checked)
            .setPositiveButton("Salvar",(d,w)->save(a,values[0],values[1],changed))
            .setNegativeButton("Recusar tudo",(d,w)->save(a,false,false,changed))
            .setOnCancelListener(d->save(a,false,false,changed)).show();
    }
}
