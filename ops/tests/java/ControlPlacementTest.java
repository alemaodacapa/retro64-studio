package paulscode.android.mupen64plusae.retro;
public class ControlPlacementTest {
    private static void check(int expected,int actual){if(actual!=expected)throw new AssertionError(expected+" != "+actual);}
    public static void main(String[] args){
        check(0,ControlPlacement.percent(20,20,300,100));
        check(50,ControlPlacement.percent(120,20,300,100));
        check(100,ControlPlacement.percent(220,20,300,100));
        check(0,ControlPlacement.percent(-100,20,300,100));
        check(100,ControlPlacement.percent(500,20,300,100));
        check(50,ControlPlacement.percent(240,40,600,200));
        check(-1,ControlPlacement.percent(1,1,100,100));
        check(-1,ControlPlacement.percent(Float.NaN,0,300,10));
        System.out.println("ControlPlacement: 8 checks passed");
    }
}
