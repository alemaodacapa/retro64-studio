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
