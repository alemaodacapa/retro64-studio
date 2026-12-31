package paulscode.android.mupen64plusae.retro;
public final class FullscreenAdPolicyTest {
 public static void main(String[] args){
  for(boolean configured:new boolean[]{false,true})
   for(boolean foreground:new boolean[]{false,true})
    for(boolean manual:new boolean[]{false,true})
     for(boolean qa:new boolean[]{false,true})
      for(boolean natural:new boolean[]{false,true})
       for(boolean free:new boolean[]{false,true})
        for(boolean ump:new boolean[]{false,true})
         for(boolean expired:new boolean[]{false,true}){
          boolean actual=FullscreenAdPolicy.eligible(configured,foreground,manual,qa,natural,free,ump,100,expired?99:101);
          boolean expected=configured&&foreground&&(manual?qa:natural)&&free&&ump&&!expired;
          if(actual!=expected)throw new AssertionError("Invalid interstitial eligibility");
          if(FullscreenAdPolicy.mayShow(actual,false))throw new AssertionError("Ad without window focus");
          if(FullscreenAdPolicy.mayShow(actual,true)!=actual)throw new AssertionError("Focus gate");
         }
  System.out.println("PASS full-screen ad policy: optional QA, natural break only, no Premium/consent unknown, foreground, expiry and focus");
 }
}
