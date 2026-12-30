package paulscode.android.mupen64plusae.retro;
public final class AdBreakTicketStateTest {
 private static final String A="00000000-0000-0000-0000-000000000001",B="00000000-0000-0000-0000-000000000002",C="00000000-0000-0000-0000-000000000003",D="00000000-0000-0000-0000-000000000004",E="00000000-0000-0000-0000-000000000005",F="00000000-0000-0000-0000-000000000006";
 private static void ok(boolean b,String name){if(!b)throw new AssertionError(name);}
 public static void main(String[] args){
  AdBreakTicketState s=new AdBreakTicketState();
  ok(!s.offer("fake",1000),"invalid token");
  ok(s.consume(A,1000)==AdBreakTicketState.WAIT,"no close ticket yet");
  ok(s.offer(A,1000),"offer explicit");
  ok(!s.offer(A,1500),"duplicate cannot extend window");
  ok(s.consume(B,1700)==AdBreakTicketState.WAIT,"mismatch never drains other session");
  ok(s.consume(A,2000)==AdBreakTicketState.CONSUMED,"matched once");
  ok(s.consume(A,2100)==AdBreakTicketState.DENIED,"activity retry/recreation cannot repeat");
  ok(!s.offer(A,3000),"same session cannot reissue");
  ok(s.offer(B,4000),"next close");
  ok(s.consume(B,5000)==AdBreakTicketState.DENIED,"cooldown");
  ok(!s.offer(A,200000),"older recent ticket replay denied");
  ok(s.offer(C,202000),"after cooldown");
  ok(s.consume(C,223001)==AdBreakTicketState.DENIED,"expired return");
  ok(s.offer(D,224000),"new ticket");
  ok(s.consume(D,225000)==AdBreakTicketState.CONSUMED,"valid after cooldown");
  ok(s.offer(E,1000),"clock reset/reboot begins new cooldown");
  ok(s.consume(E,1100)==AdBreakTicketState.DENIED,"no instant ad after clock reset");
  ok(s.offer(F,181001),"post-reset cooldown elapsed");
  ok(s.consume(F,181002)==AdBreakTicketState.CONSUMED,"later matching return");
  System.out.println("One-shot return tickets, mismatch/replay/expiry/cooldown/reboot tests passed.");
 }
}
