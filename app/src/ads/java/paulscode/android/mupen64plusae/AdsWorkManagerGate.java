package paulscode.android.mupen64plusae;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import androidx.work.Configuration;
import androidx.work.WorkManager;

/** GMA transitive WorkManager is not started before eligibility.
 * No WorkManager foreground worker is declared or used by the emulator. */
final class AdsWorkManagerGate {
    private static final String JOB="androidx.work.impl.background.systemjob.SystemJobService";
    private static final String ALARM="androidx.work.impl.background.systemalarm.SystemAlarmService";
    private static final String RESCHEDULE="androidx.work.impl.background.systemalarm.RescheduleReceiver";
    private static boolean initialized,active;
    private AdsWorkManagerGate(){}
    private static void setEnabled(Context c,String name,boolean enabled){
        c.getPackageManager().setComponentEnabledSetting(new ComponentName(c.getPackageName(),name),
            enabled?PackageManager.COMPONENT_ENABLED_STATE_ENABLED:PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP);
    }
    private static void disableScheduling(Context c){
        // Remove only jobs for optional Ads WorkManager, not Billing or emulator jobs.
        JobScheduler scheduler=c.getSystemService(JobScheduler.class);
        if(scheduler!=null)for(JobInfo job:scheduler.getAllPendingJobs()){
            if(job.getService()!=null&&JOB.equals(job.getService().getClassName()))scheduler.cancel(job.getId());
        }
        setEnabled(c,JOB,false);setEnabled(c,ALARM,false);setEnabled(c,RESCHEDULE,false);
    }
    static synchronized void resetOnStart(Context c){
        if(!BuildConfig.RETRO64_PLAY_DISTRIBUTION)return;
        try{disableScheduling(c);}catch(RuntimeException unavailable){/* No init or SDK call. */}
    }
    static synchronized boolean prepare(Context c){
        if(!BuildConfig.RETRO64_PLAY_DISTRIBUTION)return true;
        if(!paulscode.android.mupen64plusae.retro.PrivacyGate.canRequestGoogleAds(c)
            ||!paulscode.android.mupen64plusae.retro.PremiumClient.verifiedFreeForAds(c))return false;
        try{
            if(!initialized){
                WorkManager.initialize(c.getApplicationContext(),new Configuration.Builder().build());
                initialized=true;
            }
            setEnabled(c,JOB,true);
            active=true;
            return true;
        }catch(RuntimeException|LinkageError failure){
            try{disableScheduling(c);}catch(RuntimeException ignored){}
            return false;
        }
    }
    static synchronized void stop(Context c){
        if(!BuildConfig.RETRO64_PLAY_DISTRIBUTION||!active)return;
        active=false;
        try{if(initialized)WorkManager.getInstance(c.getApplicationContext()).cancelAllWork();}
        catch(RuntimeException ignored){}
        try{disableScheduling(c);}catch(RuntimeException ignored){}
    }
}
