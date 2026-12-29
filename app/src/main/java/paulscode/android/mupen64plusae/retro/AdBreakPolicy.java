package paulscode.android.mupen64plusae.retro;
/** Pure monotonic-clock safeguards; Ads are never a game-state transition. */
public final class AdBreakPolicy {
    public static final long MIN_ACTIVE_MS=180000L, COOLDOWN_MS=180000L, RETURN_WINDOW_MS=20000L, DISPLAY_MS=30000L;
    private AdBreakPolicy(){}
    public static long accrue(long total,long previous,long now, boolean wasActive,boolean active){
        long elapsed=now-previous;
        return wasActive&&active&&previous>0&&elapsed>0&&elapsed<=1500?Math.min(MIN_ACTIVE_MS,total+elapsed):total;
    }
    public static boolean mayOffer(long active,boolean naturalExit,boolean capture,boolean premium,boolean consent){return active>=MIN_ACTIVE_MS&&naturalExit&&!capture&&!premium&&consent;}
    public static boolean mayConsume(long offered,long last,long now){return offered>0&&now>=offered&&now-offered<=RETURN_WINDOW_MS&&(last<=0||(now>=last&&now-last>=COOLDOWN_MS));}
}