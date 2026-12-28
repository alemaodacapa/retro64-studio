package paulscode.android.mupen64plusae.retro;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/** Copies compressed H.264/AAC samples without rerendering. */
public final class StudioClipTrim {
    public static Uri trim(Context c,Uri input,long start,long end)throws Exception{
        if(android.os.Build.VERSION.SDK_INT<29)throw new IOException("Exportação exige Android 10+");
        if(start<0||end<=start)throw new IOException("Intervalo inválido");
        MediaExtractor ex=new MediaExtractor();
        File dst=new File(c.getCacheDir(),"clip-"+System.currentTimeMillis()+".mp4");
        MediaMuxer mux=null;boolean started=false;Uri out=null;
        try{
            ex.setDataSource(c,input,null);int video=-1;
            for(int i=0;i<ex.getTrackCount();i++){String mime=ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("video/")){video=i;break;}}
            if(video<0)throw new IOException("Arquivo sem vídeo");
            ex.selectTrack(video);ex.seekTo(start,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);long actual=ex.getSampleTime();
            if(actual<0||end<=actual)throw new IOException("Intervalo sem quadros");
            if(!"video/avc".equals(ex.getTrackFormat(video).getString(MediaFormat.KEY_MIME)))throw new IOException("Recorte sem recodificação suporta MP4 H.264");
            ex.unselectTrack(video);
            mux=new MediaMuxer(dst.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            HashMap<Integer,Integer> tracks=new HashMap<>();
            int bufferSize=2*1024*1024;
            for(int i=0;i<ex.getTrackCount();i++){
                MediaFormat f=ex.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);
                if(mime!=null&&mime.startsWith("audio/")&&!mime.equals("audio/mp4a-latm"))throw new IOException("Recorte MP4 exige áudio AAC");
                if(mime!=null&&(mime.equals("video/avc")||mime.equals("audio/mp4a-latm"))){
                    if(f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE))bufferSize=Math.max(bufferSize,Math.min(16*1024*1024,f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)));
                    if(i==video&&f.containsKey(MediaFormat.KEY_ROTATION))mux.setOrientationHint(f.getInteger(MediaFormat.KEY_ROTATION));
                    tracks.put(i,mux.addTrack(f));ex.selectTrack(i);
                }
            }
            ex.seekTo(actual,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);mux.start();started=true;ByteBuffer buf=ByteBuffer.allocateDirect(bufferSize);MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            int frames=0;
            while(true){
                int track=ex.getSampleTrackIndex();long time=ex.getSampleTime();
                if(track<0||time<0)break;
                if(time>=end){ex.advance();continue;}
                if(time>=actual&&tracks.containsKey(track)){
                    buf.clear();int size=ex.readSampleData(buf,0);if(size<0)break;
                    info.set(0,size,time-actual,(ex.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_SYNC)!=0?MediaCodec.BUFFER_FLAG_KEY_FRAME:0);
                    mux.writeSampleData(tracks.get(track),buf,info);if(track==video)frames++;
                }
                ex.advance();
            }
            mux.stop();started=false;mux.release();mux=null;if(frames==0)throw new IOException("Nenhum quadro");
            ContentValues values=new ContentValues();values.put(MediaStore.Video.Media.DISPLAY_NAME,"Retro64-corte-"+System.currentTimeMillis()+".mp4");values.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");values.put(MediaStore.Video.Media.RELATIVE_PATH,Environment.DIRECTORY_MOVIES+"/Retro64");values.put(MediaStore.Video.Media.IS_PENDING,1);
            out=c.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values);
            if(out==null)throw new IOException("Falha de armazenamento");
            try(InputStream in=new FileInputStream(dst);OutputStream sink=c.getContentResolver().openOutputStream(out)){
                if(sink==null)throw new IOException("Falha de armazenamento");
                byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)sink.write(b,0,n);
            }
            values.clear();values.put(MediaStore.Video.Media.IS_PENDING,0);if(c.getContentResolver().update(out,values,null,null)!=1)throw new IOException("Falha ao finalizar exportação");Uri saved=out;out=null;return saved;
        }finally{
            ex.release();if(mux!=null){try{if(started)mux.stop();}catch(Exception ignored){}mux.release();}
            if(out!=null)c.getContentResolver().delete(out,null,null);dst.delete();
        }
    }
}
