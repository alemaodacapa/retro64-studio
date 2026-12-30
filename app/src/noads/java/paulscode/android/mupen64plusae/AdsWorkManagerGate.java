package paulscode.android.mupen64plusae;
import android.content.Context;
/** No WorkManager SDK in offline variants. */
final class AdsWorkManagerGate {
    private AdsWorkManagerGate(){}
    static void resetOnStart(Context c){}
}
