package paulscode.android.mupen64plusae.retro;
public final class CaptureProfileTest {
    private static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        CaptureProfile p=CaptureProfile.choose(1920,1080,2,2,(w,h,f)->true);
        check(p.width==1920&&p.height==1080&&p.fps==60);
        p=CaptureProfile.choose(1080,1920,2,2,(w,h,f)->f<=30);
        check(p.width==1080&&p.height==1920&&p.fps==30);
        p=CaptureProfile.choose(1080,2400,16,16,(w,h,f)->Math.max(w,h)<=1280);
        check(p.width%16==0&&p.height%16==0&&p.height<=1280&&p.fps==60);
        p=CaptureProfile.choose(640,480,2,2,(w,h,f)->true);
        check(p.width==640&&p.height==480);
        check(CaptureProfile.choose(1280,720,2,2,(w,h,f)->false)==null);
    }
}
