package paulscode.android.mupen64plusae.retro;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
/** Local, one-shot, package-private opportunity; no game names or identifier. */
public final class AdBreakLedger {
 private AdBreakLedger(){}
 private static SharedPreferences p(Context c){return c.getSharedPreferences("retro64_ad_break_v1",Context.MODE_PRIVATE|Context.MODE_MULTI_PROCESS);}
 public static void offer(Context c){p(c).edit().putLong("return_at",SystemClock.elapsedRealtime()).commit();}
 public static boolean consume(Context c){
    SharedPreferences p=p(c);long now=SystemClock.elapsedRealtime(), offered=p.getLong("return_at",0),last=p.getLong("last_at",0);
    boolean allowed=AdBreakPolicy.mayConsume(offered,last,now);
    SharedPreferences.Editor e=p.edit().remove("return_at");if(allowed)e.putLong("last_at",now);
    return e.commit()&&allowed;
 }
}