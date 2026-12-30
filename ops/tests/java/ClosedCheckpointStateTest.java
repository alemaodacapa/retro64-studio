import paulscode.android.mupen64plusae.retro.ClosedCheckpointState;
public class ClosedCheckpointStateTest {
 public static void main(String[] args) {
  ClosedCheckpointState a=new ClosedCheckpointState();
  a.quiesce(); assert a.resume(); assert !a.requestPending(); assert !a.beginFinal();
  a.request(false); assert a.beginFinal(); assert !a.beginFinal();
  assert !a.resume(); assert !a.finishFinal(); assert !a.isStopping(); assert !a.isBackground();
  a.quiesce(); a.request(false); assert a.beginFinal(); assert a.finishFinal(); assert a.isStopping(); assert !a.resume();
  ClosedCheckpointState b=new ClosedCheckpointState();
  b.request(true); assert b.beginFinal(); assert !b.resume(); assert b.finishFinal(); assert b.isStopping();
  ClosedCheckpointState c=new ClosedCheckpointState();
  c.quiesce(); c.stopWithoutFinal(); assert c.isStopping(); assert !c.resume(); assert !c.beginFinal();
  System.out.println("Closed checkpoint coordinator tests passed");
 }
}
