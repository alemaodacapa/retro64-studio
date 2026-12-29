import paulscode.android.mupen64plusae.retro.AdBreakPolicy;
public class AdBreakPolicyTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  long total=0,prev=1000;
  for(int i=0;i<360;i++){total=AdBreakPolicy.accrue(total,prev,prev+500,true,true);prev+=500;}
  ok(total==180000);ok(AdBreakPolicy.accrue(0,100,2000,true,true)==0);
  ok(AdBreakPolicy.accrue(0,100,600,false,true)==0);
  ok(!AdBreakPolicy.mayOffer(179999,true,false,false,true));
  ok(!AdBreakPolicy.mayOffer(total,false,false,false,true));
  ok(!AdBreakPolicy.mayOffer(total,true,true,false,true));
  ok(!AdBreakPolicy.mayOffer(total,true,false,true,true));
  ok(!AdBreakPolicy.mayOffer(total,true,false,false,false));
  ok(AdBreakPolicy.mayOffer(total,true,false,false,true));
  ok(!AdBreakPolicy.mayConsume(0,0,500));
  ok(!AdBreakPolicy.mayConsume(1000,0,21001));
  ok(!AdBreakPolicy.mayConsume(1000,900,1100));
  ok(AdBreakPolicy.mayConsume(180001,1,180001));
  System.out.println("Natural return and cooldown tests passed");
 }
}