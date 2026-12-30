package paulscode.android.mupen64plusae.retro;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.Surface;
import android.widget.Toast;
import java.io.*;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.*;
import paulscode.android.mupen64plusae.BuildConfig;

/** Records the screen and ONLY this app's playback. No microphone/camera source. */
public class GameCaptureService extends Service {
    public static final String STOP="retro64.capture.STOP";
    private static final int NOTIF=6404;
    public static volatile long started;
    private volatile boolean capturing;
    private Thread worker;
    private MediaProjection projection;
    private final Handler main=new Handler(Looper.getMainLooper());
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null)return START_NOT_STICKY;
        if(STOP.equals(intent.getAction())){capturing=false;if(worker==null)stopSelf();return START_NOT_STICKY;}
        if(capturing||worker!=null)return START_NOT_STICKY;
        if(Build.VERSION.SDK_INT<29){notifyUser("Gravação de áudio interno exige Android 10 ou superior.");stopSelf();if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE)ClosedCaptureDrain.finished(ClosedCaptureDrain.VIDEO);return START_NOT_STICKY;}
        if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&!ClosedCaptureDrain.begin(ClosedCaptureDrain.VIDEO,()->capturing=false)){
            stopSelf();ClosedCaptureDrain.finished(ClosedCaptureDrain.VIDEO);return START_NOT_STICKY;
        }
        try{
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("retro64_capture","Captura de jogo",NotificationManager.IMPORTANCE_LOW));
        Intent stop=new Intent(this,GameCaptureService.class).setAction(STOP);
        PendingIntent stopAction=PendingIntent.getService(this,64,stop,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification notif=new Notification.Builder(this,"retro64_capture").setContentTitle("Retro64 · gravando").setContentText("Vídeo e áudio interno. Toque em Parar ao terminar.").setSmallIcon(android.R.drawable.presence_video_online).setOngoing(true).addAction(new Notification.Action.Builder(null,"Parar",stopAction).build()).build();
        if(Build.VERSION.SDK_INT>=29)startForeground(NOTIF,notif,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(NOTIF,notif);
        Intent data=intent.getParcelableExtra("data");
        if(data==null)throw new IOException("Autorização ausente");
            MediaProjectionManager manager=getSystemService(MediaProjectionManager.class);
            projection=manager.getMediaProjection(intent.getIntExtra("result",Activity.RESULT_CANCELED),data);
            if(projection==null)throw new IOException("Captura não autorizada");
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){capturing=false;}},main);
            int w=intent.getIntExtra("width",1280), h=intent.getIntExtra("height",720), density=intent.getIntExtra("density",240);
            final int width=w,height=h;
            capturing=true;
            worker=new Thread(()->record(width,height,density),"Retro64-Capture");
            worker.start();
        }catch(Exception e){notifyUser("Não foi possível iniciar a captura: "+e.getClass().getSimpleName());capturing=false;worker=null;if(projection!=null){try{projection.stop();}catch(Exception ignored){}projection=null;}stopSelf();if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE)ClosedCaptureDrain.finished(ClosedCaptureDrain.VIDEO);}
        return START_NOT_STICKY;
    }
    private void notifyUser(String text){main.post(()->Toast.makeText(getApplicationContext(),text,Toast.LENGTH_LONG).show());}
    private static class Frame{
        byte[] data;long pts;int flags;boolean video;
        Frame(ByteBuffer b,MediaCodec.BufferInfo info,boolean v){data=new byte[info.size];b.position(info.offset);b.limit(info.offset+info.size);b.get(data);pts=info.presentationTimeUs;flags=info.flags;video=v;}
    }
    private void record(int w,int h,int dpi){
        MediaCodec vc=null,ac=null;Surface surface=null;VirtualDisplay display=null;AudioRecord ar=null;MediaMuxer mux=null;
        File temp=new File(getCacheDir(),"retro64-"+System.currentTimeMillis()+".mp4");
        boolean muxStarted=false, saved=false;
        try{
            vc=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
            MediaCodecInfo.VideoCapabilities caps=vc.getCodecInfo().getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).getVideoCapabilities();
            CaptureProfile profile=CaptureProfile.choose(w,h,caps.getWidthAlignment(),caps.getHeightAlignment(),(pw,ph,pf)->{
                try{return caps.areSizeAndRateSupported(pw,ph,pf);}catch(IllegalArgumentException ignored){return false;}
            });
            if(profile==null)throw new IOException("Nenhum perfil de vídeo suportado pelo codificador");
            w=profile.width;h=profile.height;int fps=profile.fps;
            MediaFormat vf=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,w,h);
            vf.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
            int bitrate=(int)Math.min(12_000_000,Math.max(1_000_000,12_000_000L*w*h*fps/(1920L*1080*60)));
            vf.setInteger(MediaFormat.KEY_BIT_RATE,caps.getBitrateRange().clamp(bitrate));
            vf.setInteger(MediaFormat.KEY_FRAME_RATE,fps);vf.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
            vc.configure(vf,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);surface=vc.createInputSurface();vc.start();
            notifyUser("Gravação: "+w+" × "+h+" · alvo "+fps+" FPS");
            final int sampleRate=44100;
            MediaFormat af=MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC,sampleRate,2);
            af.setInteger(MediaFormat.KEY_AAC_PROFILE,MediaCodecInfo.CodecProfileLevel.AACObjectLC);af.setInteger(MediaFormat.KEY_BIT_RATE,128000);
            ac=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);ac.configure(af,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);ac.start();
            AudioPlaybackCaptureConfiguration capture=new AudioPlaybackCaptureConfiguration.Builder(projection).addMatchingUsage(AudioAttributes.USAGE_GAME).addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).addMatchingUid(android.os.Process.myUid()).build();
            AudioFormat format=new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build();
            int min=AudioRecord.getMinBufferSize(sampleRate,AudioFormat.CHANNEL_IN_STEREO,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0)throw new IOException("Formato de áudio não disponível");
            ar=new AudioRecord.Builder().setAudioFormat(format).setBufferSizeInBytes(Math.max(min*2,16384)).setAudioPlaybackCaptureConfig(capture).build();
            if(ar.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("Áudio interno indisponível");
            ar.startRecording();
            if(ar.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("Captura interna não iniciou");
            display=projection.createVirtualDisplay("Retro64 Screen",w,h,dpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,surface,null,null);
            mux=new MediaMuxer(temp.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);started=SystemClock.elapsedRealtime();
            int vTrack=-1,aTrack=-1;boolean vEos=false,aEos=false, inputEos=false, videoSignaled=false;
            long sampleFrames=0, firstVideo=-1, deadline=Long.MAX_VALUE, lastV=-1,lastA=-1;
            ArrayList<Frame> pending=new ArrayList<>();MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            // PCM16 stereo is two shorts (four bytes) per frame. Keep AudioRecord
            // independent of the device's AAC codec input buffer implementation.
            final short[] pcm=new short[2048];
            int audioInputIndex=-1;
            long lastPcmAt=SystemClock.elapsedRealtime();
            while(!(vEos&&aEos)){
                if(!capturing&&deadline==Long.MAX_VALUE){deadline=SystemClock.elapsedRealtime()+5000; if(display!=null){display.release();display=null;}if(ar.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)ar.stop();}
                if(SystemClock.elapsedRealtime()>deadline)break;
                if(!capturing&&!videoSignaled){vc.signalEndOfInputStream();videoSignaled=true;}
                if(!inputEos){
                    if(audioInputIndex<0)audioInputIndex=ac.dequeueInputBuffer(0);
                    if(audioInputIndex>=0){
                        ByteBuffer input=ac.getInputBuffer(audioInputIndex);
                        if(input==null)throw new IOException("Encoder AAC");
                        input.clear();
                        if(capturing){
                            int count=Math.min(input.remaining()/2,pcm.length)&~1;
                            if(count<2)throw new IOException("Buffer AAC insuficiente para PCM estéreo");
                            int got=ar.read(pcm,0,count,AudioRecord.READ_NON_BLOCKING);
                            if(got<0){
                                android.util.Log.e("Retro64Capture","AudioRecord.read: "+got
                                        +" rate="+sampleRate+" requestedShorts="+count
                                        +" state="+ar.getRecordingState());
                                if(capturing)throw new IOException("Falha de áudio interno: "+got);
                            }else if(got>0){
                                if((got&1)!=0||got>count)throw new IOException("PCM estéreo desalinhado");
                                input.order(java.nio.ByteOrder.nativeOrder()).asShortBuffer().put(pcm,0,got);
                                ac.queueInputBuffer(audioInputIndex,0,got*2,sampleFrames*1000000L/sampleRate,0);
                                sampleFrames+=got/2;
                                audioInputIndex=-1;
                                lastPcmAt=SystemClock.elapsedRealtime();
                            }else if(SystemClock.elapsedRealtime()-lastPcmAt>5000){
                                throw new IOException("Captura interna sem dados de áudio");
                            }
                        }
                        // Zero samples are normal for a non-blocking read; retain
                        // the dequeued input and drain video/audio outputs meanwhile.
                        if(!capturing&&audioInputIndex>=0){
                            ac.queueInputBuffer(audioInputIndex,0,0,sampleFrames*1000000L/sampleRate,MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            audioInputIndex=-1;
                            inputEos=true;
                        }
                    }
                }
                for(int k=0;k<2;k++){
                    boolean video=k==0;MediaCodec codec=video?vc:ac;
                    for(int n=0;n<10;n++){
                        int out=codec.dequeueOutputBuffer(info,0);
                        if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                            int track=mux.addTrack(codec.getOutputFormat());if(video)vTrack=track;else aTrack=track;
                        }else if(out>=0){
                            if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                                ByteBuffer b=codec.getOutputBuffer(out);
                                if(b!=null){
                                    Frame frame=new Frame(b,info,video);
                                    if(video){if(firstVideo<0)firstVideo=frame.pts;frame.pts=Math.max(0,frame.pts-firstVideo);}
                                    pending.add(frame);
                                }
                            }
                            if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0){if(video)vEos=true;else aEos=true;}
                            codec.releaseOutputBuffer(out,false);
                        }else break;
                    }
                }
                if(!muxStarted&&vTrack>=0&&aTrack>=0){mux.start();muxStarted=true;}
                if(muxStarted){
                    for(Frame f:pending){
                        if(f.video){f.pts=Math.max(lastV+1,f.pts);lastV=f.pts;}
                        else{f.pts=Math.max(lastA+1,f.pts);lastA=f.pts;}
                        MediaCodec.BufferInfo sample=new MediaCodec.BufferInfo();sample.set(0,f.data.length,f.pts,f.flags&~MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        mux.writeSampleData(f.video?vTrack:aTrack,ByteBuffer.wrap(f.data),sample);
                    }
                    pending.clear();
                }else if(pending.size()>400)throw new IOException("Encoder não inicializou");
                if(capturing&&inputEos)break;
                Thread.sleep(5);
            }
            if(muxStarted&&lastV>0&&lastA>=0){mux.stop();muxStarted=false;mux.release();mux=null;save(temp);saved=true;notifyUser("Clipe salvo em Filmes/Retro64");}
            else throw new IOException("Gravação curta ou sem áudio interno");
        }catch(Exception e){notifyUser("Captura não concluída: "+e.getMessage());}
        finally{
            if(display!=null)try{display.release();}catch(Exception ignored){}
            if(ar!=null){try{ar.stop();}catch(Exception ignored){}ar.release();}
            if(vc!=null){try{vc.stop();}catch(Exception ignored){}vc.release();}
            if(ac!=null){try{ac.stop();}catch(Exception ignored){}ac.release();}
            if(surface!=null)surface.release();
            if(mux!=null){try{if(muxStarted)mux.stop();}catch(Exception ignored){}mux.release();}
            if(projection!=null){try{projection.stop();}catch(Exception ignored){}projection=null;}
            temp.delete();
            capturing=false;started=0;main.post(()->{worker=null;stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE)ClosedCaptureDrain.finished(ClosedCaptureDrain.VIDEO);});
        }
    }
    private void save(File f)throws IOException{
        ContentValues cv=new ContentValues();cv.put(MediaStore.Video.Media.DISPLAY_NAME,"Retro64-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date())+".mp4");cv.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");cv.put(MediaStore.Video.Media.RELATIVE_PATH,Environment.DIRECTORY_MOVIES+"/Retro64");cv.put(MediaStore.Video.Media.IS_PENDING,1);
        Uri uri=getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv);
        if(uri==null)throw new IOException("Sem espaço ou armazenamento indisponível");
        try(InputStream in=new FileInputStream(f);OutputStream out=getContentResolver().openOutputStream(uri)){
            if(out==null)throw new IOException("Arquivo indisponível");byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
        }catch(IOException e){getContentResolver().delete(uri,null,null);throw e;}
        cv.clear();cv.put(MediaStore.Video.Media.IS_PENDING,0);getContentResolver().update(uri,cv,null,null);
    }
    @Override public void onDestroy(){capturing=false;super.onDestroy();}
}
