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
    private static boolean adult(Context c){return !restricted(c)&&PrivacyPolicy.adultAccess(prefs(c).getInt(AGE,UNKNOWN),PlayAgeSignals.required(),prefs(c).getBoolean(PLAY_ADULT,false));}
    public static boolean canMeasure(Context c){return !BuildConfig.RETRO64_CLOSED_OFFLINE&&BuildConfig.RETRO64_ANALYTICS_ENABLED&&adult(c)&&PrivacyPolicy.allowOptional(prefs(c).getInt(AGE,UNKNOWN),prefs(c).getBoolean(ANALYTICS,false));}
    public static boolean canRequestGoogleAds(Context c){return !BuildConfig.RETRO64_CLOSED_OFFLINE&&adult(c)&&PrivacyPolicy.allowOptional(prefs(c).getInt(AGE,UNKNOWN),prefs(c).getBoolean(ADS,false));}
    public static boolean canAccessPurchases(Context c){return !BuildConfig.RETRO64_CLOSED_OFFLINE&&!SampleAdsPreview.enabled()&&adult(c);}
    // First-party promotion links do not track in-app. Do not show to minors or where age is undisclosed.
    public static boolean showHouse(Context c){return !BuildConfig.RETRO64_CLOSED_OFFLINE&&adult(c);}
    private static boolean alive(Activity a){return !a.isFinishing()&&!a.isDestroyed();}
    private static void notifyChanged(Runnable changed){if(changed!=null)changed.run();}
    private static final String APPROVED="guardian_local", RESTRICTED="store_protected";
    private static boolean restricted(Context c){return prefs(c).getBoolean(RESTRICTED,false);}
    private static volatile boolean storePending;
    public static boolean canPlay(Context c){return !storePending&&familyAllows(c);}
    private static boolean familyAllows(Context c){
        SharedPreferences p=prefs(c);
        return FamilyPolicy.allowed(p.getInt(AGE,UNKNOWN),p.getBoolean(APPROVED,false),restricted(c));
    }
    public static boolean protectedMode(Context c){
        return restricted(c)||FamilyPolicy.protectedBand(prefs(c).getInt(AGE,UNKNOWN));
    }
    public static void revoke(Activity a,Runnable changed){
        prefs(a).edit().putBoolean(APPROVED,false).commit();
        notifyChanged(changed);
        guardian(a,changed);
    }
    private static void guardian(Activity a,Runnable changed){
        if(!alive(a)||familyAllows(a))return;
        StudioUi.dialog(a).setTitle("Jogos bloqueados")
            .setMessage("Entregue o aparelho ao responsável adulto. Confira a classificação dos jogos. A permissão vale neste aparelho até ser revogada no menu. A confirmação usa o bloqueio de tela do Android e não comprova idade ou parentesco. Anúncios, medição e compras ficam desligados.")
            .setPositiveButton("Sou responsável e autorizo",(d,w)->{
                if(a instanceof Host)((Host)a).confirmGuardian(false);
            }).setNegativeButton("Manter bloqueado",(d,w)->a.finish()).setCancelable(false).show();
    }
    public interface Host { void confirmGuardian(boolean editAge); }
    public static void guardianResult(Activity a,boolean editAge,boolean ok,Runnable changed){
        if(!ok){if(!canPlay(a))guardian(a,changed);return;}
        if(editAge){askAge(a,changed);return;}
        if(!protectedMode(a)||prefs(a).getInt(AGE,UNKNOWN)==UNKNOWN)return;
        if(!prefs(a).edit().putBoolean(APPROVED,true).commit()){a.finish();return;}
        save(a,false,false,changed);
        askConsent(a,changed);
    }
    public static void clearStoreSignalAtAppStart(Context c){
        storePending=PlayAgeSignals.required()&&!protectedMode(c);
        if(PlayAgeSignals.required())prefs(c).edit().putBoolean(PLAY_ADULT,false).commit();
    }
    public static void ensure(Activity a,Runnable changed){
        int band=prefs(a).getInt(AGE,UNKNOWN);
        if(band==UNKNOWN||band==MINOR){askAge(a,changed);return;}
        if(!familyAllows(a)){storePending=false;guardian(a,changed);return;}
        if(protectedMode(a)||(!storePending&&band!=ADULT)){reconcileMeasurement(a);return;}
        if(PlayAgeSignals.required()&&prefs(a).getInt(AGE,UNKNOWN)!=NOT_DISCLOSED){
            consultStore(a,changed,()->{
                if(!canPlay(a))guardian(a,changed);else if(!prefs(a).getBoolean(DECIDED,false)&&adult(a))askConsent(a,changed);
            });
        }else{
            reconcileMeasurement(a);
            if(!canPlay(a))guardian(a,changed);else if(!prefs(a).getBoolean(DECIDED,false)&&adult(a))askConsent(a,changed);
        }
    }
    private static void consultStore(Activity a,Runnable changed,Runnable completed){
        storePending=true;
        prefs(a).edit().putBoolean(PLAY_ADULT,false).commit();
        reconcileMeasurement(a);notifyChanged(changed);
        java.util.concurrent.atomic.AtomicBoolean settled=new java.util.concurrent.atomic.AtomicBoolean();
        final int generation=STORE_REQUEST.incrementAndGet();
        java.util.function.Consumer<Integer> receive=lower->{
            if(!settled.compareAndSet(false,true)||generation!=STORE_REQUEST.get()||!alive(a))return;
            // Only this coarse safety gate is stored locally. Never use Play's age signal for ad targeting.
            SharedPreferences.Editor update=prefs(a).edit().putBoolean(PLAY_ADULT,lower!=null&&lower>=18);
            if(lower!=null&&lower<=10)update.putBoolean(RESTRICTED,true).putBoolean(ADS,false).putBoolean(ANALYTICS,false);
            if(!update.commit()){a.finish();return;}
            storePending=false;
            reconcileMeasurement(a);notifyChanged(changed);completed.run();
        };
        // Do not discard a late child restriction or grant optional services on timeout.
        a.getWindow().getDecorView().postDelayed(()->{
            if(storePending&&generation==STORE_REQUEST.get()&&alive(a)&&!settled.get()){
                StudioUi.dialog(a).setTitle("Aguardando o Google Play")
                    .setMessage("A consulta de faixa etária ainda não terminou. Verifique sua conexão antes de tentar novamente.")
                    .setPositiveButton("Tentar novamente",(d,w)->{if(storePending&&generation==STORE_REQUEST.get())consultStore(a,changed,completed);})
                    .setNegativeButton("Fechar o app",(d,w)->a.finish()).show();
            }
        },20000);
        PlayAgeSignals.request(a,receive);
    }
    public static void reconcileMeasurement(Context c){
        AnalyticsConsent.applyPreference(c,canMeasure(c));
    }
    public static void review(Activity a,Runnable changed){
        if(!alive(a))return;
        StudioUi.dialog(a).setTitle("Privacidade e faixa etária")
            .setItems(PlayAgeSignals.required()?new String[]{"Alterar faixa etária","Rever consentimento opcional","Sobre os jogos e a classificação indicativa","Consultar faixa etária no Google Play","Política de privacidade"}:new String[]{"Alterar faixa etária","Rever consentimento opcional","Sobre os jogos e a classificação indicativa","Política de privacidade"},(d,n)->{
                if(n==(PlayAgeSignals.required()?4:3)){
                    try{a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://hubplayer.com.br/?p=retro64-privacy")));}catch(Exception unavailable){Toast.makeText(a,"Navegador indisponível.",Toast.LENGTH_SHORT).show();}
                }else if(n==0){
                    if(protectedMode(a)&&a instanceof Host)((Host)a).confirmGuardian(true);
                    else askAge(a,changed);
                }
                else if(n==1)askConsent(a,changed);
                else if(n==3){if(protectedMode(a))askConsent(a,changed);else consultStore(a,changed,()->askConsent(a,changed));}
                else StudioUi.dialog(a).setTitle("Classificação dos jogos")
                    .setMessage("O Retro64 Studio é um emulador. A classificação de cada jogo importado é independente e deve ser conferida antes de jogar. O app não fornece ROMs. Use somente arquivos que você tem direito de utilizar. Menores de idade devem pedir orientação de um responsável.")
                    .setPositiveButton("Entendi",null).show();
            }).setNegativeButton("Fechar",null).show();
    }
    private static void askAge(Activity a,Runnable changed){
        if(!alive(a))return;
        StudioUi.dialog(a).setTitle("Antes de jogar")
            .setMessage("A faixa etária e as preferências ficam no aparelho. Não pedimos data de nascimento. A edição Play pode consultar a faixa compartilhada pela loja. Arquivos selecionados são usados localmente. A captura depende da sua autorização. Confira a classificação de cada jogo.")
            .setPositiveButton("Escolher faixa",(dialog,which)->StudioUi.dialog(a)
                .setTitle("Qual é sua faixa etária?")
                .setItems(new String[]{"Até 10 anos","11 a 17 anos","18 anos ou mais","Prefiro não informar"},
                    (sheet,i)->chooseAge(a,new int[]{FamilyPolicy.CHILD,FamilyPolicy.TEEN,ADULT,NOT_DISCLOSED}[i],changed))
                .setCancelable(false).show())
            .setNegativeButton("Sair",(d,w)->a.finish()).setCancelable(false).show();
    }
    private static void chooseAge(Activity a,int age,Runnable changed){
        // A changed age always revokes prior optional consent before showing choices.
        STORE_REQUEST.incrementAndGet();
        storePending=false;
        if(!prefs(a).edit().putInt(AGE,age).putBoolean(APPROVED,false).putBoolean(ANALYTICS,false).putBoolean(ADS,false).putBoolean(DECIDED,false).putBoolean(PLAY_ADULT,false).commit()){a.finish();return;}
        reconcileMeasurement(a);notifyChanged(changed);
        if(!canPlay(a)){guardian(a,changed);return;}
        if(PlayAgeSignals.required()&&!protectedMode(a))consultStore(a,changed,()->askConsent(a,changed));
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
        if(!canPlay(a)){guardian(a,changed);return;}
        if(BuildConfig.RETRO64_CLOSED_OFFLINE){reconcileMeasurement(a);notifyChanged(changed);StudioUi.dialog(a).setTitle("Privacidade").setMessage("Esta edição de teste não contém SDKs de anúncios ou medição. Não há publicidade nem pagamento. Sua faixa etária e preferências ficam neste aparelho. Você pode jogar normalmente.").setPositiveButton("Continuar",null).show();return;}
        if(!adult(a)){
            save(a,false,false,changed);
            StudioUi.dialog(a).setTitle("Privacidade")
                .setMessage("Medição de uso, anúncios do Google e promoções externas permanecem desativados. Você pode jogar normalmente. Se a faixa de idade não estiver disponível, consulte novamente nas configurações. Menores devem pedir orientação ao responsável.")
                .setPositiveButton("Continuar",null).show();
            return;
        }
        if(!BuildConfig.RETRO64_ANALYTICS_ENABLED){
            StudioUi.dialog(a).setTitle("Publicidade opcional")
                .setMessage((SampleAdsPreview.enabled()?"Nesta prévia privada, a faixa etária é declarada localmente; anúncios são demonstrativos, sem receita e sem compras. ":BuildConfig.RETRO64_MONETIZATION_QA?"Nesta versão QA, são usados somente anúncios demonstrativos do Google, sem publicidade real. ":"")
                    +"A medição pelo Analytics está desativada. Se aceitar, o AdMob pode processar IP, identificadores do dispositivo, interações e diagnósticos para publicidade, medição e prevenção de fraude; promoções próprias aparecem somente ao voltar à biblioteca após jogar. Pode recusar e continuar jogando, e rever sua escolha nas configurações. O Premium verificado remove todos os anúncios.")
                .setPositiveButton("Aceitar anúncios",(d,w)->save(a,false,true,changed))
                .setNegativeButton("Recusar anúncios",(d,w)->save(a,false,false,changed))
                .setOnCancelListener(d->save(a,false,false,changed)).show();return;
        }
        StudioUi.dialog(a).setTitle("Sua escolha de privacidade")
            .setMessage("Medição opcional: permite estatísticas de uso e informações técnicas ao Google Analytics. Anúncios do Google: permite solicitar anúncios ao AdMob; o Google pode exibir uma etapa adicional de consentimento e opções de privacidade. Não enviamos nomes de ROMs, gravações ou dados de compra ao Analytics. Promoções dos nossos sites também dependem da sua opção de anúncios e aparecem somente ao voltar à biblioteca após jogar. Você pode recusar e continuar jogando. Altere ou revogue sua escolha nas configurações.")
            .setPositiveButton("Aceitar opcionais",(d,w)->save(a,true,true,changed))
            .setNegativeButton("Recusar opcionais",(d,w)->save(a,false,false,changed))
            .setNeutralButton("Personalizar",(d,w)->customize(a,changed))
            .setOnCancelListener(d->save(a,false,false,changed)).show();
    }
    private static void customize(Activity a,Runnable changed){
        boolean[] values={canMeasure(a),canRequestGoogleAds(a)};
        StudioUi.dialog(a).setTitle("Escolher opções")
            .setMultiChoiceItems(new String[]{"Medição de uso (Google Analytics)","Anúncios do Google (AdMob)"},values,(d,n,checked)->values[n]=checked)
            .setPositiveButton("Salvar",(d,w)->save(a,values[0],values[1],changed))
            .setNegativeButton("Recusar tudo",(d,w)->save(a,false,false,changed))
            .setOnCancelListener(d->save(a,false,false,changed)).show();
    }
}
