package paulscode.android.mupen64plusae.retro;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/** Small fixed-size controller-only wire protocol; no file or command transfer. */
public final class PadFrame {
    public static final int MAGIC=0x52363431; // R641
    public static final long STALE_MS=800;
    public final int mask;
    public final float x,y;
    public PadFrame(int mask,float x,float y){
        this.mask=mask&0x3fff;this.x=normalize(x);this.y=normalize(y);
    }
    private static float normalize(float value){return Float.isFinite(value)?Math.max(-1,Math.min(1,value)):0;}
    public static PadFrame read(DataInput input)throws IOException{
        return new PadFrame(input.readUnsignedShort(),input.readFloat(),input.readFloat());
    }
    public void write(DataOutput output)throws IOException{output.writeShort(mask);output.writeFloat(x);output.writeFloat(y);}
    public boolean[] buttons(){boolean[] values=new boolean[16];for(int i=0;i<14;i++)values[i]=(mask&(1<<i))!=0;return values;}
    public static PadFrame neutral(){return new PadFrame(0,0,0);}
    public static boolean stale(long now,long last){return last<=0||now-last>STALE_MS;}
}
