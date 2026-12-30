package paulscode.android.mupen64plusae.retro;
/** Pure, one-shot matching of ephemeral return tickets. No account/game/device data. */
final class AdBreakTicketState {
 static final int WAIT=0,DENIED=1,CONSUMED=2;
 static final int MAX_ISSUED=16;
 final java.util.ArrayList<String> issued=new java.util.ArrayList<>();
 String offered="";
 long offeredAt,lastConsumedAt;
 static boolean valid(String ticket){return ticket!=null&&ticket.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");}
 boolean offer(String ticket,long now){
    if(!valid(ticket)||now<=0||issued.contains(ticket))return false;
    // elapsedRealtime restarts on reboot. Begin a fresh cooldown instead of
    // allowing stale prior-boot timestamps to grant an immediate impression.
    if(now<lastConsumedAt||now<offeredAt){lastConsumedAt=now;offered="";offeredAt=0;}
    offered=ticket;issued.add(ticket);if(issued.size()>MAX_ISSUED)issued.remove(0);offeredAt=now;
    return true;
 }
 int consume(String expected,long now){
    if(!valid(expected)||now<=0)return DENIED;
    if(!expected.equals(offered))return issued.contains(expected)?DENIED:WAIT;
    long time=offeredAt;offered="";offeredAt=0;
    if(!AdBreakPolicy.mayConsume(time,lastConsumedAt,now))return DENIED;
    lastConsumedAt=now;return CONSUMED;
 }
}
