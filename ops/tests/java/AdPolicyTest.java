package paulscode.android.mupen64plusae.retro;

public final class AdPolicyTest {
    private static void check(boolean actual, boolean expected, String message) {
        if (actual != expected) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        for (boolean premium : new boolean[]{false, true}) {
            for (boolean portrait : new boolean[]{false, true}) {
                check(AdPolicy.showHouse(premium, portrait), !premium && portrait,
                    "House: premium=" + premium + ", portrait=" + portrait);
            }
            for (boolean debug : new boolean[]{false, true}) {
                for (boolean approved : new boolean[]{false, true}) {
                    check(AdPolicy.allowNetwork(premium, debug, approved),
                        !premium && !debug && approved,
                        "Network: premium=" + premium + ", debug=" + debug + ", approved=" + approved);
                }
            }
        }
        check(AdPolicy.showHouse(false, true), true, "Free portrait remains eligible with AdMob off");
        check(AdPolicy.allowNetwork(false, false, false), false, "No network ads before launch approval");
        System.out.println("AdPolicy tests passed.");
    }
}
