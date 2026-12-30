package paulscode.android.mupen64plusae.retro;

/** UI-independent close transaction; owner is CoreService's main looper. */
public final class ClosedCheckpointState {
    private boolean background, requested, explicit, finalInFlight, stopping;
    public void quiesce() { background=true; }
    public void request(boolean confirmedExit) {
        background=true; requested=true; explicit|=confirmedExit;
    }
    /** Return true when a canceled background operation can restore immediately. */
    public boolean resume() {
        if(explicit||stopping)return false;
        background=false;requested=false;
        return !finalInFlight;
    }
    public boolean requestPending(){return requested&&!stopping;}
    public boolean isBackground(){return background;}
    public boolean isStopping(){return stopping;}
    public boolean beginFinal(){
        if(!requestPending()||finalInFlight)return false;
        finalInFlight=true;return true;
    }
    /** Exactly one native completion/timeout for the operation. */
    public boolean finishFinal(){
        if(!finalInFlight)throw new IllegalStateException("No final checkpoint");
        finalInFlight=false;
        if(requested){stopping=true;return true;}
        return false;
    }
    public void stopWithoutFinal(){requested=false;stopping=true;}
}
