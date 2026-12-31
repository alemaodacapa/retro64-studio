package paulscode.android.mupen64plusae.retro;

/** Keep outdated, unclassified and withheld age choices on the protected path. */
public final class FamilyPolicy {
    private FamilyPolicy(){}
    static final int CHILD=4, TEEN=5;
    static boolean protectedBand(int band){
        return band!=PrivacyPolicy.ADULT && band!=TEEN;
    }
    static boolean allowed(int band,boolean guardian,boolean storeRestriction){
        return band!=PrivacyPolicy.UNKNOWN && (guardian||(!protectedBand(band)&&!storeRestriction));
    }
}
