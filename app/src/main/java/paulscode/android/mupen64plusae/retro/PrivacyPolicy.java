package paulscode.android.mupen64plusae.retro;

/** Pure local opt-in policy. Unknown/declined/minor never trigger optional SDK requests. */
final class PrivacyPolicy {
    private PrivacyPolicy(){}
    static final int UNKNOWN=0, ADULT=1, MINOR=2, NOT_DISCLOSED=3;
    static boolean adult(int ageBand){return ageBand==ADULT;}
    static boolean adultAccess(int ageBand,boolean storeRequired,boolean reportedAdult){return adult(ageBand)&&(!storeRequired||reportedAdult);}
    static boolean allowOptional(int ageBand,boolean accepted){return adult(ageBand)&&accepted;}
}
