package paulscode.android.mupen64plusae.retro;

import android.app.Activity;
import com.google.android.play.agesignals.AgeSignalsAccessRequest;
import com.google.android.play.agesignals.AgeSignalsManager;
import com.google.android.play.agesignals.AgeSignalsManagerFactory;
import com.google.android.play.agesignals.AgeSignalsRequest;
import com.google.android.play.agesignals.model.AgeSignalsStatus;

/** Play age sharing is used to restrict optional services locally, never for targeting.
 * Do not read/store install ID, dates, credentials, or detailed age ranges. */
final class PlayAgeSignals {
    private PlayAgeSignals(){}
    static boolean required(){return true;}
    static void request(Activity a,java.util.function.Consumer<Boolean> result){
        // Disposable QA fixture only: synthetic adult signal, never a Play age verification.
        // The branch Gradle guard forbids releases and real receipt keys.
        if(paulscode.android.mupen64plusae.BuildConfig.DEBUG
                &&paulscode.android.mupen64plusae.BuildConfig.RETRO64_MONETIZATION_QA
                &&a.getPackageName().endsWith(".consent408demoqa")){
            new Thread(()->{
                boolean reachable=false;
                javax.net.ssl.HttpsURLConnection connection=null;
                try{
                    connection=(javax.net.ssl.HttpsURLConnection)new java.net.URL("https://developers.google.com/admob/android/test-ads").openConnection();
                    connection.setRequestMethod("HEAD");connection.setConnectTimeout(15000);connection.setReadTimeout(15000);connection.setInstanceFollowRedirects(false);
                    int code=connection.getResponseCode();
                    reachable=code>=200&&code<400;
                    android.util.Log.i("Retro64DemoQA","google_https_reachable="+reachable+" status="+code);
                }catch(Exception unavailable){android.util.Log.i("Retro64DemoQA","google_https_reachable=false "+unavailable.getClass().getSimpleName());}
                finally{if(connection!=null)connection.disconnect();}
                boolean verifiedFixture=reachable;
                a.runOnUiThread(()->{
                    android.util.Log.i("Retro64DemoQA","synthetic_adult_fixture="+verifiedFixture+" NOT_PLAY_AGE_VERIFICATION");
                    result.accept(verifiedFixture);
                });
            },"Retro64SyntheticDemoAge").start();
            return;
        }
        try{
            AgeSignalsManager manager=AgeSignalsManagerFactory.create(a.getApplicationContext());
            manager.requestAgeSignalsAccess(AgeSignalsAccessRequest.builder().setActivity(a).build())
                .addOnSuccessListener(access->{
                    if(!Integer.valueOf(AgeSignalsStatus.SHARED).equals(access.ageSignalsStatus())){result.accept(false);return;}
                    manager.checkAgeSignals(AgeSignalsRequest.builder().build())
                        .addOnSuccessListener(signal->{
                            Integer lower=signal.ageLower();
                            // Only an affirmative 18+ signal permits optional services. Unknown/declined stays safe.
                            result.accept(lower!=null&&lower>=18);
                        }).addOnFailureListener(error->result.accept(false));
                }).addOnFailureListener(error->result.accept(false));
        }catch(RuntimeException unavailable){result.accept(false);}
    }
}
