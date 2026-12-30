package paulscode.android.mupen64plusae.retro;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.AtomicFile;
import java.io.*;
import java.nio.channels.FileLock;
import java.util.UUID;
/** Local, one-shot, package-private opportunity; no game names or identifier. */
public final class AdBreakLedger {
 private AdBreakLedger(){}
 private static SharedPreferences p(Context c){return c.getSharedPreferences("retro64_ad_break_v1",Context.MODE_PRIVATE|Context.MODE_MULTI_PROCESS);}
 public static void offer(Context c){p(c).edit().putLong("return_at",SystemClock.elapsedRealtime()).commit();}
 public static boolean consume(Context c){
    SharedPreferences p=p(c);long now=SystemClock.elapsedRealtime(), offered=p.getLong("return_at",0),last=p.getLong("last_at",0);
    boolean allowed=AdBreakPolicy.mayConsume(offered,last,now);
    SharedPreferences.Editor e=p.edit().remove("return_at");if(allowed)e.putLong("last_at",now);
    return e.commit()&&allowed;
 }
 // Play-specific matching ledger. The legacy direct-APK opportunity above is unchanged.
 public static final String RETURN_EXTRA="retro64_explicit_return_ticket";
 public static final int WAIT=AdBreakTicketState.WAIT,DENIED=AdBreakTicketState.DENIED,CONSUMED=AdBreakTicketState.CONSUMED;
 public static String newTicket(){return UUID.randomUUID().toString();}
 public static boolean validTicket(String ticket){return AdBreakTicketState.valid(ticket);}
 private static AtomicFile file(Context c){return new AtomicFile(new File(c.getFilesDir(),"retro64_ad_return_v2"));}
 private static RandomAccessFile lockFile(Context c)throws IOException{return new RandomAccessFile(new File(c.getFilesDir(),"retro64_ad_return_v2.lock"),"rw");}
 private static AdBreakTicketState read(AtomicFile f)throws IOException{
    AdBreakTicketState state=new AdBreakTicketState();
    try(DataInputStream input=new DataInputStream(f.openRead())){
       if(input.readInt()!=3)throw new IOException("Unknown ticket format");
       state.offered=input.readUTF();state.offeredAt=input.readLong();state.lastConsumedAt=input.readLong();
       int count=input.readInt();if(count<0||count>AdBreakTicketState.MAX_ISSUED)throw new IOException("Invalid ticket count");
       for(int i=0;i<count;i++){String ticket=input.readUTF();if(!validTicket(ticket)||state.issued.contains(ticket))throw new IOException("Invalid issued ticket");state.issued.add(ticket);}
       if(!state.offered.isEmpty()&&(!validTicket(state.offered)||!state.issued.contains(state.offered)))throw new IOException("Invalid ticket state");
    }catch(FileNotFoundException missing){if(f.getBaseFile().exists())throw missing;}
    return state;
 }
 private static void write(AtomicFile f,AdBreakTicketState state)throws IOException{
    FileOutputStream stream=f.startWrite();
    try{
       DataOutputStream out=new DataOutputStream(stream);
       out.writeInt(3);out.writeUTF(state.offered);out.writeLong(state.offeredAt);out.writeLong(state.lastConsumedAt);out.writeInt(state.issued.size());
       for(String ticket:state.issued)out.writeUTF(ticket);out.flush();
       f.finishWrite(stream);
    }catch(IOException|RuntimeException e){f.failWrite(stream);throw e;}
 }
 /** Called only by the completed explicit close transaction. Cross-process file lock. */
 public static synchronized boolean offerMatched(Context c,String ticket){
    if(!validTicket(ticket))return false;
    try(RandomAccessFile l=lockFile(c);FileLock ignored=l.getChannel().lock()){
       AtomicFile f=file(c);AdBreakTicketState state=read(f);
       if(!state.offer(ticket,SystemClock.elapsedRealtime()))return false;
       write(f,state);return true;
    }catch(IOException|RuntimeException unavailable){return false;}
 }
 /** Gallery may wait briefly for its *exact* returned ticket, never consume another session. */
 public static synchronized int consumeMatched(Context c,String expected){
    if(!validTicket(expected))return DENIED;
    try(RandomAccessFile l=lockFile(c);FileLock ignored=l.getChannel().lock()){
       AtomicFile f=file(c);AdBreakTicketState state=read(f);
       int result=state.consume(expected,SystemClock.elapsedRealtime());
       if(result!=WAIT)write(f,state);
       return result;
    }catch(IOException|RuntimeException unavailable){return DENIED;}
 }
}
