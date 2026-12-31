/*
 * Mupen64PlusAE, an N64 emulator for the Android platform
 *
 * Copyright (C) 2013 Paul Lamb
 *
 * This file is part of Mupen64PlusAE.
 *
 * Mupen64PlusAE is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * Mupen64PlusAE is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with Mupen64PlusAE. If
 * not, see <http://www.gnu.org/licenses/>.
 *
 * Authors: littleguy77
 */
package paulscode.android.mupen64plusae.game;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.drawable.BitmapDrawable;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentManager;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.PreferenceManager;

import android.os.VibratorManager;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.PointerIcon;
import android.view.View;
import android.view.Window;
import android.view.WindowManager.LayoutParams;
import android.view.inputmethod.InputMethodManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.HttpURLConnection;
import java.net.URL;

import paulscode.android.mupen64plusae.R;
import paulscode.android.mupen64plusae.BuildConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.net.InetAddress;
import java.util.ArrayList;

import paulscode.android.mupen64plusae.ActivityHelper;
import paulscode.android.mupen64plusae.DrawerDrawable;
import paulscode.android.mupen64plusae.jni.RetroAchievementsManager;
import paulscode.android.mupen64plusae.GameSidebar;
import paulscode.android.mupen64plusae.GameSidebar.GameSidebarActionHandler;
import paulscode.android.mupen64plusae.dialog.ConfirmationDialog.PromptConfirmListener;
import paulscode.android.mupen64plusae.dialog.Prompt;
import paulscode.android.mupen64plusae.input.PeripheralController;
import paulscode.android.mupen64plusae.input.SensorController;
import paulscode.android.mupen64plusae.input.TouchController;
import paulscode.android.mupen64plusae.input.map.VisibleTouchMap;
import paulscode.android.mupen64plusae.input.provider.AbstractProvider;
import paulscode.android.mupen64plusae.input.provider.AxisProvider;
import paulscode.android.mupen64plusae.input.provider.KeyProvider;
import paulscode.android.mupen64plusae.input.provider.KeyProvider.ImeFormula;
import paulscode.android.mupen64plusae.jni.CoreFragment;
import paulscode.android.mupen64plusae.jni.CoreFragment.CoreEventListener;
import paulscode.android.mupen64plusae.netplay.NetplayFragment;
import paulscode.android.mupen64plusae.netplay.room.NetplayClientSetupDialog;
import paulscode.android.mupen64plusae.netplay.room.NetplayServerSetupDialog;
import paulscode.android.mupen64plusae.persistent.AppData;
import paulscode.android.mupen64plusae.persistent.GamePrefs;
import paulscode.android.mupen64plusae.persistent.GlobalPrefs;
import paulscode.android.mupen64plusae.jni.CoreTypes.PakType;
import paulscode.android.mupen64plusae.profile.ControllerProfile;
import paulscode.android.mupen64plusae.util.CountryCode;
import paulscode.android.mupen64plusae.util.DisplayResolutionData;
import paulscode.android.mupen64plusae.util.DisplayWrapper;
import paulscode.android.mupen64plusae.util.FileUtil;
import paulscode.android.mupen64plusae.util.LocaleContextWrapper;
import paulscode.android.mupen64plusae.util.Notifier;
import paulscode.android.mupen64plusae.util.RomDatabase;

import static paulscode.android.mupen64plusae.persistent.GlobalPrefs.DEFAULT_LOCALE_OVERRIDE;

//@formatter:off
/**
* (start)
*    |
* onCreate <-- (killed) <---------\
*    |                            |
* onStart  <-- onRestart <-----\  |
*    |                         |  |
* onResume <----------------\  |  |
*    |                      |  |  |
* [*onSurfaceCreated*]      |  |  |
*    |                      |  |  |
* [*onSurfaceChanged*]      |  |  |
*    |                      |  |  |
* [*onWindowFocusChanged*]  |  |  |
*    |                      |  |  |
* (running)                 |  |  |
*    |                      |  |  |
* [*onWindowFocusChanged*]  |  |  |
*    |                      |  |  |
* onPause ------------------/  |  |
*    |                         |  |
* [*onSurfaceDestroyed*]       |  |
*    |                         |  |
* onStop ----------------------/--/
*    |
* onDestroy
*    |
* (end)
*
*
* [*non-deterministic sequence*]
*
*
*/
//@formatter:on

public class GameActivity extends AppCompatActivity implements PromptConfirmListener,
        GameSidebarActionHandler, CoreEventListener, View.OnTouchListener,
        NetplayClientSetupDialog.OnServerDialogActionListener,
        NetplayServerSetupDialog.OnClientDialogActionListener, NetplayFragment.NetplayListener,
        RetroAchievementsManager.GameLoadListener
{
    private static final String TAG = "GameActivity";

    // Leaderboard tracker views keyed by tracker ID (bottom-right)
    private final android.util.SparseArray<TextView> mLeaderboardTrackers = new android.util.SparseArray<>();
    private paulscode.android.mupen64plusae.retro.HouseBanner retro64GameHouse;
    private final android.os.Handler retro64CaptureClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private int retro64CaptureMode;
    private boolean retro64ProjectionPending,retro64ClosedStopped,retro64ClosedClosing,retro64FrameLogged,retro64ExplicitExitRequested;
    private final android.os.Handler retro64CloseClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable retro64CloseWhenBackground=this::retro64CloseBackground;
    private void retro64CloseBackground(){
        if(!BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE||!retro64ClosedStopped||retro64ProjectionPending||retro64ClosedClosing)return;
        paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.drainThen(()->{
            if(!retro64ClosedStopped||retro64ProjectionPending||retro64ClosedClosing)return;
            if(mCoreFragment==null)return;
            if(!mCoreFragment.isRunning()&&!mCoreFragment.isShuttingDown())return; // the core-start callback retries if needed
            retro64ClosedClosing=true;
            if(mCoreFragment.isShuttingDown())return;
            mCoreFragment.requestClosedExit(false);
        });
    }
    private void retro64ScheduleClosedStop(){if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&retro64ClosedStopped&&!retro64ProjectionPending&&!retro64ClosedClosing){retro64CloseClock.removeCallbacks(retro64CloseWhenBackground);retro64CloseClock.postDelayed(retro64CloseWhenBackground,700);}}
    private long retro64ActiveMs,retro64PreviousTick;
    private boolean retro64WasActive;
    private int retro64LowFpsSamples;
    private boolean retro64Recovery;
    private static final int RETRO64_PROJECTION=6411, RETRO64_AUDIO_PERMISSION=6412;
    private final Runnable retro64Tick=new Runnable(){public void run(){
        View counter=findViewById(R.id.retro64GameCounter);if(counter==null)return;
        long v=paulscode.android.mupen64plusae.retro.GameCaptureService.started,a=paulscode.android.mupen64plusae.retro.AudioCaptureService.started;
        android.widget.Button videoButton=findViewById(R.id.retro64GameVideo);
        android.widget.Button audioButton=findViewById(R.id.retro64GameAudio);
        boolean busy=retro64ProjectionPending || (BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE
                && (paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.busy()||(mCoreFragment!=null&&mCoreFragment.closedCheckpointBusy())));
        videoButton.setText(v>0?"■ Parar":"● Vídeo");
        audioButton.setText(a>0?"■ Parar":"● Áudio");
        videoButton.setEnabled(v>0 || (a==0 && !busy));
        audioButton.setEnabled(a>0 || (v==0 && !busy));
        long now=android.os.SystemClock.elapsedRealtime();
        boolean active=retro64Foreground&&!retro64EditingControls&&mDrawerLayout!=null&&!mDrawerLayout.isDrawerOpen(GravityCompat.START)&&retro64LastFrame>0&&now-retro64LastFrame<1500&&v==0&&a==0;
        retro64ActiveMs=paulscode.android.mupen64plusae.retro.AdBreakPolicy.accrue(retro64ActiveMs,retro64PreviousTick,now,retro64WasActive,active);
        retro64PreviousTick=now;retro64WasActive=active;
        long started=Math.max(v,a);counter.setVisibility(started>0?View.VISIBLE:View.GONE);
        if(started>0){long sec=(android.os.SystemClock.elapsedRealtime()-started)/1000;((android.widget.TextView)counter).setText(String.format(java.util.Locale.ROOT,"%02d:%02d",sec/60,sec%60));}
        retro64CaptureClock.postDelayed(this,500);
    }};
    private void retro64GameAds(){
        android.widget.FrameLayout slot=findViewById(R.id.retro64GameBanner);
        if(retro64GameHouse!=null){retro64GameHouse.stop();retro64GameHouse=null;}
        if(slot!=null)slot.setVisibility(View.GONE); // Never show promotions during gameplay or capture.
    }
    private void retro64StartCapture(int mode){
        if(android.os.Build.VERSION.SDK_INT<29){android.widget.Toast.makeText(this,"Captura interna exige Android 10+",0).show();return;}
        long video=paulscode.android.mupen64plusae.retro.GameCaptureService.started,audio=paulscode.android.mupen64plusae.retro.AudioCaptureService.started;
        if(retro64ProjectionPending || retro64ClosedClosing || (BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&mCoreFragment!=null&&mCoreFragment.closedCheckpointBusy()))return;
        if(video>0||audio>0){
            if((mode==1 && video==0)||(mode==2 && audio==0))return;
            if(video>0)startService(new Intent(this,paulscode.android.mupen64plusae.retro.GameCaptureService.class).setAction(paulscode.android.mupen64plusae.retro.GameCaptureService.STOP));
            if(audio>0)startService(new Intent(this,paulscode.android.mupen64plusae.retro.AudioCaptureService.class).setAction("STOP"));
            return;
        }
        if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.busy())return;
        new android.app.AlertDialog.Builder(this)
                .setTitle(mode==1?"Gravar vídeo do jogo?":"Gravar áudio do jogo?")
                .setMessage("O Android solicita autorização a cada captura. A permissão de áudio interno aparece como microfone, mas o Studio grava somente o áudio do jogo. Se houver opção, escolha apenas o emulador. "
                        + "Toque em Parar para salvar no celular. O arquivo só será enviado se você decidir compartilhá-lo.")
                .setNegativeButton("Cancelar",null)
                .setPositiveButton("Continuar",(dialog,which)->retro64ConfirmCapture(mode))
                .show();
    }
    private void retro64ConfirmCapture(int mode){
        if(isFinishing() || isDestroyed() || retro64ProjectionPending || retro64ClosedClosing)return;
        if(paulscode.android.mupen64plusae.retro.GameCaptureService.started>0
                || paulscode.android.mupen64plusae.retro.AudioCaptureService.started>0
                || (BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE && paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.busy()))return;
        retro64CaptureMode=mode;
        retro64ProjectionPending=true;
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},RETRO64_AUDIO_PERMISSION);return;}
        retro64Projection();
    }
    private void retro64Projection(){
        try{android.media.projection.MediaProjectionManager m=getSystemService(android.media.projection.MediaProjectionManager.class);startActivityForResult(m.createScreenCaptureIntent(),RETRO64_PROJECTION);}catch(Exception e){retro64ProjectionPending=false;retro64ScheduleClosedStop();android.widget.Toast.makeText(this,"Captura indisponível",0).show();}
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);if(code==RETRO64_AUDIO_PERMISSION){if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)retro64Projection();else{retro64ProjectionPending=false;retro64ScheduleClosedStop();android.widget.Toast.makeText(this,"Áudio não autorizado. Altere em Permissões e acessos do Retro64.",android.widget.Toast.LENGTH_LONG).show();}}
        if(code==RETRO64_BT_PERMISSION){if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)retro64ChooseBluetooth();else android.widget.Toast.makeText(this,"Bluetooth não autorizado. Altere em Permissões e acessos do Retro64.",android.widget.Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);if(code!=RETRO64_PROJECTION)return;
        retro64ProjectionPending=false;
        if(result!=RESULT_OK||data==null||isFinishing()){retro64ScheduleClosedStop();return;}
        int captureKind=retro64CaptureMode==2?paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.AUDIO:paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.VIDEO;
        if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&!paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.request(captureKind)){retro64ScheduleClosedStop();return;}
        Intent service=new Intent(this,retro64CaptureMode==2?paulscode.android.mupen64plusae.retro.AudioCaptureService.class:paulscode.android.mupen64plusae.retro.GameCaptureService.class);
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        service.putExtra("result",result).putExtra("data",data).putExtra("width",dm.widthPixels).putExtra("height",dm.heightPixels).putExtra("density",dm.densityDpi);
        try{startForegroundService(service);}catch(Exception e){if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE)paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.finished(captureKind);android.widget.Toast.makeText(this,"Não foi possível iniciar captura",0).show();}retro64ScheduleClosedStop();
    }
    private void retro64Photo(boolean crop){
        if(android.os.Build.VERSION.SDK_INT<29||mGameSurface.getWidth()<1||mGameSurface.getHeight()<1)return;
        android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(mGameSurface.getWidth(),mGameSurface.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
        android.view.PixelCopy.request(mGameSurface,bitmap,result->{
            if(result!=android.view.PixelCopy.SUCCESS){bitmap.recycle();android.widget.Toast.makeText(this,"A tela ainda não está disponível",0).show();return;}
            new Thread(()->{
                android.net.Uri uri=null;try{android.content.ContentValues v=new android.content.ContentValues();v.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,"Retro64-"+System.currentTimeMillis()+".png");v.put(android.provider.MediaStore.Images.Media.MIME_TYPE,"image/png");v.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,"Pictures/Retro64");v.put(android.provider.MediaStore.Images.Media.IS_PENDING,1);
                    uri=getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new java.io.IOException();
                    try(java.io.OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null||!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out))throw new java.io.IOException();}
                    v.clear();v.put(android.provider.MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,v,null,null);final android.net.Uri saved=uri;
                    runOnUiThread(()->{if(!isFinishing()){android.widget.Toast.makeText(this,"Imagem salva em Pictures/Retro64",0).show();if(crop)paulscode.android.mupen64plusae.retro.ImageStudio.open(this,saved);}});
                }catch(Exception e){if(uri!=null)getContentResolver().delete(uri,null,null);runOnUiThread(()->android.widget.Toast.makeText(this,"Falha ao salvar imagem",0).show());}finally{bitmap.recycle();}
            },"Retro64-photo").start();
        },retro64CaptureClock);
    }
    private void retro64FitSurface(FrameLayout.LayoutParams p){
        View host=findViewById(R.id.retro64GameViewport);if(host==null||host.getWidth()<1||host.getHeight()<1)return;
        float factor=Math.min(1f,Math.min((float)host.getWidth()/Math.max(1,p.width),(float)host.getHeight()/Math.max(1,p.height)));
        p.width=Math.max(1,Math.round(p.width*factor));p.height=Math.max(1,Math.round(p.height*factor));p.gravity=Gravity.CENTER;
    }
    private static final int RETRO64_BT_PERMISSION=6413;
    private paulscode.android.mupen64plusae.retro.BluetoothPad.Host retro64BluetoothHost;
    private int retro64BluetoothGeneration;
    private boolean retro64BluetoothConnected,retro64BluetoothWasPlugged;
    private long retro64BluetoothStarted;
    private long retro64CheckpointAt=android.os.SystemClock.elapsedRealtime();
    private volatile boolean retro64Foreground;
    private int retro64GoodStartupFrames;
    private boolean retro64StartupConfirmed,retro64TrialScheduled;
    private long retro64StableSince,retro64LastThermalCheck;
    private volatile long retro64LastFrame;
    private void retro64ChooseBluetooth(){
        if(mIsNetplayEnabled||mCoreFragment==null||!mCoreFragment.hasServiceStarted()||mGamePrefs.isControllerShared||mGlobalPrefs.useRaphnetDevicesIfAvailable){
            android.widget.Toast.makeText(this,"Controle remoto disponível em partida local com controle Android",0).show();return;
        }
        if(android.os.Build.VERSION.SDK_INT>=31&&checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},RETRO64_BT_PERMISSION);return;
        }
        android.bluetooth.BluetoothManager manager=getSystemService(android.bluetooth.BluetoothManager.class);
        android.bluetooth.BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
        if(adapter==null){android.widget.Toast.makeText(this,"Bluetooth indisponível neste aparelho",0).show();return;}
        if(mGamePrefs.playerMap.isPlayerAvailable(2)){
            android.widget.Toast.makeText(this,"O jogador 2 já usa um controle físico",0).show();return;
        }
        try{
            if(!adapter.isEnabled()){android.widget.Toast.makeText(this,"Ative e pareie o Bluetooth nas configurações do Android",0).show();return;}
            java.util.ArrayList<android.bluetooth.BluetoothDevice> devices=new java.util.ArrayList<>(adapter.getBondedDevices());
            if(devices.isEmpty()){android.widget.Toast.makeText(this,"Pareie os dois celulares no Android primeiro",0).show();return;}
            String[] names=new String[devices.size()];
            for(int i=0;i<devices.size();i++){String name=devices.get(i).getName();names[i]=(name==null?"Dispositivo":name)+" • "+devices.get(i).getAddress();}
            new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Controle Bluetooth — jogador 2")
                .setItems(names,(d,i)->retro64StartBluetooth(adapter,devices.get(i))).setNegativeButton("Cancelar",null).show();
        }catch(Exception e){android.widget.Toast.makeText(this,"Bluetooth indisponível",0).show();}
    }
    private void retro64StartBluetooth(android.bluetooth.BluetoothAdapter adapter,android.bluetooth.BluetoothDevice device){
        retro64StopBluetooth();
        final int generation=++retro64BluetoothGeneration;
        retro64BluetoothWasPlugged=isControllerPlugged[1]||mGlobalPrefs.allEmulatedControllersPlugged;
        retro64BluetoothStarted=android.os.SystemClock.elapsedRealtime();
        retro64BluetoothHost=new paulscode.android.mupen64plusae.retro.BluetoothPad.Host(adapter,device,new paulscode.android.mupen64plusae.retro.BluetoothPad.Listener(){
            @Override public void connected(){runOnUiThread(()->{
                if(generation!=retro64BluetoothGeneration||mCoreFragment==null)return;
                retro64BluetoothConnected=true;isControllerPlugged[1]=true;
                mCoreFragment.updateControllerConfig(1,true,mGamePrefs.getPakType(2));
                android.widget.Toast.makeText(GameActivity.this,"Jogador 2 conectado",0).show();
            });}
            @Override public void state(paulscode.android.mupen64plusae.retro.PadFrame frame){runOnUiThread(()->{
                if(generation!=retro64BluetoothGeneration||!retro64BluetoothConnected||mCoreFragment==null)return;
                if(retro64EditingControls)frameNeutral();else mCoreFragment.setControllerState(1,frame.buttons(),frame.x,frame.y,false);
            });}
            @Override public void closed(String status){runOnUiThread(()->{
                if(generation!=retro64BluetoothGeneration)return;
                retro64StopBluetooth();android.widget.Toast.makeText(GameActivity.this,status,0).show();
            });}
        });
        retro64BluetoothHost.start();
        mDrawerLayout.closeDrawer(GravityCompat.START);
        android.widget.Toast.makeText(this,"Aguardando o controle do aparelho selecionado",android.widget.Toast.LENGTH_LONG).show();
    }
    private void frameNeutral(){if(mCoreFragment!=null)mCoreFragment.setControllerState(1,new boolean[16],0,0,false);}
    private void retro64StopBluetooth(){
        ++retro64BluetoothGeneration;
        if(retro64BluetoothHost!=null){retro64BluetoothHost.close();retro64BluetoothHost=null;}
        if(retro64BluetoothConnected&&mCoreFragment!=null){
            frameNeutral();mCoreFragment.updateControllerConfig(1,retro64BluetoothWasPlugged,mGamePrefs.getPakType(2));
            isControllerPlugged[1]=retro64BluetoothWasPlugged;
        }
        retro64BluetoothConnected=false;
    }
    private boolean retro64EditingControls;
    private String retro64DragAsset;
    private int retro64DragPointer=-1;
    private int retro64PreviousDrawerLock;
    private float retro64DragOffsetX,retro64DragOffsetY;
    private android.graphics.Rect retro64DragFrame;
    private final java.util.Map<String,Integer> retro64OriginalCoords=new java.util.HashMap<>();
    private final java.util.Set<String> retro64MovedAssets=new java.util.HashSet<>();
    private static final String[] RETRO64_CONTROL_ASSETS={"analog","dpad","buttonS","buttonZ","buttonL","buttonR","buttonA","buttonB","groupAB","buttonCu","buttonCd","buttonCl","buttonCr","groupC","buttonSen"};
    private String retro64ControlKey(String asset,String axis){
        return mGamePrefs.touchscreenProfile.getName()+":"+
            getResources().getConfiguration().orientation+":"+asset+axis;
    }
    private void retro64DefaultPortraitControls(){
        // Bundled skins support individual A/B and C buttons. Do not alter a custom profile or skin.
        if(getResources().getConfiguration().orientation!=android.content.res.Configuration.ORIENTATION_PORTRAIT||
           mGlobalPrefs.isCustomTouchscreenSkin||mGlobalPrefs.GetTouchscreenProfilesConfig().keySet().contains(mGamePrefs.touchscreenProfile.getName()))return;
        String name=mGamePrefs.touchscreenProfile.getName();
        if(!"Analog".equals(name)&&!"Digital".equals(name)&&!"Everything".equals(name))return;
        if(mGamePrefs.touchscreenProfile.getInt("groupAB-x",-1)>=0){
            mGamePrefs.touchscreenProfile.putInt("groupAB-x",-1);mGamePrefs.touchscreenProfile.putInt("groupAB-y",-1);
            retro64DefaultPosition("buttonA",95,69);retro64DefaultPosition("buttonB",77,92);
        }
        if(mGamePrefs.touchscreenProfile.getInt("groupC-x",-1)>=0){
            mGamePrefs.touchscreenProfile.putInt("groupC-x",-1);mGamePrefs.touchscreenProfile.putInt("groupC-y",-1);
            retro64DefaultPosition("buttonCu",66,27);retro64DefaultPosition("buttonCl",53,45);
            retro64DefaultPosition("buttonCr",80,45);retro64DefaultPosition("buttonCd",66,63);
        }
    }
    private void retro64DefaultPosition(String asset,int x,int y){
        mGamePrefs.touchscreenProfile.putInt(asset+"-x",x);mGamePrefs.touchscreenProfile.putInt(asset+"-y",y);
    }
    private void retro64LoadControlPositions(){
        android.content.SharedPreferences prefs=getSharedPreferences("retro64_control_layout",MODE_PRIVATE);
        for(String asset:RETRO64_CONTROL_ASSETS)for(String axis:new String[]{"-x","-y"}){
            String key=retro64ControlKey(asset,axis);
            // Do not enable previously hidden buttons or alter their appearance.
            if(mGamePrefs.touchscreenProfile.getInt(asset+"-x",-1)>=0&&mGamePrefs.touchscreenProfile.getInt(asset+"-y",-1)>=0&&prefs.contains(key))
                mGamePrefs.touchscreenProfile.putInt(asset+axis,Math.max(0,Math.min(100,prefs.getInt(key,0))));
        }
    }
    private void retro64ToggleControlEdit(){
        if(retro64EditingControls){retro64FinishControlEdit(true);return;}
        if(mTouchscreenMap==null||mTouchscreenController==null||mCoreFragment==null||!mCoreFragment.hasServiceStarted()||mIsNetplayEnabled){
            android.widget.Toast.makeText(this,"Edite os controles durante uma partida local iniciada",0).show();return;
        }
        retro64OriginalCoords.clear();retro64MovedAssets.clear();
        for(String asset:RETRO64_CONTROL_ASSETS)for(String axis:new String[]{"-x","-y"})
            retro64OriginalCoords.put(asset+axis,mGamePrefs.touchscreenProfile.getInt(asset+axis,-1));
        retro64EditingControls=true;retro64DragAsset=null;retro64DragPointer=-1;
        mCoreFragment.pauseEmulator();mOverlay.onTouchControlsShow();
        retro64PreviousDrawerLock=mDrawerLayout.getDrawerLockMode(GravityCompat.START);
        mDrawerLayout.setDrawerLockMode(androidx.drawerlayout.widget.DrawerLayout.LOCK_MODE_LOCKED_CLOSED,GravityCompat.START);
        ((android.widget.Button)findViewById(R.id.retro64GameEdit)).setText("SALVAR");
        findViewById(R.id.retro64GameEditCancel).setVisibility(View.VISIBLE);
        android.widget.Toast.makeText(this,"Arraste os botões e toque em Salvar",0).show();
    }
    private void retro64FinishControlEdit(boolean save){retro64FinishControlEdit(save,true);}
    private void retro64FinishControlEdit(boolean save,boolean resume){
        if(!retro64EditingControls)return;
        if(save){
            android.content.SharedPreferences.Editor editor=getSharedPreferences("retro64_control_layout",MODE_PRIVATE).edit();
            for(String asset:retro64MovedAssets)for(String axis:new String[]{"-x","-y"})
                editor.putInt(retro64ControlKey(asset,axis),mGamePrefs.touchscreenProfile.getInt(asset+axis,0));
            editor.apply();
        }else{
            for(String asset:retro64MovedAssets){
                for(String axis:new String[]{"-x","-y"})mGamePrefs.touchscreenProfile.putInt(asset+axis,retro64OriginalCoords.get(asset+axis));
                mTouchscreenMap.refreshButtonPosition(mGamePrefs.touchscreenProfile,asset);
            }
        }
        retro64EditingControls=false;retro64DragAsset=null;retro64DragPointer=-1;retro64MovedAssets.clear();
        mDrawerLayout.setDrawerLockMode(retro64PreviousDrawerLock,GravityCompat.START);
        ((android.widget.Button)findViewById(R.id.retro64GameEdit)).setText("EDITAR");
        findViewById(R.id.retro64GameEditCancel).setVisibility(View.GONE);mOverlay.postInvalidate();mOverlay.requestFocus();
        if(resume&&mCoreFragment!=null&&!mDrawerLayout.isDrawerOpen(GravityCompat.START))mCoreFragment.resumeEmulator();
    }
    private boolean retro64DragControl(MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            retro64DragAsset=null;retro64DragPointer=event.getPointerId(0);
            int x=(int)event.getX(),y=(int)event.getY();
            int button=mTouchscreenMap.getButtonPress(x,y);
            if(button!=paulscode.android.mupen64plusae.input.map.TouchMap.UNMAPPED){
                retro64DragAsset=paulscode.android.mupen64plusae.input.map.TouchMap.ASSET_NAMES.get(button);
                if(retro64DragAsset!=null&&!retro64DragAsset.isEmpty())retro64DragFrame=mTouchscreenMap.getButtonFrame(retro64DragAsset);
                else retro64DragAsset=null;
            }else if(mTouchscreenMap.isInCaptureRange(mTouchscreenMap.getAnalogDisplacementOriginal(x,y))){
                retro64DragAsset="analog";retro64DragFrame=mTouchscreenMap.getAnalogFrame();
            }
            if(retro64DragAsset!=null&&retro64DragFrame!=null&&!retro64DragFrame.isEmpty()){
                retro64DragOffsetX=x-retro64DragFrame.left;retro64DragOffsetY=y-retro64DragFrame.top;
            }else retro64DragAsset=null;
        }else if(action==MotionEvent.ACTION_MOVE&&retro64DragAsset!=null){
            int index=event.findPointerIndex(retro64DragPointer);
            if(index>=0){
                int w=mOverlay.getWidth()-retro64DragFrame.width(),h=mOverlay.getHeight()-retro64DragFrame.height();
                if(w>0&&h>0){
                    int x=paulscode.android.mupen64plusae.retro.ControlPlacement.percent(event.getX(index),retro64DragOffsetX,mOverlay.getWidth(),retro64DragFrame.width());
                    int y=paulscode.android.mupen64plusae.retro.ControlPlacement.percent(event.getY(index),retro64DragOffsetY,mOverlay.getHeight(),retro64DragFrame.height());
                    if(x<0||y<0)return true;
                    mGamePrefs.touchscreenProfile.putInt(retro64DragAsset+"-x",x);mGamePrefs.touchscreenProfile.putInt(retro64DragAsset+"-y",y);
                    retro64MovedAssets.add(retro64DragAsset);
                    mTouchscreenMap.refreshButtonPosition(mGamePrefs.touchscreenProfile,retro64DragAsset);mOverlay.postInvalidate();
                }
            }
        }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||
                 (action==MotionEvent.ACTION_POINTER_UP&&event.getPointerId(event.getActionIndex())==retro64DragPointer)){
            retro64DragAsset=null;retro64DragPointer=-1;
        }
        return true;
    }
    private void retro64ObserveViewport(){
        View host=findViewById(R.id.retro64GameViewport);host.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l==or-ol&&b-t==ob-ot)return;
            DisplayResolutionData data=new DisplayResolutionData(mGlobalPrefs,this,mDrawerLayout,mGamePrefs.displayScaling);
            FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)mGameSurface.getLayoutParams();p.width=Math.round(data.getSurfaceResolutionWidth()*mGamePrefs.videoSurfaceZoom/100f);p.height=Math.round(data.getSurfaceResolutionHeight()*mGamePrefs.videoSurfaceZoom/100f);retro64FitSurface(p);mGameSurface.setLayoutParams(p);
        });
    }
    private void retro64StartupProgress(int stage,String label,boolean done){
        runOnUiThread(()->{
            android.widget.ProgressBar progress=findViewById(R.id.retro64GameProgress);
            android.widget.TextView text=findViewById(R.id.retro64GameProgressLabel);
            if(progress!=null){progress.setProgress(stage);progress.setVisibility(done?View.GONE:View.VISIBLE);}
            if(text!=null){text.setText(label);text.setVisibility(done?View.GONE:View.VISIBLE);}
        });
    }
    private void retro64GameTools(){
        View viewport=findViewById(R.id.retro64GameViewport);
        if(viewport!=null)retro64ObserveViewport();
        if(findViewById(R.id.retro64GameHeader)==null)return;
        findViewById(R.id.retro64GameVideo).setOnClickListener(v->retro64StartCapture(1));findViewById(R.id.retro64GameAudio).setOnClickListener(v->retro64StartCapture(2));
        findViewById(R.id.retro64GamePhoto).setOnClickListener(v->retro64Photo(false));findViewById(R.id.retro64GameCrop).setOnClickListener(v->retro64Photo(true));
        findViewById(R.id.retro64GameEdit).setOnClickListener(v->retro64ToggleControlEdit());
        findViewById(R.id.retro64GameEditCancel).setOnClickListener(v->retro64FinishControlEdit(false));
        retro64CaptureClock.post(retro64Tick);
        retro64StartupProgress(20,retro64Recovery?"Recuperação: perfil gráfico seguro":"Preparando configuração gráfica",false);
    }
    private LinearLayout mTrackerContainer;

    // Challenge indicator views keyed by achievement ID (top-right) — ImageViews
    private final android.util.SparseArray<View> mChallengeViews = new android.util.SparseArray<>();
    private LinearLayout mChallengeContainer;

    // Single progress indicator (bottom-left): icon + text
    private LinearLayout mProgressContainer;
    private ImageView    mProgressIcon;
    private TextView     mProgressText;

    // Live achievements dialog — non-null while the dialog is open
    private androidx.appcompat.app.AlertDialog mAchievementsDialog;
    private android.widget.ArrayAdapter<AchievementItem> mAchievementsAdapter;
    private ArrayList<AchievementItem> mAchievementItems;


    // Activity and views
    private GameOverlay mOverlay;
    private FpsOverlay mFpsOverlay;
    private DrawerLayout mDrawerLayout;
    private GameSidebar mGameSidebar;
    private GameSurface mGameSurface;

    // Input resources
    private VisibleTouchMap mTouchscreenMap;
    private KeyProvider mKeyProvider;
    private AxisProvider mAxisProvider;
    TouchController mTouchscreenController;
    private SensorController mSensorController;
    private long mLastTouchTime;
    private Handler mHandler;

    // args data
    private boolean mShouldExit = false;
    private String mRomPath = null;
    private String mZipPath = null;
    private String mRomMd5 = null;
    private String mRomCrc = null;
    private String mRomGoodName = null;
    private String mRomDisplayName = null;
    private String mRomHeaderName = null;
    private byte mRomCountryCode = 0;
    private String mRomArtPath = null;
    private boolean mDoRestart = false;
    private boolean mIsNetplayEnabled = false;
    private boolean mIsNetplayServer = false;
    private boolean mForceExit = false;
    private int mServerPort = 0;

    // App data and user preferences
    private AppData mAppData = null;
    private GlobalPrefs mGlobalPrefs = null;
    private GamePrefs mGamePrefs = null;
    private DisplayResolutionData mDisplayResolutionData = null;

    private static final String STATE_DRAWER_OPEN = "STATE_DRAWER_OPEN";
    private boolean mDrawerOpenState = false;

    private static final String STATE_CORE_FRAGMENT = "STATE_CORE_FRAGMENT";
    private CoreFragment mCoreFragment = null;

    private static final String STATE_NETPLAY_FRAGMENT = "STATE_NETPLAY_FRAGMENT";
    private NetplayFragment mNetplayFragment = null;

    private final boolean[] isControllerPlugged = new boolean[4];

    private static final String STATE_CURRENT_FPS = "STATE_CURRENT_FPS";
    private int currentFps = -1;

    private static final String STATE_NETPLAY_CLIENT_DIALOG = "STATE_NETPLAY_CLIENT_DIALOG";
    private NetplayClientSetupDialog mNetplayClientDialog = null;

    private static final String STATE_NETPLAY_SERVER_DIALOG = "STATE_NETPLAY_SERVER_DIALOG";
    private NetplayServerSetupDialog mNetplayServerDialog = null;

    @Override
    protected void attachBaseContext(Context newBase) {

        String localeCode;

        try
        {
            // Fire TV Cube (2nd generation) on Android 9 ( Fire OS 7.2.4.2 / PS7242/2216 ) crash here with a null exception when calling getDefaultSharedPreferences.
            SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences( newBase );

            // Locale
            localeCode = preferences.getString( GlobalPrefs.KEY_LOCALE_OVERRIDE, DEFAULT_LOCALE_OVERRIDE );
        }
        catch(NullPointerException exception)
        {
            Log.i(TAG, "Null exception in attachBaseContext");
            localeCode = LocaleContextWrapper.getLocalCode();
        }

        if(TextUtils.isEmpty(localeCode))
        {
            super.attachBaseContext(newBase);
        }
        else
        {
            super.attachBaseContext(LocaleContextWrapper.wrap(newBase,localeCode));
        }
    }

    @Override
    protected void onNewIntent( Intent intent )
    {
        Log.i(TAG, "onNewIntent");
        // If the activity is already running and is launched again (e.g. from a file manager app),
        // the existing instance will be reused rather than a new one created. This behavior is
        // specified in the manifest (launchMode = singleTask). In that situation, any activities
        // above this on the stack (e.g. GameActivity, GamePrefsActivity) will be destroyed
        // gracefully and onNewIntent() will be called on this instance. onCreate() will NOT be
        // called again on this instance.
        super.onNewIntent( intent );

        // Only remember the last intent used
        setIntent( intent );
        final Bundle extras = this.getIntent().getExtras();

        if(extras != null)
        {
            mShouldExit = extras.getBoolean(ActivityHelper.Keys.EXIT_GAME);

            Log.i(TAG, "mShouldExit=" + mShouldExit);

            mForceExit = extras.getBoolean(ActivityHelper.Keys.FORCE_EXIT_GAME);
            Log.i(TAG, "forceExit=" + mForceExit);

            if(mShouldExit && mCoreFragment != null)
            {
                mCoreFragment.shutdownEmulator();
                finish();
            }
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Log.i(TAG, "onCreate");
        super.onCreate(savedInstanceState);
        if(savedInstanceState!=null){retro64ProjectionPending=savedInstanceState.getBoolean("retro64_capture_pending",false);retro64CaptureMode=savedInstanceState.getInt("retro64_capture_mode",0);}
        super.setTheme( androidx.appcompat.R.style.Theme_AppCompat_NoActionBar );

        mAppData = new AppData( this );

        // Initialize the objects and data files interfacing to the emulator core
        final FragmentManager fm = this.getSupportFragmentManager();
        mCoreFragment = (CoreFragment) fm.findFragmentByTag(STATE_CORE_FRAGMENT);

        if(mCoreFragment == null)
        {
            mCoreFragment = new CoreFragment();
            fm.beginTransaction().add(mCoreFragment, STATE_CORE_FRAGMENT).commit();
        }

        mCoreFragment.setCoreEventListener(this);

        // Get the intent data
        final Bundle extras = this.getIntent().getExtras();
        if( extras == null )
        {
            finish();
            return;
        }

        mShouldExit = extras.getBoolean(ActivityHelper.Keys.EXIT_GAME);
        Log.i(TAG, "mShouldExit=" + mShouldExit);

        mForceExit = extras.getBoolean(ActivityHelper.Keys.FORCE_EXIT_GAME);
        Log.i(TAG, "forceExit=" + mForceExit);

        mRomPath = extras.getString( ActivityHelper.Keys.ROM_PATH );
        mZipPath = extras.getString( ActivityHelper.Keys.ZIP_PATH );
        mRomMd5 = extras.getString( ActivityHelper.Keys.ROM_MD5 );
        mRomCrc = extras.getString( ActivityHelper.Keys.ROM_CRC );
        mRomHeaderName = extras.getString( ActivityHelper.Keys.ROM_HEADER_NAME );
        mRomCountryCode = extras.getByte( ActivityHelper.Keys.ROM_COUNTRY_CODE );
        mRomArtPath = extras.getString( ActivityHelper.Keys.ROM_ART_PATH );
        mRomGoodName = extras.getString( ActivityHelper.Keys.ROM_GOOD_NAME );
        mRomDisplayName = extras.getString( ActivityHelper.Keys.ROM_DISPLAY_NAME );
        mDoRestart = extras.getBoolean( ActivityHelper.Keys.DO_RESTART, false );
        mIsNetplayEnabled = !paulscode.android.mupen64plusae.BuildConfig.RETRO64_PLAY_DISTRIBUTION && extras.getBoolean( ActivityHelper.Keys.NETPLAY_ENABLED, false );
        mIsNetplayServer = !paulscode.android.mupen64plusae.BuildConfig.RETRO64_PLAY_DISTRIBUTION && extras.getBoolean( ActivityHelper.Keys.NETPLAY_SERVER, false );

        if( TextUtils.isEmpty( mRomPath ) || TextUtils.isEmpty( mRomMd5 ) )
            finish();

        // Get app data and user preferences
        mGlobalPrefs = new GlobalPrefs( this, mAppData );

        //Allow volume keys to control media volume if they are not mapped

        if (!mGlobalPrefs.volKeysMappable)
        {
            this.setVolumeControlStream(AudioManager.STREAM_MUSIC);
        }

        retro64Recovery=paulscode.android.mupen64plusae.retro.AdaptiveTuner.recovering(this,mRomMd5);
        mGamePrefs = new GamePrefs( this, mRomMd5, mRomCrc, mRomHeaderName, mRomGoodName,
            CountryCode.getCountryCode(mRomCountryCode).toString(), mAppData, mGlobalPrefs );
        retro64Recovery=retro64Recovery&&mGamePrefs.retro64AdaptiveActive&&!mIsNetplayEnabled;
        if(savedInstanceState==null&&mGamePrefs.retro64AdaptiveActive&&!mIsNetplayEnabled)paulscode.android.mupen64plusae.retro.AdaptiveTuner.begin(this,mRomMd5);

        final Window window = this.getWindow();

        // Enable full-screen mode
        DisplayWrapper.setFullScreen(this);
        window.setFlags(LayoutParams.FLAG_LAYOUT_IN_SCREEN, LayoutParams.FLAG_LAYOUT_IN_SCREEN);

        // Keep screen from going to sleep
        window.setFlags( LayoutParams.FLAG_KEEP_SCREEN_ON, LayoutParams.FLAG_KEEP_SCREEN_ON );

        // Lay out content and get the views
        this.setContentView( R.layout.game_activity);

        mGameSurface = this.findViewById(R.id.shaderSurface);

        mOverlay = findViewById(R.id.gameOverlay);
        mFpsOverlay = findViewById(R.id.fpsOverlay);
        mDrawerLayout = findViewById(R.id.drawerLayout);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(mDrawerLayout,(root,insets)->{
            androidx.core.graphics.Insets bars=insets.getInsetsIgnoringVisibility(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() |
                androidx.core.view.WindowInsetsCompat.Type.displayCutout());
            View content=((android.view.ViewGroup)root).getChildAt(0);
            content.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return insets;
        });
        androidx.core.view.ViewCompat.requestApplyInsets(mDrawerLayout);
        mGameSidebar = findViewById(R.id.gameSidebar);
        retro64GameTools();

        // Container for leaderboard tracker overlays — bottom-right corner
        mTrackerContainer = new LinearLayout(this);
        mTrackerContainer.setOrientation(LinearLayout.VERTICAL);
        float dp = getResources().getDisplayMetrics().density;
        int margin = (int)(8 * dp);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, margin, margin);
        mTrackerContainer.setLayoutParams(lp);
        ((FrameLayout) mDrawerLayout.getChildAt(0)).addView(mTrackerContainer);

        // Challenge indicator container — top-right
        mChallengeContainer = new LinearLayout(this);
        mChallengeContainer.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        clp.setMargins(0, margin, margin, 0);
        mChallengeContainer.setLayoutParams(clp);
        ((FrameLayout) mDrawerLayout.getChildAt(0)).addView(mChallengeContainer);

        // Progress indicator — bottom-right, horizontal: [icon] [progress numbers], hidden until needed
        int iconSize = (int)(40 * dp);
        mProgressContainer = new LinearLayout(this);
        mProgressContainer.setOrientation(LinearLayout.HORIZONTAL);
        mProgressContainer.setBackgroundColor(0xCC000000);
        mProgressContainer.setPadding(margin / 2, margin / 2, margin / 2, margin / 2);
        mProgressContainer.setVisibility(View.GONE);

        mProgressIcon = new ImageView(this);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.setMargins(0, 0, margin / 2, 0);
        mProgressIcon.setLayoutParams(iconLp);
        mProgressIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mProgressContainer.addView(mProgressIcon);

        mProgressText = new TextView(this);
        mProgressText.setTextColor(Color.WHITE);
        mProgressText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        mProgressText.setTypeface(android.graphics.Typeface.MONOSPACE);
        mProgressContainer.addView(mProgressText);

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        plp.setMargins(0, 0, margin, margin);
        mProgressContainer.setLayoutParams(plp);
        ((FrameLayout) mDrawerLayout.getChildAt(0)).addView(mProgressContainer);



        // Don't darken the game screen when the drawer is open
        mDrawerLayout.setScrimColor(0x0);

        if(mGlobalPrefs.inGameMenuIsSwipGesture)
        {
            mDrawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);
        }
        else
        {
            mDrawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        }

        mDrawerLayout.setBackgroundColor(0xFF000000);

        if (!TextUtils.isEmpty(mRomArtPath) && new File(mRomArtPath).exists() && FileUtil.isFileImage(new File(mRomArtPath)))
            mGameSidebar.setImage(new BitmapDrawable(this.getResources(), mRomArtPath));

        mGameSidebar.setTitle(mRomDisplayName);

        // Handle events from the side bar
        mGameSidebar.setActionHandler(this, R.menu.game_drawer);
        if (paulscode.android.mupen64plusae.BuildConfig.RETRO64_PLAY_DISTRIBUTION) {
            mGameSidebar.getMenu().removeItem(R.id.menuItem_achievements);
            mGameSidebar.reload();
        }

        mDisplayResolutionData = new DisplayResolutionData(mGlobalPrefs, this, mDrawerLayout, mGamePrefs.displayScaling);

        // Set parameters for shader view
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) mGameSurface.getLayoutParams();
        params.width = Math.round ( mDisplayResolutionData.getSurfaceResolutionWidth() * ( mGamePrefs.videoSurfaceZoom / 100.f ) );
        params.height = Math.round ( mDisplayResolutionData.getSurfaceResolutionHeight() * ( mGamePrefs.videoSurfaceZoom / 100.f ) );
        params.gravity = Gravity.CENTER_HORIZONTAL;

        if(getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT )
        {
            params.gravity |= Gravity.TOP;
        }
        else
        {
            // We need to be center vertical for center vertical in case the screen height in landscape
            // is less than the game render height
            params.gravity |= Gravity.CENTER_VERTICAL;
        }
        retro64FitSurface(params);
        mGameSurface.setLayoutParams( params );

        mGameSurface.getHolder().setFixedSize(mDisplayResolutionData.getResolutionWidth(mGamePrefs.verticalRenderResolution)*mGlobalPrefs.shaderScaleFactor,
                mDisplayResolutionData.getResolutionHeight(mGamePrefs.verticalRenderResolution)*mGlobalPrefs.shaderScaleFactor);

        mDrawerLayout.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int oldWidth = oldRight - oldLeft;
            int oldHeight = oldBottom - oldTop;
            if( v.getWidth() != oldWidth || v.getHeight() != oldHeight )
            {
                DisplayResolutionData resolutionData = new DisplayResolutionData(mGlobalPrefs, this, mDrawerLayout, mGamePrefs.displayScaling);
                FrameLayout.LayoutParams newParams = (FrameLayout.LayoutParams) mGameSurface.getLayoutParams();
                newParams.width = Math.round ( resolutionData.getSurfaceResolutionWidth() * ( mGamePrefs.videoSurfaceZoom / 100.f ) );
                newParams.height = Math.round ( resolutionData.getSurfaceResolutionHeight() * ( mGamePrefs.videoSurfaceZoom / 100.f ) );
                newParams.gravity = Gravity.CENTER_HORIZONTAL | (v.getHeight() >= v.getWidth() ? Gravity.TOP : Gravity.CENTER_VERTICAL);
                retro64FitSurface(newParams);
                mGameSurface.setLayoutParams( newParams );
            }
        });

        mGameSurface.setSelectedShader(mGlobalPrefs.getShaderPasses());
        mGameSurface.setShaderScaleFactor(mGlobalPrefs.shaderScaleFactor);

        ReloadAllMenus();

        if (savedInstanceState == null)
        {
            // Show the drawer at the start and have it hide itself
            // automatically
            mDrawerLayout.openDrawer(GravityCompat.START);
        }
        else
        {
            mDrawerOpenState = savedInstanceState.getBoolean(STATE_DRAWER_OPEN);
            currentFps = savedInstanceState.getInt(STATE_CURRENT_FPS);
        }

        mDrawerLayout.addDrawerListener(new DrawerLayout.DrawerListener(){

            @Override
            public void onDrawerClosed(@NonNull View arg0)
            {
                if (mCoreFragment != null) {
                    mCoreFragment.resumeEmulator();
                }

                mDrawerOpenState = false;
            }

            @Override
            public void onDrawerOpened(@NonNull View arg0)
            {
                if(mCoreFragment != null)
                {
                    mCoreFragment.pauseEmulator();
                }
                ReloadAllMenus();
                mDrawerOpenState = true;
            }

            @Override
            public void onDrawerSlide(@NonNull View arg0, float arg1)
            {

            }

            @Override
            public void onDrawerStateChanged(int newState)
            {

            }

        });

        // Initialize the screen elements
        if( mGamePrefs.isTouchscreenEnabled )
        {
            // The touch map and overlay are needed to display frame rate and/or controls
            mTouchscreenMap = new VisibleTouchMap( this.getResources() );
            retro64DefaultPortraitControls();
            retro64LoadControlPositions();
            mTouchscreenMap.load( mGlobalPrefs.isCustomTouchscreenSkin ? null : this,
                    mGlobalPrefs.touchscreenSkinPath, mGamePrefs.touchscreenProfile,
                    mGlobalPrefs.isTouchscreenAnimated, mGlobalPrefs.touchscreenScale, mGlobalPrefs.touchscreenTransparency );

            mOverlay.initialize(mTouchscreenMap, !mGamePrefs.isTouchscreenHidden,
                    mGamePrefs.isAnalogHiddenWhenSensor, mGlobalPrefs.isTouchscreenAnimated);
        }

        if (mGlobalPrefs.isFpsEnabled) {
            mFpsOverlay.load(mGlobalPrefs.isCustomTouchscreenSkin ? null : this, getResources(), mGlobalPrefs.touchscreenSkinPath, mGlobalPrefs.fpsXPosition,
                    mGlobalPrefs.fpsYPosition, mGlobalPrefs.touchscreenScale);
            mFpsOverlay.onFpsChanged(currentFps);
        }

        // Initialize user interface devices
        initControllers(mOverlay);

        // Override the peripheral controllers' key provider, to add some extra
        // functionality
        mOverlay.setOnKeyListener(this);
        mOverlay.requestFocus();

        // Check periodically for touch input to determine if we should
        // hide the controls
        mHandler = new Handler(Looper.getMainLooper());
        mLastTouchTime = System.currentTimeMillis() / 1000L;

        if(mGlobalPrefs.touchscreenAutoHideEnabled)
            mHandler.postDelayed(mPeriodicChecker, 500);

        mDrawerLayout.setOnHoverListener((v, event) -> {
            if (mDrawerLayout.isDrawerOpen(GravityCompat.START)) {
                mHandler.postDelayed(() -> v.setPointerIcon(PointerIcon.getSystemIcon(GameActivity.this, PointerIcon.TYPE_ARROW)), 100);
            } else {
                mHandler.postDelayed(() -> v.setPointerIcon(PointerIcon.getSystemIcon(GameActivity.this, PointerIcon.TYPE_NULL)), 100);
            }
            return false;
        });

        hideSystemBars();

        mNetplayClientDialog = (NetplayClientSetupDialog) fm.findFragmentByTag(STATE_NETPLAY_CLIENT_DIALOG);
        mNetplayServerDialog = (NetplayServerSetupDialog) fm.findFragmentByTag(STATE_NETPLAY_SERVER_DIALOG);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if(retro64EditingControls){retro64FinishControlEdit(false);return;}
                KeyEvent event = new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK);
                event.setSource(InputDevice.SOURCE_KEYBOARD);
                onKey(mOverlay, KeyEvent.KEYCODE_BACK, event);
            }
        });
    }

    @Override
    public void onFpsChanged(int newValue)
    {
        if(newValue>0)retro64LastFrame=android.os.SystemClock.elapsedRealtime();
        if(mGamePrefs!=null&&mGamePrefs.retro64AdaptiveActive&&!mIsNetplayEnabled){
            if(!retro64StartupConfirmed&&newValue>0){
                retro64GoodStartupFrames++;retro64StartupProgress(Math.min(100,70+10*retro64GoodStartupFrames),"Validando primeiros quadros",retro64GoodStartupFrames>=3);
                if(retro64GoodStartupFrames>=3){
                retro64StartupConfirmed=true;paulscode.android.mupen64plusae.retro.AdaptiveTuner.ready(this,mRomMd5);
                }
            }
            long now=android.os.SystemClock.elapsedRealtime();
            if(retro64Foreground&&newValue>0&&newValue<18){
                if(++retro64LowFpsSamples>=5){paulscode.android.mupen64plusae.retro.AdaptiveTuner.observe(this,mRomMd5,mGamePrefs.verticalRenderResolution,newValue);retro64LowFpsSamples=0;}
            }else retro64LowFpsSamples=0;
            if(retro64Foreground&&newValue>0&&now-retro64LastThermalCheck>=10000){
                retro64LastThermalCheck=now;
                if(newValue>=18)paulscode.android.mupen64plusae.retro.AdaptiveTuner.observe(this,mRomMd5,mGamePrefs.verticalRenderResolution,newValue);
            }
            if(retro64Foreground&&newValue>=27&&!retro64EditingControls&&!retro64TrialScheduled){
                if(retro64StableSince==0)retro64StableSince=now;
                else if(now-retro64StableSince>=120000){retro64TrialScheduled=true;paulscode.android.mupen64plusae.retro.AdaptiveTuner.considerStable(this,mRomMd5,mGamePrefs.verticalRenderResolution);}
            }else retro64StableSince=0;
        }
        if(mGlobalPrefs.isFpsEnabled && mFpsOverlay != null && mCoreFragment != null)
        {
            float shaderFps = mGameSurface.getFps();

            int fps;
            if ( mCoreFragment.getCurrentSpeed() == CoreFragment.BASELINE_SPEED) {
                fps = Math.min((int)shaderFps, newValue);
            } else {
                fps = newValue;
            }

            if (fps > 0) {
                if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&BuildConfig.DEBUG&&!retro64FrameLogged){retro64FrameLogged=true;Log.i("Retro64ClosedQA","native frames confirmed");}
                mFpsOverlay.onFpsChanged(fps);
                currentFps = fps;
            }
        }
    }

    @Override
    public void onStart()
    {
        super.onStart();
        Log.i(TAG, "onStart");

        final FragmentManager fm = this.getSupportFragmentManager();

        if (mIsNetplayEnabled && mIsNetplayServer) {
            mNetplayFragment = (NetplayFragment) fm.findFragmentByTag(STATE_NETPLAY_FRAGMENT);

            if(mNetplayFragment == null)
            {
                mNetplayFragment = new NetplayFragment();
                fm.beginTransaction().add(mNetplayFragment, STATE_NETPLAY_FRAGMENT).commit();
            }
        }

        if(mCoreFragment != null)
        {
            if (!mCoreFragment.IsInProgress()) {
                mCoreFragment.startCore(mGlobalPrefs, mGamePrefs, mRomGoodName, mRomDisplayName, mRomPath, mZipPath,
                        mRomMd5, mRomCrc, mRomHeaderName, mRomCountryCode, mRomArtPath, mDoRestart,
                        mDisplayResolutionData.getResolutionWidth(mGamePrefs.verticalRenderResolution),
                        mDisplayResolutionData.getResolutionHeight(mGamePrefs.verticalRenderResolution),
                        mIsNetplayEnabled);
            }

            // Try running now in case the core service has already started
            // If it hasn't started running yet, then check again when the core service connection happens
            // in onCoreServiceStarted
            tryRunning();
        }

        mGameSurface.startGlContext();
    }

    @Override
    public void onResume()
    {
        super.onResume();retro64ClosedStopped=false;retro64CloseClock.removeCallbacks(retro64CloseWhenBackground);retro64Foreground=true;retro64StableSince=0;retro64CheckpointAt=android.os.SystemClock.elapsedRealtime();
        if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&mCoreFragment!=null&&!mCoreFragment.isShuttingDown()){
            retro64ClosedClosing=false;mCoreFragment.cancelClosedBackground();
        }
        retro64GameAds();
        paulscode.android.mupen64plusae.retro.PremiumClient.watch(this,this::retro64GameAds);
        Log.i(TAG, "onResume");
        RetroAchievementsManager.setGameLoadListener(this);

        if (mSensorController != null) {
            mSensorController.onResume();
        }

        // Set the sidebar opacity
        mGameSidebar.setBackground(new DrawerDrawable(mGlobalPrefs.displayActionBarTransparency));

        if(mDrawerOpenState)
        {
            if(mCoreFragment != null)
            {
                mCoreFragment.pauseEmulator();
            }

            mDrawerLayout.openDrawer(GravityCompat.START);
            //mGameSidebar.requestFocus();
            mDrawerLayout.requestFocus();
            ReloadAllMenus();
        }
    }

    @Override
    public void onPause() {
        retro64Foreground=false;retro64WasActive=false;retro64PreviousTick=0;
        paulscode.android.mupen64plusae.retro.PremiumClient.unwatch(this);
        if(retro64GameHouse!=null){retro64GameHouse.stop();retro64GameHouse=null;}
        if(retro64EditingControls)retro64FinishControlEdit(false,false);
        super.onPause();
        Log.i(TAG, "onPause");
        RetroAchievementsManager.setGameLoadListener(null);
        if (mTrackerContainer != null) {
            mTrackerContainer.removeAllViews();
            mLeaderboardTrackers.clear();
        }
        if (mChallengeContainer != null) {
            mChallengeContainer.removeAllViews();
            mChallengeViews.clear();
        }
        if (mProgressContainer != null) {
            mProgressContainer.setVisibility(View.GONE);
        }
    }

    @Override
    public void onSaveInstanceState( Bundle savedInstanceState )
    {
        savedInstanceState.putBoolean("retro64_capture_pending",retro64ProjectionPending);
        savedInstanceState.putInt("retro64_capture_mode",retro64CaptureMode);
        savedInstanceState.putBoolean(STATE_DRAWER_OPEN, mDrawerOpenState);
        savedInstanceState.putInt(STATE_CURRENT_FPS, currentFps);

        super.onSaveInstanceState( savedInstanceState );
    }

    @Override
    public void onStop()
    {
        retro64StopBluetooth();
        super.onStop();

        Log.i( TAG, "onStop" );

        //Don't pause emulation when rotating the screen or the core fragment has been set to null
        //on a shutdown
        if(!this.isChangingConfigurations() && mCoreFragment != null)
        {
            if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE){
                // System recording consent is temporary; never queue an autosave then pause.
                if(retro64ProjectionPending)mCoreFragment.pauseEmulator();
                else mCoreFragment.quiesceClosedBackground();
            }else{
                if(mGlobalPrefs.maxAutoSaves != 0 && !mIsNetplayEnabled)mCoreFragment.autoSaveState(false);
                mCoreFragment.pauseEmulator();
            }
        }

        if (mSensorController != null) {
            mSensorController.onPause();
        }

        mGameSurface.stopGlContext();
        if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&!isChangingConfigurations()){
            retro64ClosedStopped=true;retro64ScheduleClosedStop();
        }
    }

    //This is only called once when fragment is destroyed due to rataining the state
    @Override
    public void onDestroy()
    {
        paulscode.android.mupen64plusae.retro.PremiumClient.unwatch(this);
        retro64StopBluetooth();
        retro64CaptureClock.removeCallbacksAndMessages(null);if(retro64GameHouse!=null)retro64GameHouse.stop();
        if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&!isChangingConfigurations()){
            retro64ProjectionPending=false;retro64ClosedStopped=true;retro64ScheduleClosedStop();
        }
        Log.i( TAG, "onDestroy" );

        super.onDestroy();

        // This apparently can happen on rare occasion, not sure how, so protect against it
        if(mHandler != null)
        {
            mHandler.removeCallbacks(mPeriodicChecker);
        }

        if (mOverlay != null) {
            mOverlay.onDestroy();
        }
    }

    @Override
    public void onWindowFocusChanged( boolean hasFocus )
    {
        // Only try to run; don't try to pause. User may just be touching the in-game menu.
        Log.i( TAG, "onWindowFocusChanged: " + hasFocus );
        if( hasFocus )
        {
            hideSystemBars();
        }
    }

    @Override
    public void onPromptDialogClosed(int id, int which)
    {
        if(mCoreFragment != null)
        {
            mCoreFragment.onPromptDialogClosed(id, which);
        }
    }

    private void ReloadAllMenus()
    {
        if(mCoreFragment == null) return;

            //Reload currently selected speed setting
        final MenuItem toggleSpeedItem =
            mGameSidebar.getMenu().findItem(R.id.menuItem_toggle_speed);
        toggleSpeedItem.setTitle(this.getString(R.string.menuItem_toggleSpeed, mCoreFragment.getCurrentSpeed()));

        //Reload currently selected slot
        final MenuItem slotItem = mGameSidebar.getMenu().findItem(R.id.menuItem_set_slot);
        slotItem.setTitle(this.getString(R.string.menuItem_setSlot, mCoreFragment.getSlot()));

        final int resId = mCoreFragment.getFramelimiter() ?
            R.string.menuItem_enableFramelimiter :
            R.string.menuItem_disableFramelimiter;

        //Reload the menu with the new frame limiter setting
        final MenuItem frameLimiterItem =
            mGameSidebar.getMenu().findItem(R.id.menuItem_disable_frame_limiter);
        frameLimiterItem.setTitle(this.getString(resId));

        //Reload player pak settings
        UpdateControllerMenu(R.id.menuItem_player_one, mGamePrefs.isPlugged[0], 1);
        UpdateControllerMenu(R.id.menuItem_player_two, mGamePrefs.isPlugged[1], 2);
        UpdateControllerMenu(R.id.menuItem_player_three, mGamePrefs.isPlugged[2], 3);
        UpdateControllerMenu(R.id.menuItem_player_four, mGamePrefs.isPlugged[3], 4);

        mGameSidebar.reload();
    }

    private void UpdateControllerMenu(int menuItemId, boolean isPlugged, int playerNumber)
    {
        final MenuItem pakGroupItem = mGameSidebar.getMenu().findItem(R.id.menuItem_paks);

        if(mGameSidebar.getMenu().findItem(menuItemId) != null)
        {
            if(!isPlugged)
            {
                pakGroupItem.getSubMenu().removeItem(menuItemId);
            }
            else
            {
                final MenuItem playerItem = mGameSidebar.getMenu().findItem(menuItemId);
                playerItem.setTitleCondensed(this.getString(mGamePrefs.getPakType(playerNumber).getResourceString()));
            }
        }
    }

    @Override
    public void onPromptFinished()
    {
        if(mCoreFragment == null) return;

        //In here we only reload things that are updated through prompts

        //reload menu item with new slot
        final MenuItem slotItem = mGameSidebar.getMenu().findItem(R.id.menuItem_set_slot);
        slotItem.setTitle(this.getString(R.string.menuItem_setSlot, mCoreFragment.getSlot()));

        //Reload the menu with the new speed
        final MenuItem toggleSpeedItem =
            mGameSidebar.getMenu().findItem(R.id.menuItem_toggle_speed);
        toggleSpeedItem.setTitle(this.getString(R.string.menuItem_toggleSpeed, mCoreFragment.getCurrentSpeed()));

        mGameSidebar.reload();

        mGamePrefs.putCurrentSlot(mCoreFragment.getSlot());
    }

    @Override
    public void onSaveLoad()
    {
        if( mDrawerLayout.isDrawerOpen( GravityCompat.START ) )
        {
            mDrawerLayout.closeDrawer( GravityCompat.START );
            mOverlay.requestFocus();
        }
    }

    @Override
    public void onExitFinished()
    {
        boolean capture=paulscode.android.mupen64plusae.retro.GameCaptureService.started>0||paulscode.android.mupen64plusae.retro.AudioCaptureService.started>0;
        if(!BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&paulscode.android.mupen64plusae.retro.AdBreakPolicy.mayOffer(retro64ActiveMs,true,capture,paulscode.android.mupen64plusae.retro.PremiumClient.active(this),paulscode.android.mupen64plusae.retro.PrivacyGate.canRequestGoogleAds(this)))
            paulscode.android.mupen64plusae.retro.AdBreakLedger.offer(this);
        retro64ActiveMs=0;
        finish();
    }

    @Override
    public void onBindService()
    {
        if(mCoreFragment.isShuttingDown())
        {
            Log.i(TAG, "Shutting down because previous instance hasn't finished");

            runOnUiThread(() -> Notifier.showToast( getApplicationContext(), R.string.toast_not_done_shutting_down ));

            finishActivity();
        }
    }

    @Override
    public void onGameSidebarAction(MenuItem menuItem)
    {
        if(mCoreFragment == null) return;

        if (menuItem.getTitle() != null) {
            Log.i(TAG, "User selected: " + menuItem.getTitle().toString());
        }

        if(menuItem.getItemId()==R.id.retro64BluetoothHost){retro64ChooseBluetooth();}
        else if(menuItem.getItemId()==R.id.retro64BluetoothStop){retro64StopBluetooth();android.widget.Toast.makeText(this,"Controle desconectado",0).show();}
        else if (menuItem.getItemId() ==  R.id.menuItem_exit) {
            mCoreFragment.exit();
        } else if (menuItem.getItemId() ==  R.id.menuItem_toggle_speed) {
            mCoreFragment.toggleSpeed();

            //Reload the menu with the new speed
            final MenuItem toggleSpeedItem =
                    mGameSidebar.getMenu().findItem(R.id.menuItem_toggle_speed);
            toggleSpeedItem.setTitle(this.getString(R.string.menuItem_toggleSpeed, mCoreFragment.getCurrentSpeed()));
            mGameSidebar.reload();
        } else if (menuItem.getItemId() ==  R.id.menuItem_set_speed ) {
            mCoreFragment.setCustomSpeedFromPrompt();
        } else if (menuItem.getItemId() ==  R.id.menuItem_screenshot) {
            mGameSurface.takeScreenshot(mGlobalPrefs.screenshotsDir, mRomGoodName);
        } else if (menuItem.getItemId() ==  R.id.menuItem_set_slot) {
            mCoreFragment.setSlotFromPrompt();
        } else if (menuItem.getItemId() ==  R.id.menuItem_slot_load) {
            mCoreFragment.loadSlot();
        } else if (menuItem.getItemId() ==  R.id.menuItem_slot_save) {
            mCoreFragment.saveSlot();

            if( mDrawerLayout.isDrawerOpen( GravityCompat.START ) )
            {
                mDrawerLayout.closeDrawer( GravityCompat.START );
                mOverlay.requestFocus();
            }
        } else if (menuItem.getItemId() ==  R.id.menuItem_file_load) {
            mCoreFragment.loadFileFromPrompt();
        } else if (menuItem.getItemId() ==  R.id.menuItem_file_save) {
            mCoreFragment.saveFileFromPrompt();
        } else if (menuItem.getItemId() ==  R.id.menuItem_file_load_auto_save) {
            mCoreFragment.loadAutoSaveFromPrompt();
        } else if (menuItem.getItemId() ==  R.id.menuItem_disable_frame_limiter) {
            mCoreFragment.toggleFramelimiter();

            final int resId = mCoreFragment.getFramelimiter() ?
                R.string.menuItem_enableFramelimiter :
                R.string.menuItem_disableFramelimiter;

            //Reload the menu with the new speed
            final MenuItem frameLimiterItem =
                mGameSidebar.getMenu().findItem(R.id.menuItem_disable_frame_limiter);
            frameLimiterItem.setTitle(this.getString(resId));
            mGameSidebar.reload();
        } else if (menuItem.getItemId() ==  R.id.menuItem_player_one) {
            setPakTypeFromPrompt(1);
        } else if (menuItem.getItemId() ==  R.id.menuItem_player_two) {
            setPakTypeFromPrompt(2);
        } else if (menuItem.getItemId() ==  R.id.menuItem_player_three) {
            setPakTypeFromPrompt(3);
        } else if (menuItem.getItemId() ==  R.id.menuItem_player_four) {
            setPakTypeFromPrompt(4);
        } else if (menuItem.getItemId() ==  R.id.menuItem_setIme) {
            final InputMethodManager imeManager = (InputMethodManager)
                this.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imeManager != null)
                imeManager.showInputMethodPicker();
        } else if (menuItem.getItemId() ==  R.id.menuItem_reset) {
            mCoreFragment.restart();
        } else if (menuItem.getItemId() == R.id.menuItem_achievements) {
            showAchievementsDialog();
        }
    }

    private static final class AchievementItem {
        final String title, description, badgeUrl;
        final int points;
        final boolean unlocked;
        AchievementItem(String t, String d, int p, String b, boolean u) {
            title = t; description = d; points = p; badgeUrl = b; unlocked = u;
        }
    }

    private void refreshAchievementsDialog() {
        if (mAchievementsAdapter == null || mAchievementItems == null || mAchievementsDialog == null) return;
        String json = RetroAchievementsManager.getAchievementsJson();
        try {
            JSONArray arr = new JSONArray(json);
            ArrayList<AchievementItem> unlocked = new ArrayList<>();
            ArrayList<AchievementItem> locked   = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                boolean u = o.optInt("u", 0) == 1;
                AchievementItem item = new AchievementItem(
                        o.optString("t", "?"), o.optString("d", ""),
                        o.optInt("p", 0), o.optString("b", ""), u);
                if (u) unlocked.add(item); else locked.add(item);
            }
            mAchievementItems.clear();
            mAchievementItems.addAll(unlocked);
            mAchievementItems.addAll(locked);
            mAchievementsAdapter.notifyDataSetChanged();
            String gameTitle = mRomGoodName != null ? mRomGoodName : "";
            mAchievementsDialog.setTitle(getString(R.string.ra_achievements_title,
                    gameTitle, unlocked.size(), mAchievementItems.size()));
        } catch (Exception e) {
            Log.e(TAG, "Failed to refresh achievements JSON", e);
        }
    }

    private void showAchievementsDialog() {
        String json = RetroAchievementsManager.getAchievementsJson();
        try {
            JSONArray arr = new JSONArray(json);
            if (arr.length() == 0) {
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle(R.string.menuItem_achievements)
                        .setMessage(R.string.ra_achievements_not_loaded)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
                return;
            }

            ArrayList<AchievementItem> unlocked = new ArrayList<>();
            ArrayList<AchievementItem> locked   = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                boolean u = o.optInt("u", 0) == 1;
                AchievementItem item = new AchievementItem(
                        o.optString("t", "?"),
                        o.optString("d", ""),
                        o.optInt("p", 0),
                        o.optString("b", ""),
                        u);
                if (u) unlocked.add(item); else locked.add(item);
            }
            mAchievementItems = new ArrayList<>(unlocked);
            mAchievementItems.addAll(locked);

            String gameTitle  = mRomGoodName != null ? mRomGoodName : "";
            String dialogTitle = getString(R.string.ra_achievements_title,
                    gameTitle, unlocked.size(), mAchievementItems.size());

            float dp      = getResources().getDisplayMetrics().density;
            int iconSize  = (int)(40 * dp);
            int padSmall  = (int)(4 * dp);
            int padMedium = (int)(8 * dp);

            mAchievementsAdapter =
                    new android.widget.ArrayAdapter<AchievementItem>(this, 0, mAchievementItems) {
                @Override
                public View getView(int position, View convertView, android.view.ViewGroup parent) {
                    LinearLayout row;
                    ImageView icon;
                    TextView titleTv, descTv;
                    if (convertView instanceof LinearLayout) {
                        row = (LinearLayout) convertView;
                        icon = (ImageView) row.getTag(R.id.menuItem_achievements);
                        LinearLayout textBlock = (LinearLayout) row.getChildAt(1);
                        titleTv = (TextView) textBlock.getChildAt(0);
                        descTv  = (TextView) textBlock.getChildAt(1);
                    } else {
                        row = new LinearLayout(getContext());
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setPadding(padMedium, padSmall, padMedium, padSmall);

                        icon = new ImageView(getContext());
                        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(iconSize, iconSize);
                        ilp.setMargins(0, 0, padMedium, 0);
                        ilp.gravity = android.view.Gravity.CENTER_VERTICAL;
                        icon.setLayoutParams(ilp);
                        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        row.addView(icon);
                        row.setTag(R.id.menuItem_achievements, icon);

                        LinearLayout textBlock = new LinearLayout(getContext());
                        textBlock.setOrientation(LinearLayout.VERTICAL);
                        textBlock.setLayoutParams(new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT));

                        titleTv = new TextView(getContext());
                        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                        titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
                        textBlock.addView(titleTv);

                        descTv = new TextView(getContext());
                        descTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                        textBlock.addView(descTv);

                        row.addView(textBlock);
                    }

                    AchievementItem item = getItem(position);
                    icon.setImageBitmap(null);
                    icon.setTag(item.badgeUrl);  // URL as tag to discard stale async callbacks
                    icon.setAlpha(item.unlocked ? 1f : 0.5f);
                    titleTv.setText(item.title + " (" + item.points + " pts)");
                    titleTv.setAlpha(item.unlocked ? 1f : 0.6f);
                    descTv.setText(item.description);
                    descTv.setAlpha(item.unlocked ? 0.8f : 0.5f);

                    if (item.badgeUrl != null && !item.badgeUrl.isEmpty()) {
                        String url = item.badgeUrl;
                        loadBitmapAsync(url, bmp -> {
                            if (bmp != null && url.equals(icon.getTag())) icon.setImageBitmap(bmp);
                        });
                    }
                    return row;
                }
            };

            mAchievementsDialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle(dialogTitle)
                    .setAdapter(mAchievementsAdapter, null)
                    .setPositiveButton(android.R.string.ok, null)
                    .setOnDismissListener(d -> {
                        mAchievementsDialog = null;
                        mAchievementsAdapter = null;
                        mAchievementItems = null;
                    })
                    .show();
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse achievements JSON", e);
        }
    }

    @Override
    public void onRaChallengeIndicator(int type, int id, String title, String badgeUrl) {
        if (mChallengeContainer == null) return;
        float dp = getResources().getDisplayMetrics().density;

        if (type == RetroAchievementsManager.CHALLENGE_HIDE) {
            View v = mChallengeViews.get(id);
            if (v != null) {
                mChallengeContainer.removeView(v);
                mChallengeViews.remove(id);
            }
            return;
        }

        // CHALLENGE_SHOW — display the achievement badge icon
        int size = (int)(40 * dp);
        ImageView img = new ImageView(this);
        img.setBackgroundColor(0xAA000000);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setContentDescription(title);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.setMargins(0, (int)(2 * dp), 0, 0);
        img.setLayoutParams(lp);
        mChallengeViews.put(id, img);
        mChallengeContainer.addView(img);

        if (badgeUrl != null && !badgeUrl.isEmpty()) {
            loadBitmapAsync(badgeUrl, bmp -> { if (bmp != null) img.setImageBitmap(bmp); });
        }
    }

    @Override
    public void onRaProgressIndicator(int type, String title, String progress, String badgeUrl) {
        if (mProgressContainer == null) return;

        if (type == RetroAchievementsManager.PROGRESS_HIDE) {
            mProgressContainer.setVisibility(View.GONE);
            return;
        }

        // SHOW or UPDATE — display only the progress numbers (e.g. "0/39"), not the title
        boolean hasProgress = progress != null && !progress.trim().isEmpty();
        if (!hasProgress) return;
        mProgressText.setText(progress);
        mProgressContainer.setVisibility(View.VISIBLE);

        if (badgeUrl != null && !badgeUrl.isEmpty()) {
            loadBitmapAsync(badgeUrl, bmp -> { if (bmp != null) mProgressIcon.setImageBitmap(bmp); });
        }
    }

    @Override
    public void onRaLeaderboardTracker(int type, int id, String display) {
        if (mTrackerContainer == null) return;
        float dp = getResources().getDisplayMetrics().density;
        if (type == RetroAchievementsManager.TRACKER_HIDE) {
            TextView tv = mLeaderboardTrackers.get(id);
            if (tv != null) {
                mTrackerContainer.removeView(tv);
                mLeaderboardTrackers.remove(id);
            }
            return;
        }

        if (type == RetroAchievementsManager.TRACKER_SHOW) {
            TextView tv = new TextView(this);
            tv.setTypeface(android.graphics.Typeface.MONOSPACE);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tv.setBackgroundColor(0xCC000000);
            int pad = (int)(8 * dp);
            tv.setPadding(pad, pad / 2, pad, pad / 2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, (int)(2 * dp), 0, 0);
            tv.setLayoutParams(lp);
            tv.setText(display);
            mLeaderboardTrackers.put(id, tv);
            mTrackerContainer.addView(tv);
        } else { // TRACKER_UPDATE
            TextView tv = mLeaderboardTrackers.get(id);
            if (tv != null) tv.setText(display);
        }
    }

    @Override
    public void onRaGameLoaded(String title, int total, int earned, int unsupported, String gameBadgeUrl) {
        FrameLayout container = (FrameLayout) mDrawerLayout.getChildAt(0);
        if (container == null) return;

        float dp = getResources().getDisplayMetrics().density;
        int pad = (int)(12 * dp);
        int margin = (int)(16 * dp);
        int iconSize = (int)(48 * dp);

        // Horizontal container: [icon] [text block]
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundColor(0xCC000000);
        row.setPadding(pad, pad, pad, pad);

        ImageView icon = new ImageView(this);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.setMargins(0, 0, pad, 0);
        icon.setLayoutParams(iconLp);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        row.addView(icon);

        TextView tv = new TextView(this);
        String text = "RetroAchievements\n" + title + "\n" + earned + "/" + total + " achievements";
        if (unsupported > 0) text += "\n(" + unsupported + " won't trigger)";
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        row.addView(tv);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        lp.setMargins(margin, margin, 0, 0);
        row.setLayoutParams(lp);

        container.addView(row);

        if (gameBadgeUrl != null && !gameBadgeUrl.isEmpty()) {
            loadBitmapAsync(gameBadgeUrl, bmp -> { if (bmp != null) icon.setImageBitmap(bmp); });
        }

        row.postDelayed(() -> row.animate()
                .alpha(0f)
                .setDuration(500)
                .withEndAction(() -> container.removeView(row))
                .start(), 5000);
    }

    @Override
    public void onRaAchievementTriggered(String title, String description, int points, String badgeUrl, boolean unofficial) {
        refreshAchievementsDialog();

        try {
            Uri notifUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            Ringtone ringtone = RingtoneManager.getRingtone(this, notifUri);
            if (ringtone != null) ringtone.play();
        } catch (Exception ignored) {}

        FrameLayout container = (FrameLayout) mDrawerLayout.getChildAt(0);
        if (container == null) return;

        float dp = getResources().getDisplayMetrics().density;
        int pad = (int)(12 * dp);
        int margin = (int)(16 * dp);
        int iconSize = (int)(48 * dp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundColor(0xCC000000);
        row.setPadding(pad, pad, pad, pad);

        ImageView icon = new ImageView(this);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.setMargins(0, 0, pad, 0);
        icon.setLayoutParams(iconLp);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        row.addView(icon);

        TextView tv = new TextView(this);
        String header = unofficial ? "Unofficial Achievement Unlocked!" : "Achievement Unlocked!";
        tv.setText(header + "\n" + title + " (" + points + " pts)\n" + description);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        row.addView(tv);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        lp.setMargins(margin, margin, 0, 0);
        row.setLayoutParams(lp);

        container.addView(row);

        if (badgeUrl != null && !badgeUrl.isEmpty()) {
            loadBitmapAsync(badgeUrl, bmp -> { if (bmp != null) icon.setImageBitmap(bmp); });
        }

        row.postDelayed(() -> row.animate()
                .alpha(0f)
                .setDuration(500)
                .withEndAction(() -> container.removeView(row))
                .start(), 5000);
    }

    @Override
    public void onRaGameCompleted(String title, boolean hardcore, String badgeUrl) {
        FrameLayout container = (FrameLayout) mDrawerLayout.getChildAt(0);
        if (container == null) return;

        float dp = getResources().getDisplayMetrics().density;
        int pad = (int)(12 * dp);
        int margin = (int)(16 * dp);
        int iconSize = (int)(64 * dp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundColor(0xEE000000);
        row.setPadding(pad, pad, pad, pad);

        ImageView icon = new ImageView(this);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.setMargins(0, 0, pad, 0);
        iconLp.gravity = Gravity.CENTER_VERTICAL;
        icon.setLayoutParams(iconLp);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        row.addView(icon);

        LinearLayout textBlock = new LinearLayout(this);
        textBlock.setOrientation(LinearLayout.VERTICAL);

        TextView headerTv = new TextView(this);
        headerTv.setText(hardcore ? "Mastered!" : "Completed!");
        headerTv.setTextColor(0xFFFFD700);
        headerTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        textBlock.addView(headerTv);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
        textBlock.addView(titleTv);

        String username = RetroAchievementsManager.getUsername();
        if (username != null && !username.isEmpty()) {
            TextView userTv = new TextView(this);
            userTv.setText(username);
            userTv.setTextColor(0xFFCCCCCC);
            userTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            textBlock.addView(userTv);
        }

        row.addView(textBlock);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        lp.setMargins(margin, 0, margin, 0);
        row.setLayoutParams(lp);

        container.addView(row);

        if (badgeUrl != null && !badgeUrl.isEmpty()) {
            loadBitmapAsync(badgeUrl, bmp -> { if (bmp != null) icon.setImageBitmap(bmp); });
        }

        row.postDelayed(() -> row.animate()
                .alpha(0f)
                .setDuration(800)
                .withEndAction(() -> container.removeView(row))
                .start(), 6000);
    }

    private void loadBitmapAsync(String url, java.util.function.Consumer<Bitmap> callback) {
        if (paulscode.android.mupen64plusae.BuildConfig.RETRO64_PLAY_DISTRIBUTION || !paulscode.android.mupen64plusae.retro.LegacyNetworkPolicy.raBadgeUrl(url)) return;
        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.setRequestProperty("User-Agent", "mupen64plus-ae/3.0 (Android)");
                if (conn.getResponseCode()!=200) return;
                Bitmap bmp;
                try (java.io.InputStream stream=conn.getInputStream()) { bmp=BitmapFactory.decodeStream(stream); }
                finally { conn.disconnect(); }
                runOnUiThread(() -> callback.accept(bmp));
            } catch (Exception e) {
                Log.w(TAG, "RA badge load failed: " + e.getMessage());
            }
        }, "RA-Badge").start();
    }

    private CharSequence GetPlayerTextFromId(int playerId)
    {
        CharSequence title = null;

        switch(playerId)
        {
        case 1:
            title = this.getString(R.string.menuItem_player_one);
            break;
        case 2:
            title = this.getString(R.string.menuItem_player_two);
            break;
        case 3:
            title = this.getString(R.string.menuItem_player_three);
            break;
        case 4:
            title = this.getString(R.string.menuItem_player_four);
            break;
        }

        return title;
    }

    private MenuItem GetPlayerMenuItemFromId(int playerId)
    {
        MenuItem playerMenuItem = null;

        switch(playerId)
        {
        case 1:
            playerMenuItem = mGameSidebar.getMenu().findItem(R.id.menuItem_player_one);
            break;
        case 2:
            playerMenuItem = mGameSidebar.getMenu().findItem(R.id.menuItem_player_two);
            break;
        case 3:
            playerMenuItem = mGameSidebar.getMenu().findItem(R.id.menuItem_player_three);
            break;
        case 4:
            playerMenuItem = mGameSidebar.getMenu().findItem(R.id.menuItem_player_four);
            break;
        }

        return playerMenuItem;
    }

    public void setPakTypeFromPrompt(final int player)
    {
        //First get the prompt title
        final CharSequence title = GetPlayerTextFromId(player);
        final MenuItem playerMenuItem = GetPlayerMenuItemFromId(player);

        //Generate possible pak types
        final ArrayList<CharSequence> selections = new ArrayList<>();
        final ArrayList<PakType> selectionPakTypes = new ArrayList<>();
        for(final PakType pakType:PakType.values())
        {
            if (pakType.getResourceString() != 0) {
                selections.add(this.getString(pakType.getResourceString()));
                selectionPakTypes.add(pakType);
            }
        }

        Prompt.promptListSelection( this, title, selections,
                (value, which) -> {
                    if( which == DialogInterface.BUTTON_POSITIVE )
                    {
                        mGamePrefs.putPakType(player, selectionPakTypes.get(value));

                        // Set the pak in the core
                        if(mCoreFragment != null)
                        {
                            mCoreFragment.updateControllerConfig(player - 1, true, selectionPakTypes.get(value));
                        }

                        //Update the menu
                        playerMenuItem.setTitleCondensed(GameActivity.this.getString(mGamePrefs.getPakType(player).getResourceString()));
                        mGameSidebar.reload();
                    }
                });
    }

    private void tryRunning()
    {
        if (mCoreFragment.hasServiceStarted()) {
            mGameSurface.setSurfaceTexture(mCoreFragment.getSurfaceTexture());

            if (retro64EditingControls || mDrawerLayout.isDrawerOpen(GravityCompat.START) || mDrawerOpenState) {
                mCoreFragment.pauseEmulator();
            } else {
                mCoreFragment.resumeEmulator();
            }
        }
    }

    @Override
    public void onRestart(boolean shouldRestart)
    {
        if(shouldRestart)
        {
            if(mCoreFragment != null)
            {
                mCoreFragment.restartEmulator();
            }

            if( mDrawerLayout.isDrawerOpen( GravityCompat.START ) )
            {
                mDrawerLayout.closeDrawer( GravityCompat.START );
                mOverlay.requestFocus();
            }
        }
        else if( !mDrawerLayout.isDrawerOpen( GravityCompat.START ) && mCoreFragment != null)
        {
            mCoreFragment.resumeEmulator();
        }
    }

    @Override
    @SuppressWarnings({"deprecation", "RedundantSuppression"})
    public void onCoreServiceStarted()
    {
        Log.i(TAG, "onCoreServiceStarted");
        if(mCoreFragment == null) return;
        retro64ScheduleClosedStop();
        if(retro64StartupConfirmed||!mGamePrefs.retro64AdaptiveActive||mIsNetplayEnabled)retro64StartupProgress(100,"Pronto",true);
        else retro64StartupProgress(70,"Validando primeiros quadros",false);

        Vibrator vibrator;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            VibratorManager manager = (VibratorManager) this.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            vibrator = manager.getDefaultVibrator();
        } else {
            vibrator = (Vibrator) this.getSystemService( Context.VIBRATOR_SERVICE );
        }

        if (vibrator != null) {
            mCoreFragment.registerVibrator(1, vibrator);
        }

        ReloadAllMenus();

        mDrawerLayout.closeDrawer(GravityCompat.START);
        mOverlay.requestFocus();
        mGameSurface.setSurfaceTexture(mCoreFragment.getSurfaceTexture());

        if(mShouldExit)
        {
            mCoreFragment.shutdownEmulator();
            finish();
        }

        if(!mCoreFragment.isShuttingDown()) {
            //This can happen if GameActivity is killed while service is running
            tryRunning();
        }
    }

    @Override
    public void onNetplayReady()
    {
        if (mIsNetplayEnabled) {
            final FragmentManager fm = this.getSupportFragmentManager();

            if (mIsNetplayServer && mNetplayServerDialog == null) {
                mNetplayServerDialog = NetplayServerSetupDialog.newInstance(mRomMd5,
                        mGamePrefs.videoPluginLib.getPluginLib(),
                        mGamePrefs.rspPluginLib.getPluginLib(),
                        mServerPort);

                try {
                    mNetplayServerDialog.show(fm, STATE_NETPLAY_SERVER_DIALOG);
                } catch (IllegalStateException e) {
                    e.printStackTrace();
                }
            }

            if (!mIsNetplayServer && mNetplayClientDialog == null) {
                mNetplayClientDialog = NetplayClientSetupDialog.newInstance(mRomMd5);

                try {
                    mNetplayClientDialog.show(fm, STATE_NETPLAY_CLIENT_DIALOG);
                } catch (IllegalStateException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    @Override
    public void onGameStarted()
    {
        // Set the screen orientation
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
    }

    @Override
    public void onExitRequested(boolean shouldExit)
    {
        Log.i( TAG, "onExitRequested" );
        if(shouldExit)
        {
            shutdownEmulator();
        }
        else if( !mDrawerLayout.isDrawerOpen( GravityCompat.START ) && mCoreFragment != null)
        {
            mCoreFragment.resumeEmulator();
        }
    }

    public void finishActivity(){finishActivity(null);}
    private void finishActivity(String returnTicket)
    {
        retro64StopBluetooth();
        if(mCoreFragment != null)
        {
            mCoreFragment.setCoreEventListener(null);
            mCoreFragment = null;
        }

        Intent returnData=null;
        if(paulscode.android.mupen64plusae.retro.AdBreakLedger.validTicket(returnTicket))returnData=new Intent().putExtra(paulscode.android.mupen64plusae.retro.AdBreakLedger.RETURN_EXTRA,returnTicket);
        setResult(RESULT_OK, returnData);
        finish();
    }

    /**
     * Handle view onKey callbacks
     * @param view If view is NULL then this keycode will not be handled by the key provider. This is to avoid
     *             the situation where user maps the menu key to the menu command.
     * @param keyCode key code
     * @param event key event
     * @return True if handled
     */
    @Override
    public boolean onKey( View view, int keyCode, KeyEvent event )
    {
        if(retro64EditingControls){if(keyCode==KeyEvent.KEYCODE_BACK&&event.getAction()==KeyEvent.ACTION_UP)retro64FinishControlEdit(false);return true;}
        boolean isKeyboard = (event.getSource() & InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD &&
                (event.getSource() & InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK;
        final boolean keyDown = event.getAction() == KeyEvent.ACTION_DOWN;

        boolean handled = false;

        // Attempt to reconnect any disconnected devices if this is not a keyboard, we don't want to automatically
        // map keyboards
        if (!isKeyboard) {
            checkForNewController(AbstractProvider.getHardwareId( event ) );
        }

        boolean isPlayer1 = mGamePrefs.playerMap.testHardware(AbstractProvider.getHardwareId( event ), 1);

        if( !mDrawerLayout.isDrawerOpen( GravityCompat.START ) )
        {
            // If PeripheralControllers exist and handle the event,
            // they return true. Else they return false, signaling
            // Android to handle the event (menu button, vol keys).
            if( mKeyProvider != null && view != null)
            {
                handled = mKeyProvider.onKey(view, keyCode, event);

                //Don't use built in keys in the device to hide the touch controls
                if(handled &&
                        keyCode != KeyEvent.KEYCODE_MENU &&
                        keyCode != KeyEvent.KEYCODE_BACK &&
                        keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
                        keyCode != KeyEvent.KEYCODE_VOLUME_DOWN &&
                        keyCode != KeyEvent.KEYCODE_VOLUME_MUTE &&
                        mGlobalPrefs.touchscreenAutoHideEnabled)
                {
                    mOverlay.onTouchControlsHide();
                }
            }
        }

        //Only player 1 or keyboards can control menus
        handled = handled || (!isPlayer1 && !isKeyboard && !mGlobalPrefs.useRaphnetDevicesIfAvailable);

        if(!handled)
        {
            if( keyDown && keyCode == KeyEvent.KEYCODE_MENU )
            {
                if( mDrawerLayout.isDrawerOpen( GravityCompat.START ) )
                {
                    mDrawerLayout.closeDrawer( GravityCompat.START );
                    mOverlay.requestFocus();
                }
                else {
                    if(mCoreFragment != null)
                    {
                        mCoreFragment.pauseEmulator();
                    }
                    mDrawerLayout.openDrawer(GravityCompat.START);
                    ReloadAllMenus();
                    mDrawerOpenState = true;
                    mGameSidebar.requestFocus();
                    mGameSidebar.smoothScrollToPosition(0);
                }
                return true;
            }
            else if( keyDown && keyCode == KeyEvent.KEYCODE_BACK )
            {
                if( mDrawerLayout.isDrawerOpen( GravityCompat.START ) )
                {
                    mDrawerLayout.closeDrawer( GravityCompat.START );
                    mOverlay.requestFocus();
                }
                else
                {
                    //We are using the slide gesture for the menu, so the back key can be used to exit
                    if(mGlobalPrefs.inGameMenuIsSwipGesture)
                    {
                        if(mCoreFragment != null)
                        {
                            mCoreFragment.exit();
                        }
                    }
                    //Else the back key bring up the in-game menu
                    else
                    {
                        if(mCoreFragment != null)
                        {
                            mCoreFragment.pauseEmulator();
                        }
                        mDrawerLayout.openDrawer( GravityCompat.START );
                        ReloadAllMenus();
                        mDrawerOpenState = true;
                        mGameSidebar.requestFocus();
                        mGameSidebar.smoothScrollToPosition(0);
                    }
                }
                return true;
            }
        }

        return handled;
    }

    @SuppressLint( "InlinedApi" )
    @SuppressWarnings({"deprecation", "RedundantSuppression"})
    private void initControllers( View inputSource )
    {
        // By default, send Player 1 rumbles through phone vibrator
        Vibrator vibrator;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            VibratorManager manager = (VibratorManager) this.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            vibrator = manager.getDefaultVibrator();
        } else {
            vibrator = (Vibrator) this.getSystemService( Context.VIBRATOR_SERVICE );
        }

        // Create the touchscreen controls
        if( mGamePrefs.isTouchscreenEnabled )
        {
            if (!TextUtils.isEmpty(mGamePrefs.sensorAxisX) || !TextUtils.isEmpty(mGamePrefs.sensorAxisY)) {
                // Create the sensor controller
                final SensorManager sensorManager = (SensorManager) this.getSystemService(Context.SENSOR_SERVICE);
                mSensorController = new SensorController(mCoreFragment, sensorManager, mOverlay, mGamePrefs.sensorAxisX,
                        mGamePrefs.sensorSensitivityX, mGamePrefs.sensorAxisY,
                        mGamePrefs.sensorSensitivityY);
                if (mGamePrefs.sensorActivateOnStart) {
                    mSensorController.setSensorEnabled(true);
                    mOverlay.onSensorEnabled(true);
                }
            }

            // Create the touchscreen controller
            mTouchscreenController = new TouchController(mCoreFragment, mTouchscreenMap,
                    mOverlay, vibrator, mGamePrefs.touchscreenAutoHold,
                    mGlobalPrefs.isTouchscreenFeedbackEnabled, mGamePrefs.touchscreenNotAutoHoldables,
                    mSensorController, mGamePrefs.invertTouchXAxis, mGamePrefs.invertTouchYAxis,
                    mGamePrefs.isTouchscreenAnalogRelative );
            inputSource.setOnTouchListener(this);
        }

        // Popup the multi-player dialog if necessary and abort if any players are unassigned
        final RomDatabase romDatabase = RomDatabase.getInstance();

        if(!romDatabase.hasDatabaseFile())
        {
            romDatabase.setDatabaseFile(mAppData.mupen64plus_ini);
        }

        // Create the input providers shared among all peripheral controllers
        mKeyProvider = new KeyProvider( inputSource, ImeFormula.DEFAULT,
                mGlobalPrefs.unmappableKeyCodes );
        mAxisProvider = new AxisProvider(inputSource);

        // Request focus for proper listening
        inputSource.requestFocus();

        // Create the peripheral controls to handle key/stick presses
        for(int index = 0; index < mGamePrefs.isControllerEnabled.length; ++index) {
            isControllerPlugged[index] = mGamePrefs.isPlugged[index];

            if( mGamePrefs.isControllerEnabled[index])
            {
                final ControllerProfile p = mGamePrefs.controllerProfile[index];
                initSingleController(index + 1, p);
            }
        }
    }

    private void initSingleController(int player, ControllerProfile p)
    {
        if(p != null) {
           new PeripheralController( mCoreFragment, mGameSurface, mGlobalPrefs, mRomGoodName,
                   player, mGamePrefs.playerMap, p.getMap(), p.getAutoDeadzone(),
                   p.getDeadzone(), p.getSensitivityX(), p.getSensitivityY(), mGlobalPrefs.holdControllerBottons,
                   mOverlay, this, null, mKeyProvider, mAxisProvider);
            Log.i(TAG, "Player " + player + " controller has been enabled");
        }
    }

    private void hideSystemBars()
    {
        if( mGlobalPrefs.isImmersiveModeEnabled )
        {
            DisplayWrapper.enableImmersiveMode(this);
        }
    }

    private void shutdownEmulator()
    {
        retro64StopBluetooth();
        Log.i( TAG, "shutdownEmulator" );

        if(mCoreFragment != null && mCoreFragment.hasServiceStarted())
        {
            if (mNetplayFragment != null) {
                mNetplayFragment.onFinish();
            }

            if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE){
                // Keep the service-owned close alive while capture drains; never kill mid-file.
                if(retro64ExplicitExitRequested)return;
                retro64ExplicitExitRequested=true;
                final CoreFragment closingCore=mCoreFragment;
                boolean capture=retro64ProjectionPending||paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.busy()
                    ||paulscode.android.mupen64plusae.retro.GameCaptureService.started>0||paulscode.android.mupen64plusae.retro.AudioCaptureService.started>0;
                boolean realSession=closingCore.isRunning()&&retro64LastFrame>0;
                boolean eligible=realSession&&paulscode.android.mupen64plusae.retro.AdBreakPolicy.mayOffer(
                    retro64ActiveMs,true,capture,paulscode.android.mupen64plusae.retro.PremiumClient.active(this),
                    paulscode.android.mupen64plusae.retro.PrivacyGate.canRequestGoogleAds(this));
                final String returnTicket=eligible?paulscode.android.mupen64plusae.retro.AdBreakLedger.newTicket():null;
                if(BuildConfig.DEBUG)Log.i("Retro64ReturnQA","explicit exit active_ms="+retro64ActiveMs+" real="+realSession+" capture="+capture+" eligible="+eligible);
                retro64ActiveMs=0;
                retro64ClosedClosing=true;
                closingCore.quiesceClosedBackground();
                paulscode.android.mupen64plusae.retro.ClosedCaptureDrain.drainThen(()->closingCore.requestClosedExit(true,returnTicket));
                finishActivity(returnTicket);return;
            }

            //Generate auto save file
            if(mGlobalPrefs.maxAutoSaves != 0 && !mIsNetplayEnabled)
            {
                mCoreFragment.autoSaveState(true);
            }
            else
            {
                mCoreFragment.shutdownEmulator();
            }
        }

        finishActivity();
    }

    //Checks a few things every 500ms
    Runnable mPeriodicChecker = new Runnable() {
        @Override
        public void run() {

            long elapsed=android.os.SystemClock.elapsedRealtime();
            if(retro64BluetoothHost!=null&&(retro64BluetoothHost.disconnectedOrStale(elapsed)||(!retro64BluetoothConnected&&elapsed-retro64BluetoothStarted>120000))){
                retro64StopBluetooth();android.widget.Toast.makeText(GameActivity.this,"Controle Bluetooth sem resposta",0).show();
            }
            if(retro64Foreground&&!retro64EditingControls&&!mIsNetplayEnabled&&mGlobalPrefs.maxAutoSaves>0&&mCoreFragment!=null&&mCoreFragment.hasServiceStarted()&&retro64LastFrame>0&&elapsed-retro64LastFrame<10000&&!mDrawerLayout.isDrawerOpen(GravityCompat.START)&&elapsed-retro64CheckpointAt>=120000){
                retro64CheckpointAt=elapsed;mCoreFragment.autoSaveState(false);
            }
            //Check for touchscreen activity
            long seconds = System.currentTimeMillis() / 1000L;

            if(!retro64EditingControls && mGlobalPrefs.touchscreenAutoHideEnabled && seconds - mLastTouchTime > mGlobalPrefs.touchscreenAutoHideSeconds)
            {
                mOverlay.onTouchControlsHide();
            }

            if (mCoreFragment != null && !mGamePrefs.isControllerShared) {

                int startIndex = mGamePrefs.isTouchscreenEnabled || mGamePrefs.playerMap.getNumberOfMappedPlayers() == 0 ? 1 : 0;
                //Check if any controllers have changed state, except for controller 1
                for (int index = startIndex; index < mGamePrefs.controllerProfile.length; ++index) {
                    if(index==1&&retro64BluetoothConnected)continue;
                    if (!mGamePrefs.playerMap.isPlayerAvailable(index+1) && isControllerPlugged[index]) {

                        if (!mGlobalPrefs.allEmulatedControllersPlugged) {
                            mCoreFragment.updateControllerConfig(index, false, mGamePrefs.getPakType(index+1));
                        }
                        isControllerPlugged[index] = false;

                        Log.i(TAG, "controller " + index + " was unplugged");
                    }
                }
            }

            mHandler.postDelayed(mPeriodicChecker, 500);

            if (mForceExit) {
                Log.w(TAG, "Exit forced");

                if (mCoreFragment != null) {
                    mCoreFragment.forceExit();
                }
            }
        }
    };

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouch(View view, MotionEvent motionEvent) {

        mLastTouchTime = System.currentTimeMillis() / 1000L;

        if(retro64EditingControls)return retro64DragControl(motionEvent);
        return mTouchscreenController!=null&&mTouchscreenController.onTouch(view, motionEvent);
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent motionEvent) {
        if(retro64EditingControls)return true;
        if(mGlobalPrefs.touchscreenAutoHideEnabled)
            mOverlay.onTouchControlsHide();

        // Attempt to reconnect any disconnected devices
        checkForNewController(AbstractProvider.getHardwareId( motionEvent ) );

        boolean isPlayer1 = mGamePrefs.playerMap.testHardware(AbstractProvider.getHardwareId( motionEvent ), 1);

        return (mAxisProvider.onGenericMotion(null, motionEvent) && !mDrawerLayout.isDrawerOpen( GravityCompat.START )) || !isPlayer1 ||
                super.onGenericMotionEvent(motionEvent);
    }

    private void checkForNewController(int hardwareId)
    {
        // Attempt to reconnect any disconnected devices
        int player = mGamePrefs.playerMap.reconnectDevice( hardwareId );

        if (player > 0 && !isControllerPlugged[player-1] ) {
            if (!mGlobalPrefs.allEmulatedControllersPlugged) {
                mCoreFragment.updateControllerConfig(player - 1, true, mGamePrefs.getPakType(player));
            }
            isControllerPlugged[player-1] = true;
        }
    }

    @Override
    public void connect(int regId, int player, String videoPlugin, String rspPlugin, InetAddress address, int port) {
        mCoreFragment.connectForNetplay(regId, player, videoPlugin, rspPlugin, address, port);
    }

    @Override
    public void start()
    {
        mCoreFragment.startNetplay();

        if (mIsNetplayServer && mNetplayServerDialog != null) {
            mNetplayServerDialog.dismiss();
        }

        if (!mIsNetplayServer && mNetplayClientDialog != null) {
            mNetplayClientDialog.dismiss();
        }
    }

    @Override
    public void cancel()
    {
        if (mIsNetplayServer && mNetplayServerDialog != null) {
            mNetplayServerDialog.dismiss();
        }

        if (!mIsNetplayServer && mNetplayClientDialog != null) {
            mNetplayClientDialog.dismiss();
        }

        if (mNetplayFragment != null) {
            mNetplayFragment.onFinish();
        }
        mCoreFragment.shutdownEmulator();
    }

    @Override
    public void mapPorts(int roomPort)
    {
        if (mNetplayFragment != null) {
            mNetplayFragment.mapPorts(roomPort);
        }
    }

    @Override
    public void onPortObtained(int port) {
        mServerPort = port;
    }

    /**
     * Callback when a UDP port has been mapped
     * @param tcpPort1 Port for room server
     * @param tcpPort2 Port for TCP netplay server
     * @param udpPort2 Port for UDP netplay server
     */
    @Override
    public void onUpnpPortsObtained(int tcpPort1, int tcpPort2, int udpPort2)
    {
        if (mIsNetplayServer && mNetplayServerDialog != null) {
            mNetplayServerDialog.onUpnpPortsObtained(tcpPort1, tcpPort2, udpPort2);
        }
    }
}

