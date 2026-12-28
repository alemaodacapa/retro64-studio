package paulscode.android.mupen64plusae.retro;

/** First-party promotions are independent of network ad launch approval. */
public final class AdPolicy {
    private AdPolicy() {}

    public static boolean showHouse(boolean premium, boolean portrait) {
        return !premium && portrait;
    }

    public static boolean allowNetwork(boolean premium, boolean debug, boolean launchApproved, boolean testAds) {
        return !premium && (testAds || (!debug && launchApproved));
    }

    public static boolean allowNetwork(boolean premium, boolean debug, boolean launchApproved) {
        return !premium && !debug && launchApproved;
    }
}
