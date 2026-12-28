package paulscode.android.mupen64plusae.retro;

/** Chooses an encoder-supported profile without upscaling the captured display. */
public final class CaptureProfile {
    public interface Supports { boolean supported(int width,int height,int fps); }
    public final int width,height,fps;
    private CaptureProfile(int w,int h,int f){width=w;height=h;fps=f;}
    public static CaptureProfile choose(int w,int h,int widthAlign,int heightAlign,Supports caps){
        if(w<=0||h<=0||widthAlign<=0||heightAlign<=0||caps==null)return null;
        for(int longSide:new int[]{1920,1280,960,640}){
            double shortSide=longSide*9.0/16;
            double scale=Math.min(1,Math.min((double)longSide/Math.max(w,h),shortSide/Math.min(w,h)));
            int a=(int)(w*scale)/widthAlign*widthAlign,b=(int)(h*scale)/heightAlign*heightAlign;
            if(a<widthAlign||b<heightAlign)continue;
            for(int f:new int[]{60,30,24})if(caps.supported(a,b,f))return new CaptureProfile(a,b,f);
        }
        return null;
    }
}
