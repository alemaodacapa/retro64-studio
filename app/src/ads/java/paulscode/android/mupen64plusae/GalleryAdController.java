package paulscode.android.mupen64plusae;
import android.view.View;
import paulscode.android.mupen64plusae.retro.AdBreakLedger;
import paulscode.android.mupen64plusae.retro.AdBreakPolicy;
import paulscode.android.mupen64plusae.retro.PremiumClient;
import paulscode.android.mupen64plusae.retro.PrivacyGate;
/** Ads-ready implementation selected only when Ads SDK is intentionally included. */
final class GalleryAdController {
 private final GalleryActivity activity;
 private void demoTrace(String event){if(BuildConfig.DEBUG&&BuildConfig.RETRO64_MONETIZATION_QA&&activity.getPackageName().endsWith(".consent409demoqa"))android.util.Log.i("Retro64DemoQA",event);}
 GalleryAdController(GalleryActivity activity){this.activity=activity;}
 void refresh(){
    if(!PrivacyGate.canRequestGoogleAds(activity)||PremiumClient.active(activity)){
        discardReturn();retro64EndBreak.run();
    }else if(!PremiumClient.verifiedFreeForAds(activity)&&retro64BreakSession){
        retro64EndBreak.run();
    }
    if(retro64AdsAllowed())retro64Consent();else{retro64ConsentRequested=false;retro64UmpSettled=false;retro64UmpInfo=null;retro64RefreshAds(null);}
 }
 void pause(){retro64AdsForeground=false;discardReturn();retro64BreakSession=false;retro64BreakClock.removeCallbacks(retro64EndBreak);clearHouse();clearBanner();}
 void resume(){
    retro64AdsForeground=true;retro64BreakSession=false;retro64BreakClock.removeCallbacks(retro64EndBreak);
    if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE){if(pendingReturn!=null)retro64PollReturn.run();}
    else if(AdBreakLedger.consume(activity))beginBreak();
 }
 private String pendingReturn;
 private long pendingDeadline;
 /** Only the ActivityResult from the user's explicit game exit can authorize waiting. */
 void expectReturn(String ticket){
    discardReturn();
    if(!AdBreakLedger.validTicket(ticket)||activity.isFinishing()||activity.isDestroyed())return;
    pendingReturn=ticket;pendingDeadline=android.os.SystemClock.elapsedRealtime()+AdBreakPolicy.RETURN_WINDOW_MS;
    if(retro64AdsForeground)retro64PollReturn.run();
 }
 private void discardReturn(){pendingReturn=null;pendingDeadline=0;retro64BreakClock.removeCallbacks(retro64PollReturn);}
 private void beginBreak(){
    retro64BreakSession=true;retro64BreakClock.removeCallbacks(retro64EndBreak);
    retro64BreakClock.postDelayed(retro64EndBreak,AdBreakPolicy.DISPLAY_MS);
    refresh();
 }
 private final Runnable retro64PollReturn=new Runnable(){public void run(){
    if(pendingReturn==null)return;
    if(!retro64AdsForeground||activity.isFinishing()||activity.isDestroyed()
            ||android.os.SystemClock.elapsedRealtime()>pendingDeadline
            ||!PrivacyGate.canRequestGoogleAds(activity)||PremiumClient.active(activity)){discardReturn();return;}
    // Ownership must be affirmatively checked; wait briefly rather than treating unknown as free.
    if(!PremiumClient.verifiedFreeForAds(activity)){retro64BreakClock.postDelayed(this,500);return;}
    int match=AdBreakLedger.consumeMatched(activity,pendingReturn);
    if(match==AdBreakLedger.WAIT){retro64BreakClock.postDelayed(this,500);return;}
    discardReturn();
    if(BuildConfig.DEBUG)android.util.Log.i("Retro64ReturnQA","gallery matched return consumed="+(match==AdBreakLedger.CONSUMED));
    if(match==AdBreakLedger.CONSUMED)beginBreak();
 }};
    private boolean retro64AdsAllowed() { return !BuildConfig.RETRO64_MEDIATION_QA&&PremiumClient.verifiedFreeForAds(activity)&&paulscode.android.mupen64plusae.retro.PrivacyGate.canRequestGoogleAds(activity)&&paulscode.android.mupen64plusae.retro.AdPolicy.allowNetwork(paulscode.android.mupen64plusae.retro.PremiumClient.active(activity),BuildConfig.DEBUG,BuildConfig.RETRO64_PRODUCTION_ADS_ENABLED,BuildConfig.RETRO64_TEST_ADS); }
    private com.google.android.gms.ads.AdView retro64Banner;
    private com.google.android.gms.ads.nativead.NativeAd retro64Native;
    private int retro64AdEpoch;
    private boolean retro64AdAttempted;
    private paulscode.android.mupen64plusae.retro.HouseBanner retro64House;
    private boolean retro64AdLoading;
    private boolean retro64AdsForeground,retro64BreakSession;
    private final android.os.Handler retro64BreakClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable retro64EndBreak=()->{retro64BreakSession=false;clearBanner();clearHouse();};
    private com.google.android.ump.ConsentInformation retro64UmpInfo;
    private boolean retro64ConsentRequested,retro64UmpSettled;
    private void retro64Consent() {
        if(!retro64AdsForeground||!retro64AdsAllowed()){
            retro64ConsentRequested=false;retro64UmpSettled=false;retro64UmpInfo=null;retro64RefreshAds(null);return;
        }
        if(retro64ConsentRequested){retro64RefreshAds(retro64UmpInfo);return;}
        retro64ConsentRequested=true;retro64UmpSettled=false;demoTrace("ump_update_requested");
        final com.google.android.ump.ConsentInformation info;
        try{info=com.google.android.ump.UserMessagingPlatform.getConsentInformation(activity);}
        catch(RuntimeException|LinkageError unavailable){demoTrace("ump_init_exception "+unavailable.getClass().getSimpleName());retro64UmpSettled=false;retro64UmpInfo=null;retro64RefreshAds(null);return;}
        retro64UmpInfo=info;
        View privacy=activity.findViewById(R.id.retro64Privacy);
        if(privacy!=null)privacy.setOnClickListener(v->{
            if(retro64AdsAllowed()&&retro64UmpInfo==info&&retro64UmpSettled){
                retro64UmpSettled=false;clearBanner();clearHouse();
                try{com.google.android.ump.UserMessagingPlatform.showPrivacyOptionsForm(activity,error->{
                    if(retro64UmpInfo!=info)return;
                    retro64UmpSettled=error==null;retro64RefreshAds(info);
                });}catch(RuntimeException|LinkageError unavailable){retro64UmpSettled=false;retro64RefreshAds(info);}
            }
        });
        try{info.requestConsentInfoUpdate(activity,new com.google.android.ump.ConsentRequestParameters.Builder().build(),
            ()->{
                if(activity.isFinishing()||activity.isDestroyed()||!retro64AdsAllowed()||retro64UmpInfo!=info)return;
                demoTrace("ump_update_success");
                try{com.google.android.ump.UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity,error->{
                    if(retro64UmpInfo!=info)return;
                    retro64UmpSettled=error==null;demoTrace("ump_form_done ok="+retro64UmpSettled+" canRequest="+info.canRequestAds()+(error==null?"":" errorCode="+error.getErrorCode()));retro64RefreshAds(info);
                });}catch(RuntimeException|LinkageError unavailable){demoTrace("ump_form_exception "+unavailable.getClass().getSimpleName());retro64UmpSettled=false;retro64RefreshAds(info);}
            },
            error->{if(retro64UmpInfo==info){demoTrace("ump_update_error code="+error.getErrorCode());retro64UmpSettled=false;retro64RefreshAds(info);}});}
        catch(RuntimeException|LinkageError unavailable){demoTrace("ump_update_exception "+unavailable.getClass().getSimpleName());retro64UmpSettled=false;retro64RefreshAds(info);}
        retro64RefreshAds(info);
    }
    void clearBanner(){
        if(retro64Banner!=null||retro64Native!=null||retro64AdLoading)demoTrace("ads_slot_cleared");
        AdsWorkManagerGate.stop(activity);
        retro64AdEpoch++;
        retro64AdAttempted=false;
        if(retro64Native!=null){retro64Native.destroy();retro64Native=null;}
        if(retro64Banner!=null){retro64Banner.destroy();retro64Banner=null;}
        android.widget.FrameLayout slot=activity.findViewById(R.id.retro64BannerSlot);
        if(slot!=null){slot.removeAllViews();slot.setVisibility(View.GONE);}
        retro64AdLoading=false;
    }
    private void retro64ShowHouse(){
        android.widget.FrameLayout slot=activity.findViewById(R.id.retro64HouseSlot);
        if(slot==null)return;
        if(retro64House==null){
            retro64House=new paulscode.android.mupen64plusae.retro.HouseBanner(slot,activity::retro64RefreshEntitlement);
            retro64House.start();demoTrace("house_started");
        }
    }
    void clearHouse(){
        if(retro64House!=null){retro64House.stop();retro64House=null;}
        View slot=activity.findViewById(R.id.retro64HouseSlot);if(slot!=null)slot.setVisibility(View.GONE);
    }
    private boolean retro64AdEligible(){return retro64AdsForeground&&retro64BreakSession&&PremiumClient.verifiedFreeForAds(activity)&&paulscode.android.mupen64plusae.retro.PrivacyGate.canRequestGoogleAds(activity)&&paulscode.android.mupen64plusae.retro.AdPolicy.showHouse(paulscode.android.mupen64plusae.retro.PremiumClient.active(activity),activity.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT);}
    private void retro64SlotHeight(android.widget.FrameLayout slot,int dp){
        int target=Math.round(dp*activity.getResources().getDisplayMetrics().density);
        if(slot.getLayoutParams().height!=target){slot.getLayoutParams().height=target;slot.requestLayout();}
    }
    private boolean retro64CanLoad(int epoch,com.google.android.ump.ConsentInformation info){
        return epoch==retro64AdEpoch&&!activity.isFinishing()&&!activity.isDestroyed()&&retro64AdEligible()&&retro64AdsAllowed()&&info!=null&&retro64UmpInfo==info&&retro64UmpSettled&&info.canRequestAds();
    }
    private void retro64RefreshAds(com.google.android.ump.ConsentInformation info){
        if(activity.isFinishing()||activity.isDestroyed()||!retro64AdsForeground)return;
        android.widget.FrameLayout slot=activity.findViewById(R.id.retro64BannerSlot);
        if(slot==null)return;
        View privacy=activity.findViewById(R.id.retro64Privacy);
        if(privacy!=null){
            boolean showPrivacy=retro64AdsAllowed()&&info!=null&&retro64UmpInfo==info&&retro64UmpSettled&&info.getPrivacyOptionsRequirementStatus()==com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
            privacy.setVisibility(showPrivacy?View.VISIBLE:View.GONE);
        }
        if(!retro64AdEligible()){clearBanner();clearHouse();retro64SlotHeight(slot,50);activity.retro64UpdateFooterSpacing();return;}
        // When Play network ads are enabled, any unresolved current UMP state
        // also suppresses the optional house slot. No ad on consent error.
        if(BuildConfig.RETRO64_SAFE_PLAY_LIFECYCLE&&(BuildConfig.RETRO64_TEST_ADS||BuildConfig.RETRO64_PRODUCTION_ADS_ENABLED)
                &&(info==null||retro64UmpInfo!=info||!retro64UmpSettled||!info.canRequestAds())){
            clearBanner();clearHouse();return;
        }
        // House promotions never share, replace, or load into the SDK-owned Google row.
        retro64ShowHouse();
        activity.retro64UpdateFooterSpacing();
        if(!retro64AdsAllowed()||info==null||retro64UmpInfo!=info||!retro64UmpSettled||!info.canRequestAds()){
            clearBanner();return;
        }
        if(retro64Native!=null||retro64Banner!=null||retro64AdLoading||retro64AdAttempted)return;
        // Current UMP, verified adult, local opt-in and natural-break guards passed.
        if(!AdsWorkManagerGate.prepare(activity)){demoTrace("workmanager_prepare_failed");clearBanner();return;}
        demoTrace("workmanager_prepared_after_consent");
        retro64AdLoading=true;retro64AdAttempted=true;
        int epoch=++retro64AdEpoch;
        demoTrace("mobileads_initialize_requested");
        try{com.google.android.gms.ads.MobileAds.initialize(activity,status->activity.runOnUiThread(()->{
            if(!retro64CanLoad(epoch,info)){if(epoch==retro64AdEpoch)retro64AdLoading=false;return;}
            demoTrace("mobileads_initialize_callback");
            // Reserve the larger native format only when enough height remains for the game collection.
            android.app.ActivityManager memory=activity.getSystemService(android.app.ActivityManager.class);
            if(memory==null||memory.isLowRamDevice()||!paulscode.android.mupen64plusae.retro.AdPolicy.preferNative(activity.getResources().getConfiguration().screenHeightDp)){
                retro64LoadBanner(slot,epoch,info);return;
            }
            String unit=BuildConfig.RETRO64_AD_NATIVE_ID;
            try{
                new com.google.android.gms.ads.AdLoader.Builder(activity,unit)
                    .withNativeAdOptions(new com.google.android.gms.ads.nativead.NativeAdOptions.Builder().setVideoOptions(new com.google.android.gms.ads.VideoOptions.Builder().setStartMuted(true).build()).build())
                    .forNativeAd(ad->activity.runOnUiThread(()->{
                        if(!retro64CanLoad(epoch,info)){ad.destroy();if(epoch==retro64AdEpoch)retro64AdLoading=false;return;}
                        try{
                            android.view.View nativeView=paulscode.android.mupen64plusae.retro.NativeAdCard.create(activity,ad);
                            slot.removeAllViews();retro64SlotHeight(slot,150);slot.addView(nativeView,new android.widget.FrameLayout.LayoutParams(-1,-1));
                            slot.setVisibility(View.VISIBLE);retro64Native=ad;retro64AdLoading=false;demoTrace("demo_native_loaded_visible");
                        }catch(RuntimeException invalid){ad.destroy();retro64LoadBanner(slot,epoch,info);}
                    }))
                    .withAdListener(new com.google.android.gms.ads.AdListener(){
                        @Override public void onAdFailedToLoad(com.google.android.gms.ads.LoadAdError error){
                            demoTrace("demo_native_failed code="+error.getCode());activity.runOnUiThread(()->retro64LoadBanner(slot,epoch,info));
                        }
                    }).build().loadAd(new com.google.android.gms.ads.AdRequest.Builder().build());
            }catch(RuntimeException unavailable){retro64LoadBanner(slot,epoch,info);}
        }));}catch(RuntimeException|LinkageError unavailable){demoTrace("mobileads_initialize_exception "+unavailable.getClass().getSimpleName());clearBanner();}
    }
    private void retro64LoadBanner(android.widget.FrameLayout slot,int epoch,com.google.android.ump.ConsentInformation info){
        if(!retro64CanLoad(epoch,info)){if(epoch==retro64AdEpoch)retro64AdLoading=false;return;}
        if(retro64Banner!=null||retro64Native!=null)return;
        retro64SlotHeight(slot,50);
        slot.setVisibility(View.GONE);
        com.google.android.gms.ads.AdView ad=new com.google.android.gms.ads.AdView(activity);
        retro64Banner=ad;ad.setAdSize(com.google.android.gms.ads.AdSize.BANNER);
        ad.setAdUnitId(BuildConfig.RETRO64_AD_BANNER_ID);
        ad.setVisibility(View.INVISIBLE);
        slot.addView(ad,new android.widget.FrameLayout.LayoutParams(-2,-2,android.view.Gravity.CENTER));
        ad.setAdListener(new com.google.android.gms.ads.AdListener(){
            @Override public void onAdLoaded(){if(retro64Banner!=ad||!retro64CanLoad(epoch,info))return;retro64AdLoading=false;slot.setVisibility(View.VISIBLE);ad.setVisibility(View.VISIBLE);demoTrace("demo_banner_loaded_visible");}
            @Override public void onAdFailedToLoad(com.google.android.gms.ads.LoadAdError e){if(retro64Banner!=ad)return;slot.removeView(ad);ad.destroy();retro64Banner=null;retro64AdLoading=false;slot.setVisibility(View.GONE);demoTrace("demo_banner_failed");}
        });
        try{demoTrace("demo_banner_requested");ad.loadAd(new com.google.android.gms.ads.AdRequest.Builder().build());}
        catch(RuntimeException unavailable){slot.removeView(ad);ad.destroy();retro64Banner=null;retro64AdLoading=false;slot.setVisibility(View.GONE);}
    }

}