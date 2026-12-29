package paulscode.android.mupen64plusae.retro;

/** Sandbox, network errors, incomplete responses and local UI choices cannot grant Premium. */
final class EntitlementPolicy {
    private EntitlementPolicy(){}
    static boolean resolve(boolean previous,boolean live,boolean hasKnown,boolean known,boolean hasPremium,boolean premium){
        if(!live||!hasKnown)return previous;
        if(!known)return false;
        if(!hasPremium)return previous;
        return premium;
    }
}
