package paulscode.android.mupen64plusae.retro;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.widget.Toast;
import java.io.*;
import paulscode.android.mupen64plusae.BuildConfig;

public final class AudioCaptureService extends Service {
    public static volatile long started=0;
    volatile boolean recording; Thread worker; MediaProjection projection; Handler main=new Handler(Looper.getMainLooper());
    public IBinder onBind(Intent i){return null;}
    public int onStartCommand(Intent i,int f,int id){
        if(i==null)return START_NOT_STICKY;if("STOP".equals(i.getAction())){recording=false;if(worker==null)stopSelf();return START_NOT_STICKY;}if(worker!=null)return START_NOT_STICKY;
        if(Build.VERSION.SDK_INT<29){stopSelf();if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE)ClosedCaptureDrain.finished(ClosedCaptureDrain.AUDIO);return START_NOT_STICKY;}
        if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&!ClosedCaptureDrain.begin(ClosedCaptureDrain.AUDIO,()->recording=false)){stopSelf();ClosedCaptureDrain.finished(ClosedCaptureDrain.AUDIO);return START_NOT_STICKY;}
        try{NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("retro_audio","Gravação de áudio interno",NotificationManager.IMPORTANCE_LOW));
            PendingIntent stop=PendingIntent.getService(this,65,new Intent(this,AudioCaptureService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n=new Notification.Builder(this,"retro_audio").setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Retro64 • áudio interno").setContentText("Gravando apenas o áudio do jogo").setOngoing(true).addAction(new Notification.Action.Builder(null,"Parar",stop).build()).build();
            startForeground(6405,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            Intent d=i.getParcelableExtra("data");if(d==null||i.getIntExtra("result",0)!=Activity.RESULT_OK)throw new IOException("Autorização ausente");projection=getSystemService(MediaProjectionManager.class).getMediaProjection(i.getIntExtra("result",0),d);if(projection==null)throw new IOException("Autorização ausente");
            projection.registerCallback(new MediaProjection.Callback(){public void onStop(){recording=false;}},main);recording=true;worker=new Thread(this::record,"Retro64-WAV");worker.start();
        }catch(Exception e){notifyUser("Áudio não iniciado: "+e.getMessage());recording=false;worker=null;if(projection!=null){try{projection.stop();}catch(Exception ignored){}projection=null;}stopSelf();if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE)ClosedCaptureDrain.finished(ClosedCaptureDrain.AUDIO);}
        return START_NOT_STICKY;
    }
    void notifyUser(String t){main.post(()->Toast.makeText(getApplicationContext(),t,Toast.LENGTH_LONG).show());}
    void record(){AudioRecord ar=null;File tmp=new File(getCacheDir(),"audio-"+System.currentTimeMillis()+".wav");long samples=0;
        try{int rate=48000,channel=AudioFormat.CHANNEL_IN_STEREO;int min=AudioRecord.getMinBufferSize(rate,channel,AudioFormat.ENCODING_PCM_16BIT);if(min<=0)throw new IOException("Formato não suportado");
            AudioPlaybackCaptureConfiguration cfg=new AudioPlaybackCaptureConfiguration.Builder(projection).addMatchingUid(android.os.Process.myUid()).addMatchingUsage(AudioAttributes.USAGE_GAME).addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build();
            ar=new AudioRecord.Builder().setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(channel).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setBufferSizeInBytes(Math.max(min*2,16384)).setAudioPlaybackCaptureConfig(cfg).build();
            if(ar.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("Captura interna indisponível");
            try(RandomAccessFile out=new RandomAccessFile(tmp,"rw")){out.write(new byte[44]);ar.startRecording();if(ar.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("Captura não iniciou");started=SystemClock.elapsedRealtime();byte[] b=new byte[8192];long lastPcm=SystemClock.elapsedRealtime();while(recording&&samples<0x7ffff000L){int n=ar.read(b,0,b.length,AudioRecord.READ_NON_BLOCKING);if(n<0){if(!recording)break;throw new IOException("Leitura de áudio interrompida: "+n);}if(n>0){if(n%4!=0)throw new IOException("PCM estéreo desalinhado");out.write(b,0,n);samples+=n;lastPcm=SystemClock.elapsedRealtime();}else{if(SystemClock.elapsedRealtime()-lastPcm>5000)throw new IOException("Captura interna sem dados de áudio");Thread.sleep(10);}}if(samples==0)throw new IOException("Nenhum áudio capturado");out.seek(0);out.writeBytes("RIFF");le(out,samples+36,4);out.writeBytes("WAVEfmt ");le(out,16,4);le(out,1,2);le(out,2,2);le(out,rate,4);le(out,rate*4,4);le(out,4,2);le(out,16,2);out.writeBytes("data");le(out,samples,4);}
            ContentValues v=new ContentValues();v.put(MediaStore.Audio.Media.DISPLAY_NAME,"Retro64-"+System.currentTimeMillis()+".wav");v.put(MediaStore.Audio.Media.MIME_TYPE,"audio/wav");v.put(MediaStore.Audio.Media.RELATIVE_PATH,Environment.DIRECTORY_MUSIC+"/Retro64");v.put(MediaStore.Audio.Media.IS_PENDING,1);Uri u=getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,v);if(u==null)throw new IOException("Armazenamento indisponível");try{try(InputStream in=new FileInputStream(tmp);OutputStream out=getContentResolver().openOutputStream(u)){if(out==null)throw new IOException("Arquivo indisponível");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}v.clear();v.put(MediaStore.Audio.Media.IS_PENDING,0);getContentResolver().update(u,v,null,null);}catch(Exception e){getContentResolver().delete(u,null,null);throw e;}notifyUser("Áudio salvo em Music/Retro64 (WAV).");
        }catch(Exception e){notifyUser("Gravação não concluída: "+e.getMessage());}finally{recording=false;started=0;if(ar!=null){try{ar.stop();}catch(Exception ignored){}ar.release();}if(projection!=null){try{projection.stop();}catch(Exception ignored){}projection=null;}tmp.delete();main.post(()->{worker=null;stopForeground(true);stopSelf();if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE)ClosedCaptureDrain.finished(ClosedCaptureDrain.AUDIO);});}
    }
    static void le(RandomAccessFile o,long x,int n)throws IOException{for(int i=0;i<n;i++)o.write((int)(x>>(8*i))&255);}
    public void onDestroy(){recording=false;super.onDestroy();}
}
