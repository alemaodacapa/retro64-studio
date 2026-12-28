package paulscode.android.mupen64plusae.retro;
import java.io.*;
import java.nio.*;
public class ResamplerTest {
    public static void main(String[] a)throws Exception{
        File f=File.createTempFile("retro64-wav-test",".raw");
        try(RandomAccessFile out=new RandomAccessFile(f,"rw")){
            AudioTrim.Resampler r=new AudioTrim.Resampler(out);
            ByteBuffer mono=ByteBuffer.allocate(44100*2).order(ByteOrder.LITTLE_ENDIAN);
            for(int i=0;i<44100;i++)mono.putShort((short)1234);mono.flip();
            r.write(mono,44100,1);r.finish();
            if(r.count!=48000||out.length()!=192000)throw new AssertionError("rate / length incorrect");
            out.seek(0);for(int i=0;i<96000;i++)if(Short.reverseBytes(out.readShort())!=1234)throw new AssertionError("mono duplication failed");
        }finally{f.delete();}
        File g=File.createTempFile("retro64-wav-stereo",".raw");
        try(RandomAccessFile out=new RandomAccessFile(g,"rw")){
            AudioTrim.Resampler r=new AudioTrim.Resampler(out);
            ByteBuffer stereo=ByteBuffer.allocate(4000).order(ByteOrder.LITTLE_ENDIAN);
            for(int i=0;i<1000;i++){stereo.putShort((short)300);stereo.putShort((short)-300);}stereo.flip();r.write(stereo,48000,2);r.finish();
            if(r.count!=1000||out.length()!=4000)throw new AssertionError("stereo length incorrect");
            out.seek(0);for(int i=0;i<1000;i++)if(Short.reverseBytes(out.readShort())!=300||Short.reverseBytes(out.readShort())!=-300)throw new AssertionError("stereo altered");
        }finally{g.delete();}
        System.out.println("PASS: 44.1 kHz mono -> 48 kHz stereo; native 48 kHz stereo preserved");
    }
}
