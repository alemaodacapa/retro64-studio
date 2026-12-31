package paulscode.android.mupen64plusae.retro;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** A second phone can act as controller 2 over an already paired Bluetooth link. */
public final class RemoteControllerActivity extends Activity {
    private final AtomicInteger buttons=new AtomicInteger();
    private final AtomicInteger generation=new AtomicInteger();
    private final ArrayList<BluetoothDevice> devices=new ArrayList<>();
    private volatile float axisX,axisY;
    private volatile BluetoothSocket socket;
    private BluetoothAdapter adapter;
    private TextView status;
    private ArrayAdapter<String> deviceNames;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private Button button(String title){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(0xffeffff5);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff14553a));return b;}
    private void row(LinearLayout root,Button... bs){LinearLayout r=new LinearLayout(this);for(Button b:bs){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(3),dp(3),dp(3),dp(3));r.addView(b,p);}root.addView(r);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        BluetoothManager manager=getSystemService(BluetoothManager.class);adapter=manager==null?null:manager.getAdapter();
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(1);shell.setPadding(dp(10),dp(12),dp(10),dp(12));shell.setBackgroundColor(0xff05130e);
        status=new TextView(this);status.setText("Controle Bluetooth • jogador 2");status.setTextColor(0xffe9fff0);status.setTextSize(20);shell.addView(status);
        TextView hint=new TextView(this);hint.setText("Pareie os celulares no Android. No primeiro, abra o jogo e escolha Conectar jogador 2.");hint.setTextColor(0xffb8e1c8);hint.setPadding(0,dp(8),0,dp(8));shell.addView(hint);
        Button pair=button("Parear no Android"),refresh=button("Atualizar"),disconnect=button("Desconectar");
        pair.setOnClickListener(v->startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)));
        refresh.setOnClickListener(v->refresh());disconnect.setOnClickListener(v->{disconnect();status.setText("Desconectado");});row(shell,pair,refresh,disconnect);
        ListView list=new ListView(this);deviceNames=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1);list.setAdapter(deviceNames);shell.addView(list,new LinearLayout.LayoutParams(-1,dp(108)));list.setOnItemClickListener((a,v,p,id)->{if(p<devices.size())connect(devices.get(p));});
        TextView analog=new TextView(this);analog.setGravity(Gravity.CENTER);analog.setText("ANALÓGICO\nArraste para mover");analog.setTextColor(0xffeffff5);analog.setBackgroundColor(0xff183c2b);shell.addView(analog,new LinearLayout.LayoutParams(-1,0,1));
        analog.setOnTouchListener((v,e)->{
            int a=e.getActionMasked();
            if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){axisX=axisY=0;}
            else if(e.getPointerCount()==1&&v.getWidth()>0&&v.getHeight()>0){axisX=Math.max(-1,Math.min(1,2*e.getX()/v.getWidth()-1));axisY=Math.max(-1,Math.min(1,1-2*e.getY()/v.getHeight()));}
            return true;
        });
        String[][] labels={{"L","Z","START","R"},{"←","↑","↓","→"},{"C←","C↑","C↓","C→"},{"B","A"}};
        int[][] bits={{13,5,4,12},{1,3,2,0},{9,11,10,8},{6,7}};
        for(int i=0;i<labels.length;i++){Button[] controls=new Button[labels[i].length];for(int j=0;j<controls.length;j++){
            int bit=1<<bits[i][j];Button b=button(labels[i][j]);controls[j]=b;
            b.setOnTouchListener((v,e)->{int a=e.getActionMasked();if(a==MotionEvent.ACTION_DOWN){buttons.getAndUpdate(x->x|bit);v.setPressed(true);}else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){buttons.getAndUpdate(x->x&~bit);v.setPressed(false);}return true;});
        }row(shell,controls);}
        setContentView(shell);
    }
    private boolean permission(boolean ask){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            if(ask)requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},804);return false;
        }return true;
    }
    private void refresh(){
        if(adapter==null){status.setText("Bluetooth indisponível");return;}
        if(!permission(true))return;
        try{devices.clear();deviceNames.clear();for(BluetoothDevice d:adapter.getBondedDevices()){devices.add(d);String name=d.getName();deviceNames.add((name==null?"Dispositivo":name)+" • "+d.getAddress());}status.setText(devices.isEmpty()?"Nenhum aparelho pareado":"Escolha o aparelho que está rodando o jogo");}
        catch(Exception e){status.setText("Bluetooth indisponível. Confira as permissões.");}
    }
    private void connect(BluetoothDevice device){
        if(!permission(true))return;
        disconnect();int session=generation.incrementAndGet();status.setText("Conectando…");
        new Thread(()->{
            BluetoothSocket local=null;
            try{
                if(device.getBondState()!=BluetoothDevice.BOND_BONDED)throw new java.io.IOException("Pareamento necessário");
                local=device.createRfcommSocketToServiceRecord(BluetoothPad.UUID_PAD);
                synchronized(this){if(generation.get()!=session){local.close();return;}socket=local;}
                local.connect();
                DataOutputStream out=new DataOutputStream(local.getOutputStream());
                DataInputStream in=new DataInputStream(local.getInputStream());
                out.writeInt(PadFrame.MAGIC);out.flush();if(in.readInt()!=PadFrame.MAGIC)throw new java.io.IOException("Versão incompatível");
                postStatus(session,"Conectado • jogador 2");
                while(generation.get()==session){
                    new PadFrame(buttons.get(),axisX,axisY).write(out);out.flush();Thread.sleep(30);
                }
            }catch(Exception e){postStatus(session,"Não conectado. Confira o pareamento e o host.");}
            finally{try{if(local!=null)local.close();}catch(Exception ignored){}synchronized(this){if(socket==local)socket=null;}}
        },"Retro64-pad-client").start();
    }
    private void postStatus(int session,String value){runOnUiThread(()->{if(generation.get()==session&&!isFinishing())status.setText(value);});}
    private synchronized void disconnect(){generation.incrementAndGet();buttons.set(0);axisX=axisY=0;BluetoothSocket old=socket;socket=null;try{if(old!=null)old.close();}catch(Exception ignored){}}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==804){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)refresh();else status.setText("Bluetooth não autorizado. Confira Permissões e acessos no menu do Retro64.");}}
    @Override protected void onResume(){super.onResume();if(permission(false))refresh();}
    @Override protected void onStop(){disconnect();super.onStop();}
    @Override protected void onDestroy(){disconnect();super.onDestroy();}
}
