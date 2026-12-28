package paulscode.android.mupen64plusae.retro;
import java.io.*;
public final class PadFrameTest{
    private static void check(boolean x){if(!x)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        PadFrame f=new PadFrame(0xffff,Float.NaN,9f);
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();f.write(new DataOutputStream(bytes));
        check(bytes.size()==10);PadFrame read=PadFrame.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        check(read.mask==0x3fff&&read.x==0&&read.y==1&&read.buttons()[13]&&!read.buttons()[14]);
        check(PadFrame.neutral().mask==0);check(PadFrame.stale(900,1));check(!PadFrame.stale(100,90));
        System.out.println("Bluetooth frame round-trip, limits and timeout passed");
    }
}
