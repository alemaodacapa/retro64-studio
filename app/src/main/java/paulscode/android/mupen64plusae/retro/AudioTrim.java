package paulscode.android.mupen64plusae.retro;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.*;
import java.nio.*;

public final class AudioTrim {
    public static Uri trim(Context c,Uri uri,long start,long end)throws Exception{
        if(android.os.Build.VERSION.SDK_INT<29)throw new IOException("Exportação exige Android 10+");
        if(start<0||end<=start||end-start>4L*3600*1000000)throw new IOException("Intervalo inválido");
        MediaExtractor ex=new MediaExtractor();MediaCodec dec=null;File tmp=File.createTempFile("audio-",".wav",c.getCacheDir());Uri dst=null;
        try{
            ex.setDataSource(c,uri,null);int track=-1;MediaFormat fmt=null;
            for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String m=f.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("audio/")){track=i;fmt=f;break;}}
            if(track<0)throw new IOException("Arquivo não contém áudio");ex.selectTrack(track);ex.seekTo(start,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            String mime=fmt.getString(MediaFormat.KEY_MIME);int rate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            dec=MediaCodec.createDecoderByType(mime);dec.configure(fmt,null,null,0);dec.start();
            try(RandomAccessFile out=new RandomAccessFile(tmp,"rw")){
                out.write(new byte[44]);Resampler resampler=new Resampler(out);boolean feed=true,done=false;long bytes=0;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long last=android.os.SystemClock.elapsedRealtime();
                while(!done){
                    if(feed){int idx=dec.dequeueInputBuffer(10000);if(idx>=0){ByteBuffer b=dec.getInputBuffer(idx);if(b==null)throw new IOException("Buffer indisponível");b.clear();long pts=ex.getSampleTime();int size=pts<0||pts>end+500000?-1:ex.readSampleData(b,0);if(size<0){dec.queueInputBuffer(idx,0,0,Math.max(0,pts),MediaCodec.BUFFER_FLAG_END_OF_STREAM);feed=false;}else{dec.queueInputBuffer(idx,0,size,pts,0);ex.advance();}last=android.os.SystemClock.elapsedRealtime();}}
                    int o=dec.dequeueOutputBuffer(info,10000);
                    if(o==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat f=dec.getOutputFormat();rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);if(f.containsKey(MediaFormat.KEY_PCM_ENCODING)&&f.getInteger(MediaFormat.KEY_PCM_ENCODING)!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException("PCM não suportado");}
                    else if(o>=0){ByteBuffer b=dec.getOutputBuffer(o);int frame=channels*2,n=info.size/frame;if(b!=null&&n>0){long pts=info.presentationTimeUs;int first=(int)Math.max(0,Math.min(n,Math.ceil((start-pts)*rate/1e6)));int limit=(int)Math.max(0,Math.min(n,Math.ceil((end-pts)*rate/1e6)));if(limit>first){if(channels<1||channels>2)throw new IOException("Som multicanal não suportado");b.position(info.offset+first*frame);b.limit(info.offset+limit*frame);b.order(ByteOrder.LITTLE_ENDIAN);resampler.write(b,rate,channels);bytes=resampler.count*4;if(bytes>1_000_000_000L)throw new IOException("Recorte muito grande");}}done=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0||info.presentationTimeUs>=end;dec.releaseOutputBuffer(o,false);last=android.os.SystemClock.elapsedRealtime();}
                    if(android.os.SystemClock.elapsedRealtime()-last>15000)throw new IOException("Decoder demorou");
                }
                resampler.finish();bytes=resampler.count*4;if(bytes<=0)throw new IOException("Trecho sem áudio");out.seek(0);out.writeBytes("RIFF");intLE(out,(int)bytes+36);out.writeBytes("WAVEfmt ");intLE(out,16);shortLE(out,1);shortLE(out,2);intLE(out,48000);intLE(out,192000);shortLE(out,4);shortLE(out,16);out.writeBytes("data");intLE(out,(int)bytes);
            }
            ContentValues v=new ContentValues();v.put(MediaStore.Audio.Media.DISPLAY_NAME,"Retro64-audio-"+System.currentTimeMillis()+".wav");v.put(MediaStore.Audio.Media.MIME_TYPE,"audio/wav");v.put(MediaStore.Audio.Media.RELATIVE_PATH,Environment.DIRECTORY_MUSIC+"/Retro64");v.put(MediaStore.Audio.Media.IS_PENDING,1);dst=c.getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,v);if(dst==null)throw new IOException("Armazenamento indisponível");
            try(InputStream in=new FileInputStream(tmp);OutputStream out=c.getContentResolver().openOutputStream(dst)){if(out==null)throw new IOException("Armazenamento indisponível");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
            v.clear();v.put(MediaStore.Audio.Media.IS_PENDING,0);if(c.getContentResolver().update(dst,v,null,null)!=1)throw new IOException("Falha ao finalizar exportação");Uri saved=dst;dst=null;return saved;
        }finally{if(dec!=null){try{dec.stop();}catch(Exception ignored){}dec.release();}ex.release();if(dst!=null)c.getContentResolver().delete(dst,null,null);tmp.delete();}
    }
    /** Streaming linear resampling. Duplicates a mono channel into stereo. */
    static final class Resampler {
        final RandomAccessFile out; long count, input; int previousL, previousR, rate;
        final ByteBuffer buffer=ByteBuffer.allocate(16384).order(ByteOrder.LITTLE_ENDIAN);
        Resampler(RandomAccessFile out){this.out=out;}
        void emit(int l,int r)throws IOException{if(buffer.remaining()<4)flush();buffer.putShort((short)l).putShort((short)r);count++;}
        void flush()throws IOException{out.write(buffer.array(),0,buffer.position());buffer.clear();}
        void write(ByteBuffer b,int sr,int ch)throws IOException{
            if(sr<8000||sr>192000)throw new IOException("Taxa de áudio não suportada");
            if(rate==0)rate=sr;else if(rate!=sr)throw new IOException("Taxa de áudio variável");
            while(b.remaining()>=ch*2){
                int l=b.getShort(),r=ch==2?b.getShort():l;
                if(input==0){emit(l,r);}else{
                    while(count*rate<=input*48000L){
                        long fraction=count*rate-(input-1)*48000L;
                        int a=(int)(previousL+(l-previousL)*fraction/48000L),z=(int)(previousR+(r-previousR)*fraction/48000L);
                        emit(a,z);
                    }
                }
                previousL=l;previousR=r;input++;
            }
        }
        void finish()throws IOException{while(rate>0&&count*rate<input*48000L)emit(previousL,previousR);flush();}
    }
    static void intLE(RandomAccessFile f,int i)throws IOException{f.writeInt(Integer.reverseBytes(i));}
    static void shortLE(RandomAccessFile f,int i)throws IOException{f.writeShort(Short.reverseBytes((short)i));}
}
