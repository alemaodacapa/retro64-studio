package paulscode.android.mupen64plusae.retro;

/** Interstitials are authorized only at an explicit natural break or a QA-only user action. */
public final class FullscreenAdPolicy {
    public static final long NATURAL_WAIT_MS=3500L, MANUAL_WAIT_MS=30000L, DEMO_COOLDOWN_MS=30000L;
    private FullscreenAdPolicy(){}
    public static boolean eligible(boolean configured, boolean foreground, boolean manual, boolean qa,
                                   boolean naturalBreak, boolean freeAndConsented, boolean ump,
                                   long now, long deadline) {
        return configured && foreground && (manual ? qa : naturalBreak)
                && freeAndConsented && ump && deadline>0 && now<=deadline;
    }
    public static boolean mayShow(boolean eligible, boolean windowFocused) {
        return eligible && windowFocused;
    }
}
