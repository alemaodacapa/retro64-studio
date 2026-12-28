package paulscode.android.mupen64plusae.retro;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.bluetooth.BluetoothDevice;
import android.os.SystemClock;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** User-selected, already bonded peer; secure RFCOMM, one controller, no network service. */
public final class BluetoothPad {
    public static final UUID UUID_PAD=UUID.fromString("2a8d4fef-52ec-47b4-9e85-89b89f40a746");
    public interface Listener {void connected();void state(PadFrame frame);void closed(String status);}
    public static final class Host implements Closeable {
        private final AtomicBoolean stopped=new AtomicBoolean();
        private final BluetoothAdapter adapter;
        private final BluetoothDevice selected;
        private final Listener listener;
        private volatile BluetoothSocket socket;
        private volatile BluetoothServerSocket server;
        private volatile long lastPacket;
        private volatile boolean handshakeComplete;
        public Host(BluetoothAdapter adapter,BluetoothDevice selected,Listener listener){
            this.adapter=adapter;this.selected=selected;this.listener=listener;
        }
        public void start(){
            new Thread(()->{
                String message="Controle Bluetooth desconectado";
                try{
                    server=adapter.listenUsingRfcommWithServiceRecord("Retro64 Studio",UUID_PAD);
                    if(stopped.get())return;
                    while(!stopped.get()){
                        BluetoothSocket candidate=server.accept();
                        if(stopped.get()){candidate.close();return;}
                        if(!selected.equals(candidate.getRemoteDevice())||candidate.getRemoteDevice().getBondState()!=BluetoothDevice.BOND_BONDED){candidate.close();continue;}
                        socket=candidate;break;
                    }
                    if(stopped.get()||socket==null)return;
                    server.close();server=null;
                    lastPacket=SystemClock.elapsedRealtime();
                    DataInputStream in=new DataInputStream(socket.getInputStream());
                    DataOutputStream out=new DataOutputStream(socket.getOutputStream());
                    if(in.readInt()!=PadFrame.MAGIC)throw new IOException("Protocolo incompatível");
                    out.writeInt(PadFrame.MAGIC);out.flush();
                    handshakeComplete=true;listener.connected();
                    long lastDelivery=0;
                    while(!stopped.get()){
                        PadFrame frame=PadFrame.read(in);lastPacket=SystemClock.elapsedRealtime();
                        if(lastPacket-lastDelivery>=16){lastDelivery=lastPacket;listener.state(frame);}
                    }
                }catch(Exception e){if(!stopped.get())message="Conexão Bluetooth encerrada ou indisponível";}
                finally{close();listener.closed(message);}
            },"Retro64-pad-host").start();
        }
        public boolean disconnectedOrStale(long now){return socket!=null&&(handshakeComplete?PadFrame.stale(now,lastPacket):now-lastPacket>5000);}
        @Override public void close(){
            stopped.set(true);
            BluetoothSocket s=socket;socket=null;BluetoothServerSocket ss=server;server=null;
            try{if(s!=null)s.close();}catch(IOException ignored){}
            try{if(ss!=null)ss.close();}catch(IOException ignored){}
        }
    }
}
