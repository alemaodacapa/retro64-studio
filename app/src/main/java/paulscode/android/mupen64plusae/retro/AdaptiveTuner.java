package paulscode.android.mupen64plusae.retro;
import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;
/** Local adaptive policy; no model downloads, ROM changes, telemetry, or GitHub credentials. */
public final class AdaptiveTuner {
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("retro64_adaptive",Context.MODE_PRIVATE | Context.MODE_MULTI_PROCESS);}
    public static boolean enabled(Context c){return prefs(c).getBoolean("enabled",true);}
    public static void setEnabled(Context c,boolean value){prefs(c).edit().putBoolean("enabled",value).apply();}
    private static String key(String rom){return "g_"+(rom==null?"unknown":rom);}
    public static boolean recovering(Context c,String rom){return prefs(c).getBoolean(key(rom)+"_failed",false);}
    public static void begin(Context c,String rom){if(enabled(c))prefs(c).edit().putBoolean(key(rom)+"_failed",true).commit();}
    public static void ready(Context c,String rom){prefs(c).edit().putBoolean(key(rom)+"_failed",false).apply();}
    public static int choose(Context c,String rom,int manual){
        if(manual!=-1||!enabled(c))return manual;
        boolean recovery=recovering(c,rom);
        if(recovery)prefs(c).edit().putInt(key(rom)+"_limit",240).apply();
        int nominal=nominal(c,recovery);
        int learned=prefs(c).getInt(key(rom)+"_limit",Integer.MAX_VALUE);
        return Math.min(nominal,learned);
    }
    private static int nominal(Context c,boolean recovery){
        ActivityManager am=(ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();if(am!=null)am.getMemoryInfo(m);
        int cpus=Runtime.getRuntime().availableProcessors();
        int shortSide=Math.min(c.getResources().getDisplayMetrics().widthPixels,c.getResources().getDisplayMetrics().heightPixels);
        int thermal=0;if(Build.VERSION.SDK_INT>=29){PowerManager pm=(PowerManager)c.getSystemService(Context.POWER_SERVICE);if(pm!=null)thermal=pm.getCurrentThermalStatus();}
        return policy(m.totalMem,cpus,shortSide,m.lowMemory,thermal,recovery);
    }
    static int policy(long bytes,int cpus,int shortSide,boolean low,int thermal,boolean recovery){
        if(recovery||low||thermal>=4)return 240;
        if(bytes<3L*1024*1024*1024||cpus<4||thermal>=2)return 360;
        if(bytes>=6L*1024*1024*1024&&cpus>=8&&shortSide>=1080)return 720;
        return shortSide>=720?480:360;
    }
    public static void observe(Context c,String rom,int resolution,int fps){
        if(!enabled(c)||fps<=0||resolution<=240)return;
        PowerManager pm=(PowerManager)c.getSystemService(Context.POWER_SERVICE);
        boolean hot=Build.VERSION.SDK_INT>=29&&pm!=null&&pm.getCurrentThermalStatus()>=3;
        if(fps>=18&&!hot)return;
        int lower=resolution>480?480:resolution>360?360:240;
        int old=prefs(c).getInt(key(rom)+"_limit",Integer.MAX_VALUE);
        if(lower<old)prefs(c).edit().putInt(key(rom)+"_limit",lower).apply();
    }
    static int nextHigher(int resolution,int hardwareCeiling){
        int next=resolution<360?360:resolution<480?480:resolution<720?720:resolution;
        return Math.max(resolution,Math.min(next,hardwareCeiling));
    }
    /** A stable session can raise only one step on the next launch. Never alter live GL context. */
    public static boolean considerStable(Context c,String rom,int resolution){
        if(!enabled(c)||resolution<240)return false;
        int old=prefs(c).getInt(key(rom)+"_limit",Integer.MAX_VALUE);
        // If a downshift was already learned during this session, do not undo it.
        if(old!=resolution)return false;
        PowerManager pm=(PowerManager)c.getSystemService(Context.POWER_SERVICE);
        if(Build.VERSION.SDK_INT>=29&&pm!=null&&pm.getCurrentThermalStatus()>=2)return false;
        int next=nextHigher(resolution,nominal(c,false));
        if(next<=resolution)return false;
        prefs(c).edit().putInt(key(rom)+"_limit",next).apply();return true;
    }
    public static void report(android.app.Activity a){
        ActivityManager am=(ActivityManager)a.getSystemService(Context.ACTIVITY_SERVICE);ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();if(am!=null)am.getMemoryInfo(m);
        String body="Relatório de otimização Retro64 Studio\nAndroid API: "+Build.VERSION.SDK_INT+"\nRAM aproximada (GiB): "+Math.round(m.totalMem/1073741824.0)+"\nNúcleos disponíveis: "+Runtime.getRuntime().availableProcessors()+"\nOtimização ativa: "+enabled(a)+"\nDescrição do problema: ";
        new android.app.AlertDialog.Builder(a).setTitle("Relatar diagnóstico ao GitHub").setMessage(body+"\nNenhuma ROM, save, identificador do aparelho ou credencial é enviado. Revise e envie o relato no GitHub.").setNegativeButton("Cancelar",null).setPositiveButton("Abrir GitHub",(d,w)->{
            android.net.Uri url=android.net.Uri.parse("https://github.com/alemaodacapa/retro64-studio/issues/new").buildUpon().appendQueryParameter("title","Diagnóstico de otimização Retro64").appendQueryParameter("body",body).build();
            try{a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,url));}catch(Exception ignored){}
        }).show();
    }
    private AdaptiveTuner(){}
}
