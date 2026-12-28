package paulscode.android.mupen64plusae.retro;
public class AdaptiveTest {
    public static void main(String[] args){
        long gb=1024L*1024*1024;
        if(AdaptiveTuner.policy(8*gb,8,1080,false,0,false)!=720)throw new AssertionError("high tier");
        if(AdaptiveTuner.policy(2*gb,4,720,false,0,false)!=360)throw new AssertionError("low tier");
        if(AdaptiveTuner.policy(8*gb,8,1080,true,0,false)!=240)throw new AssertionError("memory");
        if(AdaptiveTuner.policy(8*gb,8,1080,false,4,false)!=240)throw new AssertionError("thermal");
        if(AdaptiveTuner.policy(8*gb,8,1080,false,0,true)!=240)throw new AssertionError("recovery");
        if(AdaptiveTuner.nextHigher(240,720)!=360)throw new AssertionError("one-step recovery");
        if(AdaptiveTuner.nextHigher(480,480)!=480)throw new AssertionError("hardware ceiling");
        if(AdaptiveTuner.nextHigher(360,720)!=480)throw new AssertionError("one-step trial");
        System.out.println("PASS: local adaptive tiers, safe recovery and bounded trial");
    }
}
