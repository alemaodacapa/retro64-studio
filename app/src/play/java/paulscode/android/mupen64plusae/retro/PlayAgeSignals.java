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
    // Only the isolated, no-payment sideload demo uses local adult self-declaration. Production requires the Play signal.
    static boolean required(){return !SampleAdsPreview.enabled();}
    static void request(Activity a,java.util.function.Consumer<Integer> result){
        try{
            AgeSignalsManager manager=AgeSignalsManagerFactory.create(a.getApplicationContext());
            manager.requestAgeSignalsAccess(AgeSignalsAccessRequest.builder().setActivity(a).build())
                .addOnSuccessListener(access->{
                    if(!Integer.valueOf(AgeSignalsStatus.SHARED).equals(access.ageSignalsStatus())){result.accept(null);return;}
                    manager.checkAgeSignals(AgeSignalsRequest.builder().build())
                        .addOnSuccessListener(signal->{
                            Integer lower=signal.ageLower();
                            // Only an affirmative 18+ signal permits optional services. Unknown/declined stays safe.
                            result.accept(lower);
                        }).addOnFailureListener(error->result.accept(null));
                }).addOnFailureListener(error->result.accept(null));
        }catch(RuntimeException unavailable){result.accept(null);}
    }
}
