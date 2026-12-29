package paulscode.android.mupen64plusae.retro;
import android.app.Activity;
/** Direct APK does not include Play-only SDK. Local choices remain conservative. */
final class PlayAgeSignals {
    private PlayAgeSignals(){}
    static boolean required(){return false;}
    static void request(Activity a,java.util.function.Consumer<Boolean> result){result.accept(false);}
}
