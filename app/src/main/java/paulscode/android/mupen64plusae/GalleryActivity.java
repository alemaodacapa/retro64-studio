/*
 * Mupen64PlusAE, an N64 emulator for the Android platform
 *
 * Copyright (C) 2013 Paul Lamb
 *
 * This file is part of Mupen64PlusAE.
 *
 * Mupen64PlusAE is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * Mupen64PlusAE is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with Mupen64PlusAE. If
 * not, see <http://www.gnu.org/licenses/>.
 *
 * Authors: littleguy77
 */
package paulscode.android.mupen64plusae;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.ThumbnailUtils;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.view.PointerIcon;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.SearchView.OnQueryTextListener;
import androidx.appcompat.widget.Toolbar;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.drawable.IconCompat;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.FragmentManager;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.io.File;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import paulscode.android.mupen64plusae.GameSidebar.GameSidebarActionHandler;
import paulscode.android.mupen64plusae.dialog.ConfirmationDialog;
import paulscode.android.mupen64plusae.dialog.ConfirmationDialog.PromptConfirmListener;
import paulscode.android.mupen64plusae.dialog.LocaleDialog;
import paulscode.android.mupen64plusae.dialog.Popups;
import paulscode.android.mupen64plusae.game.GameActivity;
import paulscode.android.mupen64plusae.jni.CoreService;
import paulscode.android.mupen64plusae.persistent.AppData;
import paulscode.android.mupen64plusae.persistent.ConfigFile;
import paulscode.android.mupen64plusae.persistent.GlobalPrefs;
import paulscode.android.mupen64plusae.task.ExtractAssetsOrCleanupTask;
import paulscode.android.mupen64plusae.task.GalleryRefreshTask;
import paulscode.android.mupen64plusae.task.GalleryRefreshTask.GalleryRefreshFinishedListener;
import paulscode.android.mupen64plusae.task.SyncProgramsJobService;
import paulscode.android.mupen64plusae.util.CountryCode;
import paulscode.android.mupen64plusae.util.DisplayWrapper;
import paulscode.android.mupen64plusae.util.FileUtil;
import paulscode.android.mupen64plusae.util.LocaleContextWrapper;
import paulscode.android.mupen64plusae.util.Notifier;

public class GalleryActivity extends AppCompatActivity implements GameSidebarActionHandler, PromptConfirmListener,
        GalleryRefreshFinishedListener
{
    // Saved instance states
    private static final String STATE_QUERY = "STATE_QUERY";
    private static final String STATE_SIDEBAR = "STATE_SIDEBAR";
    private static final String STATE_FILE_TO_DELETE = "STATE_FILE_TO_DELETE";
    private static final String STATE_CACHE_ROM_INFO_FRAGMENT = "STATE_CACHE_ROM_INFO_FRAGMENT";
    private static final String STATE_GALLERY_REFRESH_NEEDED = "STATE_GALLERY_REFRESH_NEEDED";
    private static final String STATE_SCROLL_TO_POSITION = "STATE_SCROLL_TO_POSITION";
    private static final String STATE_LAUNCH_GAME_AFTER_SCAN = "STATE_LAUNCH_GAME_AFTER_SCAN";
    private static final String STATE_GAME_STARTED_EXTERNALLY = "STATE_GAME_STARTED_EXTERNALLY";
    private static final String STATE_REMOVE_FROM_LIBRARY_DIALOG = "STATE_REMOVE_FROM_LIBRARY_DIALOG";
    private static final String STATE_CLEAR_SHADERCACHE_DIALOG = "STATE_CLEAR_SHADERCACHE_DIALOG";
    private static final String STATE_LOCALE_DIALOG = "STATE_LOCALE_DIALOG";
    private static final String STATE_HARDWARE_INFO_POPUP = "STATE_HARDWARE_INFO_POPUP";
    private static final String STATE_SHOW_APP_VERSION_POPUP = "STATE_SHOW_APP_VERSION_POPUP";
    private static final String STATE_FAQ_POPUP = "STATE_FAQ_POPUP";
    public static final String KEY_IS_LEANBACK = "KEY_IS_LEANBACK";
    public static final String KEY_IS_SHORTCUT = "KEY_IS_SHORTCUT";

    public static final int REMOVE_FROM_LIBRARY_DIALOG_ID = 1;
    public static final int CLEAR_SHADER_CACHE_DIALOG_ID = 2;

    // App data and user preferences
    private AppData mAppData = null;
    private GlobalPrefs mGlobalPrefs = null;

    // Widgets
    private RecyclerView mGridView;
    private int retro64LibraryMode = 0;
    // Release builds must not send production ad requests before launch approval.
    private static final boolean RETRO64_PRODUCTION_ADS_ENABLED = BuildConfig.RETRO64_PRODUCTION_ADS_ENABLED; // Explicit release approval only
    private boolean retro64LightMode() { return getSharedPreferences("retro64_ui", MODE_PRIVATE).getBoolean("light", false); }
    boolean retro64ClassicMode() { return retro64LibraryMode == 2; }
    int retro64CardTextColor() { return retro64LightMode() ? 0xff162c29 : 0xfff4f8fa; }
    private final java.util.ArrayList<GalleryItem> retro64HeroItems=new java.util.ArrayList<>();
    private int retro64HeroIndex;
    private float retro64HeroDown;
    private final android.os.Handler retro64HeroHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private int retro64HeroRequest;
    private android.graphics.drawable.GradientDrawable retro64Surface(boolean light,boolean primary,boolean gold) {
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setCornerRadius(12*getResources().getDisplayMetrics().density);
        d.setColor(gold?0xffffd34c:primary?(light?0xff08795a:0xff14e68b):(light?0xffe1f2e9:0xff0b251b));
        d.setStroke(Math.max(1,Math.round(getResources().getDisplayMetrics().density)),gold?0xffd4a827:light?0xff14835f:0xff26a66e);
        return d;
    }
    private void retro64ColorChildren(View v, boolean light) {
        if(v instanceof android.widget.Button || v instanceof android.widget.ImageButton) {
            boolean primary=(v.getId()==R.id.retro64Home&&retro64LibraryMode==0)||(v.getId()==R.id.retro64NavGames&&retro64LibraryMode!=0);
            boolean gold=v.getId()==R.id.retro64Pro;
            v.setBackgroundTintList(null);
            v.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3377ffaa),retro64Surface(light,primary,gold),null));
            if(v instanceof android.widget.Button)((android.widget.Button)v).setTextColor(gold?0xff251c00:primary?(light?0xffffffff:0xff052419):(light?0xff112e25:0xffedfff5));
            else ((android.widget.ImageButton)v).setColorFilter(light?0xff112e25:0xffedfff5);
        } else if(v instanceof android.widget.TextView) {
            ((android.widget.TextView)v).setTextColor(v.getId()==R.id.retro64SelectedTitle?0xffffffff:(light?0xff132b21:0xfff1fff6));
        }
        if(v instanceof android.view.ViewGroup) { android.view.ViewGroup group=(android.view.ViewGroup)v; for(int i=0;i<group.getChildCount();i++) retro64ColorChildren(group.getChildAt(i),light); }
    }
    private void retro64ApplyTheme() {
        boolean light=retro64LightMode();int surface=light?0xfff2f8f3:0xff05130e;
        for(int id:new int[]{R.id.retro64Column,R.id.retro64Header,R.id.retro64Footer}) { View v=findViewById(id);if(v!=null){v.setBackgroundColor(surface);retro64ColorChildren(v,light);} }
        if(findViewById(R.id.toolbar)!=null)findViewById(R.id.toolbar).setBackgroundColor(surface);
        if(mGridView!=null){mGridView.setBackgroundColor(surface);if(mGridView.getAdapter()!=null)mGridView.getAdapter().notifyDataSetChanged();}
        retro64Icons();
        getWindow().setStatusBarColor(surface);getWindow().setNavigationBarColor(surface);
        View decor=getWindow().getDecorView();int flags=decor.getSystemUiVisibility();int mask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;decor.setSystemUiVisibility(light?flags|mask:flags&~mask);
    }
    private void retro64Icons() {
        int[] ids={R.id.retro64Games,R.id.retro64Add,R.id.retro64Continue,R.id.retro64LibraryMode,R.id.retro64Home,R.id.retro64NavGames,R.id.retro64MiniStudio,R.id.retro64Media,R.id.retro64Premium,R.id.retro64ThemeToggle};
        int[] icons={R.drawable.retro64_icon_games,R.drawable.retro64_icon_add,R.drawable.retro64_icon_continue,R.drawable.retro64_icon_star,R.drawable.retro64_icon_home,R.drawable.retro64_icon_games,R.drawable.retro64_icon_studio,R.drawable.retro64_icon_media,R.drawable.retro64_icon_premium,R.drawable.retro64_icon_settings};
        for(int i=0;i<ids.length;i++){
            android.widget.Button button=findViewById(ids[i]);
            android.graphics.drawable.Drawable icon=getDrawable(icons[i]).mutate();
            int color=(ids[i]==R.id.retro64Premium||ids[i]==R.id.retro64LibraryMode)?(retro64LightMode()?0xff765800:0xffffcf33):button.getCurrentTextColor();
            icon.setTint(color);button.setCompoundDrawablesWithIntrinsicBounds(null,icon,null,null);button.setCompoundDrawablePadding(2);
        }
    }
    private String retro64ArtTarget;
    private boolean retro64ArtIsBanner;
    private File retro64CustomArt(String md5,boolean banner){
        if(md5==null||!md5.matches("(?i)[a-f0-9]{32}"))return null;
        return new File(new File(getFilesDir(),"retro64-art"),md5+(banner?"-banner.png":"-cover.png"));
    }
    String retro64ArtPath(GalleryItem item,boolean banner){
        File custom=retro64CustomArt(item.md5,banner);
        if(custom!=null&&custom.isFile())return custom.getAbsolutePath();
        if(banner)return retro64ArtPath(item,false);
        return item.artPath;
    }
    private final ActivityResultLauncher<String> retro64ArtPicker=registerForActivityResult(new ActivityResultContracts.GetContent(),uri->{
        File target=retro64CustomArt(retro64ArtTarget,retro64ArtIsBanner);
        if(uri==null||target==null)return;
        new Thread(()->{
            File temporary=new File(target.getPath()+".tmp");
            try{
                android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inJustDecodeBounds=true;
                try(java.io.InputStream stream=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(stream,null,options);}
                if(options.outWidth<=0||options.outHeight<=0)throw new java.io.IOException("Imagem inválida");
                options.inSampleSize=1;while(options.outWidth/options.inSampleSize>1600||options.outHeight/options.inSampleSize>1600)options.inSampleSize*=2;
                options.inJustDecodeBounds=false;Bitmap bitmap;
                try(java.io.InputStream stream=getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(stream,null,options);}
                if(bitmap==null)throw new java.io.IOException("Imagem inválida");
                try{if(!target.getParentFile().isDirectory()&&!target.getParentFile().mkdirs())throw new java.io.IOException();
                    try(java.io.FileOutputStream out=new java.io.FileOutputStream(temporary)){if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new java.io.IOException();}
                    if(!temporary.renameTo(target))throw new java.io.IOException();
                }finally{bitmap.recycle();}
                runOnUiThread(()->{if(!isDestroyed()){retro64UpdateSelection();if(mGridView.getAdapter()!=null)mGridView.getAdapter().notifyDataSetChanged();android.widget.Toast.makeText(this,"Imagem atualizada",0).show();}});
            }catch(Exception e){temporary.delete();runOnUiThread(()->android.widget.Toast.makeText(this,"Não foi possível importar a imagem",0).show());}
        },"Retro64-local-art").start();
    });
    private void retro64UpdateSelection() {
        boolean selected=mSelectedItem!=null&&mSelectedItem.romUri!=null;
        ((android.widget.TextView)findViewById(R.id.retro64SelectedTitle)).setText(selected?mSelectedItem.displayName:"Importe um jogo");
        for(int id:new int[]{R.id.retro64Continue,R.id.retro64GameSettings,R.id.retro64Remove})findViewById(id).setEnabled(selected);
        int n=retro64HeroItems.size();
        if(selected){for(int i=0;i<n;i++){if(retro64HeroItems.get(i).md5.equals(mSelectedItem.md5)){retro64HeroIndex=i;break;}}}
        StringBuilder dots=new StringBuilder();
        if(n<=7)for(int i=0;i<n;i++)dots.append(i==retro64HeroIndex?" ● ":" ○ ");
        ((android.widget.TextView)findViewById(R.id.retro64HeroPosition)).setText(n==0?"0 jogos":n<=7?dots.toString():(retro64HeroIndex+1)+" / "+n);
        ((android.widget.TextView)findViewById(R.id.retro64Collection)).setText("Minha coleção ("+n+")");
        findViewById(R.id.retro64Prev).setEnabled(n>1);findViewById(R.id.retro64Next).setEnabled(n>1);
        android.widget.ImageView art=findViewById(R.id.retro64HeroArt), backdrop=findViewById(R.id.retro64HeroBackdrop);
        art.setImageResource(R.drawable.default_coverart);backdrop.setImageDrawable(null);
        View frame=findViewById(R.id.retro64HeroFrame);frame.setBackground(retro64Surface(retro64LightMode(),false,false));frame.setClipToOutline(true);
        art.setBackground(null);art.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        int req=++retro64HeroRequest;
        if(selected){
            final String path=retro64ArtPath(mSelectedItem,true);
            new Thread(()->{try{android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeFile(path,o);o.inSampleSize=1;while(o.outWidth/o.inSampleSize>1000||o.outHeight/o.inSampleSize>720)o.inSampleSize*=2;o.inJustDecodeBounds=false;android.graphics.Bitmap b=android.graphics.BitmapFactory.decodeFile(path,o);retro64HeroHandler.post(()->{if(!isDestroyed()&&req==retro64HeroRequest&&b!=null){art.setImageBitmap(b);backdrop.setImageBitmap(b);art.setScaleType(b.getWidth()/(float)b.getHeight()>=1.65f?android.widget.ImageView.ScaleType.CENTER_CROP:android.widget.ImageView.ScaleType.FIT_CENTER);}});}catch(Exception ignored){}},"Retro64-cover").start();
        }
    }
    private void retro64StepHero(int step){
        int n=retro64HeroItems.size();if(n==0)return;
        retro64HeroIndex=(retro64HeroIndex+step+n)%n;mSelectedItem=retro64HeroItems.get(retro64HeroIndex);retro64UpdateSelection();
    }
    private void retro64PremiumPreview(){paulscode.android.mupen64plusae.retro.PremiumClient.show(this,this::retro64RefreshEntitlement);}
    private void retro64RefreshEntitlement(){
        boolean paid=paulscode.android.mupen64plusae.retro.PremiumClient.active(this);
        android.widget.Button pro=findViewById(R.id.retro64Pro), premium=findViewById(R.id.retro64Premium);
        if(pro!=null)pro.setText(paid?"Pro ✓":"Pro");
        if(premium!=null)premium.setText(paid?"Premium ✓":"Premium");
        if(retro64AdsAllowed())retro64Consent();
        else{retro64ConsentRequested=false;retro64UmpInfo=null;retro64RefreshAds(null);}
    }
    private void retro64Mode(int mode){
        retro64LibraryMode=mode;getSharedPreferences("retro64_ui",MODE_PRIVATE).edit().putInt("library_mode",mode).apply();retro64UpdateModeLabel();retro64HeroOrientation();retro64ApplyTheme();mCurrentVisiblePosition=0;refreshGridAsync();
    }
    private void retro64HeroOrientation(){
        boolean home=retro64LibraryMode==0, portrait=getResources().getConfiguration().orientation!=android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        findViewById(R.id.retro64Hero).setVisibility(home&&portrait?View.VISIBLE:View.GONE);
        findViewById(R.id.toolbar).setVisibility(home&&portrait?View.GONE:View.VISIBLE);
        View frame=findViewById(R.id.retro64HeroFrame);
        int h=Math.max(84,Math.min(220,(int)(getResources().getConfiguration().screenHeightDp*.27f)));
        frame.getLayoutParams().height=Math.round(h*getResources().getDisplayMetrics().density);frame.requestLayout();
    }
    private void retro64ConfirmRemove() {
        if(mSelectedItem==null||mSelectedItem.romUri==null)return;
        ConfirmationDialog.newInstance(REMOVE_FROM_LIBRARY_DIALOG_ID,"Retirar da coleção?","O arquivo da ROM e o progresso serão preservados. Uma nova busca pode adicioná-lo novamente.")
            .show(getSupportFragmentManager(),STATE_REMOVE_FROM_LIBRARY_DIALOG);
    }
    private void retro64UpdateFooterSpacing() {
        // Footer and optional banner have independent rows; no bottom overlay.
        if(mGridView!=null&&mGridView.getPaddingBottom()!=0)
            mGridView.setPadding(mGridView.getPaddingLeft(),mGridView.getPaddingTop(),mGridView.getPaddingRight(),0);
    }
    private boolean retro64AdsAllowed() { return retro64BreakSession&&!BuildConfig.RETRO64_MEDIATION_QA&&paulscode.android.mupen64plusae.retro.PrivacyGate.canRequestGoogleAds(this)&&paulscode.android.mupen64plusae.retro.AdPolicy.allowNetwork(paulscode.android.mupen64plusae.retro.PremiumClient.active(this),BuildConfig.DEBUG,RETRO64_PRODUCTION_ADS_ENABLED,BuildConfig.RETRO64_TEST_ADS); }


    public void onRetro64MiniStudioClick(android.view.View view)
    {
        retro64OpenMiniStudio();
    }

    private void retro64OpenMiniStudio() {
        startActivity(new android.content.Intent(this, Retro64StudioActivity.class));
    }

    private com.google.android.gms.ads.AdView retro64Banner;
    private com.google.android.gms.ads.nativead.NativeAd retro64Native;
    private int retro64AdEpoch;
    private boolean retro64AdAttempted;
    private static final String RETRO64_BANNER_ID = "ca-app-pub-2515537651988762/5380628534";
    private static final String RETRO64_NATIVE_ID = "ca-app-pub-2515537651988762/9072461537";
    private static final String RETRO64_TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111";
    private static final String RETRO64_TEST_NATIVE_ID = "ca-app-pub-3940256099942544/2247696110";
    private paulscode.android.mupen64plusae.retro.HouseBanner retro64House;
    private boolean retro64AdLoading;
    private boolean retro64AdsForeground,retro64BreakSession;
    private final android.os.Handler retro64BreakClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable retro64EndBreak=()->{retro64BreakSession=false;retro64ClearBanner();retro64ClearHouse();};
    private com.google.android.ump.ConsentInformation retro64UmpInfo;
    private boolean retro64ConsentRequested;
    private boolean retro64PrivacyStarted;
    private void retro64Consent() {
        if(!retro64AdsForeground||!retro64AdsAllowed()){
            retro64ConsentRequested=false;retro64UmpInfo=null;retro64RefreshAds(null);return;
        }
        if(retro64ConsentRequested){retro64RefreshAds(retro64UmpInfo);return;}
        retro64ConsentRequested=true;
        com.google.android.ump.ConsentInformation info=com.google.android.ump.UserMessagingPlatform.getConsentInformation(this);
        retro64UmpInfo=info;
        View privacy=findViewById(R.id.retro64Privacy);
        if(privacy!=null)privacy.setOnClickListener(v->{
            if(retro64AdsAllowed())com.google.android.ump.UserMessagingPlatform.showPrivacyOptionsForm(this,error->retro64RefreshAds(info));
        });
        info.requestConsentInfoUpdate(this,new com.google.android.ump.ConsentRequestParameters.Builder().build(),
            ()->{
                if(isFinishing()||isDestroyed()||!retro64AdsForeground||!retro64AdsAllowed()||retro64UmpInfo!=info)return;
                com.google.android.ump.UserMessagingPlatform.loadAndShowConsentFormIfRequired(this,error->retro64RefreshAds(info));
            },
            error->retro64RefreshAds(info));
        retro64RefreshAds(info);
    }
    private void retro64PrivacyChanged(){
        retro64ClearBanner();
        retro64ConsentRequested=false;retro64UmpInfo=null;
        retro64RefreshEntitlement();
        paulscode.android.mupen64plusae.retro.PremiumClient.updateDonationButton(this,findViewById(R.id.retro64Donate));
    }
    private void retro64ClearBanner(){
        retro64AdEpoch++;
        retro64AdAttempted=false;
        if(retro64Native!=null){retro64Native.destroy();retro64Native=null;}
        if(retro64Banner!=null){retro64Banner.destroy();retro64Banner=null;}
        android.widget.FrameLayout slot=findViewById(R.id.retro64BannerSlot);
        if(slot!=null){slot.removeAllViews();slot.setVisibility(View.GONE);}
        retro64AdLoading=false;
    }
    private void retro64ShowHouse(){
        android.widget.FrameLayout slot=findViewById(R.id.retro64HouseSlot);
        if(slot==null)return;
        if(retro64House==null){
            retro64House=new paulscode.android.mupen64plusae.retro.HouseBanner(slot,this::retro64RefreshEntitlement);
            retro64House.start();
        }
    }
    private void retro64ClearHouse(){
        if(retro64House!=null){retro64House.stop();retro64House=null;}
        View slot=findViewById(R.id.retro64HouseSlot);if(slot!=null)slot.setVisibility(View.GONE);
    }
    private boolean retro64AdEligible(){return retro64AdsForeground&&retro64BreakSession&&paulscode.android.mupen64plusae.retro.PrivacyGate.canRequestGoogleAds(this)&&paulscode.android.mupen64plusae.retro.AdPolicy.showHouse(paulscode.android.mupen64plusae.retro.PremiumClient.active(this),getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT);}
    private void retro64SlotHeight(android.widget.FrameLayout slot,int dp){
        int target=Math.round(dp*getResources().getDisplayMetrics().density);
        if(slot.getLayoutParams().height!=target){slot.getLayoutParams().height=target;slot.requestLayout();}
    }
    private boolean retro64CanLoad(int epoch,com.google.android.ump.ConsentInformation info){
        return epoch==retro64AdEpoch&&!isFinishing()&&!isDestroyed()&&retro64AdEligible()&&retro64AdsAllowed()&&info!=null&&retro64UmpInfo==info&&info.canRequestAds();
    }
    private void retro64RefreshAds(com.google.android.ump.ConsentInformation info){
        if(isFinishing()||isDestroyed()||!retro64AdsForeground)return;
        android.widget.FrameLayout slot=findViewById(R.id.retro64BannerSlot);
        if(slot==null)return;
        View privacy=findViewById(R.id.retro64Privacy);
        if(privacy!=null){
            boolean showPrivacy=retro64AdsAllowed()&&info!=null&&retro64UmpInfo==info&&info.getPrivacyOptionsRequirementStatus()==com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
            privacy.setVisibility(showPrivacy?View.VISIBLE:View.GONE);
        }
        if(!retro64AdEligible()){retro64ClearBanner();retro64ClearHouse();retro64SlotHeight(slot,50);retro64UpdateFooterSpacing();return;}
        // House promotions never share, replace, or load into the SDK-owned Google row.
        retro64ShowHouse();
        retro64UpdateFooterSpacing();
        if(!retro64AdsAllowed()||info==null||retro64UmpInfo!=info||!info.canRequestAds()){
            retro64ClearBanner();return;
        }
        if(retro64Native!=null||retro64Banner!=null||retro64AdLoading||retro64AdAttempted)return;
        retro64AdLoading=true;retro64AdAttempted=true;
        int epoch=++retro64AdEpoch;
        com.google.android.gms.ads.MobileAds.initialize(this,status->runOnUiThread(()->{
            if(!retro64CanLoad(epoch,info)){if(epoch==retro64AdEpoch)retro64AdLoading=false;return;}
            // Reserve the larger native format only when enough height remains for the game collection.
            android.app.ActivityManager memory=getSystemService(android.app.ActivityManager.class);
            if(memory==null||memory.isLowRamDevice()||!paulscode.android.mupen64plusae.retro.AdPolicy.preferNative(getResources().getConfiguration().screenHeightDp)){
                retro64LoadBanner(slot,epoch,info);return;
            }
            String unit=BuildConfig.RETRO64_TEST_ADS?RETRO64_TEST_NATIVE_ID:RETRO64_NATIVE_ID;
            try{
                new com.google.android.gms.ads.AdLoader.Builder(this,unit)
                    .withNativeAdOptions(new com.google.android.gms.ads.nativead.NativeAdOptions.Builder().setVideoOptions(new com.google.android.gms.ads.VideoOptions.Builder().setStartMuted(true).build()).build())
                    .forNativeAd(ad->runOnUiThread(()->{
                        if(!retro64CanLoad(epoch,info)){ad.destroy();if(epoch==retro64AdEpoch)retro64AdLoading=false;return;}
                        try{
                            android.view.View nativeView=paulscode.android.mupen64plusae.retro.NativeAdCard.create(this,ad);
                            slot.removeAllViews();retro64SlotHeight(slot,150);slot.addView(nativeView,new android.widget.FrameLayout.LayoutParams(-1,-1));
                            slot.setVisibility(View.VISIBLE);retro64Native=ad;retro64AdLoading=false;
                        }catch(RuntimeException invalid){ad.destroy();retro64LoadBanner(slot,epoch,info);}
                    }))
                    .withAdListener(new com.google.android.gms.ads.AdListener(){
                        @Override public void onAdFailedToLoad(com.google.android.gms.ads.LoadAdError error){
                            runOnUiThread(()->retro64LoadBanner(slot,epoch,info));
                        }
                    }).build().loadAd(new com.google.android.gms.ads.AdRequest.Builder().build());
            }catch(RuntimeException unavailable){retro64LoadBanner(slot,epoch,info);}
        }));
    }
    private void retro64LoadBanner(android.widget.FrameLayout slot,int epoch,com.google.android.ump.ConsentInformation info){
        if(!retro64CanLoad(epoch,info)){if(epoch==retro64AdEpoch)retro64AdLoading=false;return;}
        if(retro64Banner!=null||retro64Native!=null)return;
        retro64SlotHeight(slot,50);
        slot.setVisibility(View.GONE);
        com.google.android.gms.ads.AdView ad=new com.google.android.gms.ads.AdView(this);
        retro64Banner=ad;ad.setAdSize(com.google.android.gms.ads.AdSize.BANNER);
        ad.setAdUnitId(BuildConfig.RETRO64_TEST_ADS?RETRO64_TEST_BANNER_ID:RETRO64_BANNER_ID);
        ad.setVisibility(View.INVISIBLE);
        slot.addView(ad,new android.widget.FrameLayout.LayoutParams(-2,-2,android.view.Gravity.CENTER));
        ad.setAdListener(new com.google.android.gms.ads.AdListener(){
            @Override public void onAdLoaded(){if(retro64Banner!=ad||!retro64CanLoad(epoch,info))return;retro64AdLoading=false;slot.setVisibility(View.VISIBLE);ad.setVisibility(View.VISIBLE);}
            @Override public void onAdFailedToLoad(com.google.android.gms.ads.LoadAdError e){if(retro64Banner!=ad)return;slot.removeView(ad);ad.destroy();retro64Banner=null;retro64AdLoading=false;slot.setVisibility(View.GONE);}
        });
        try{ad.loadAd(new com.google.android.gms.ads.AdRequest.Builder().build());}
        catch(RuntimeException unavailable){slot.removeView(ad);ad.destroy();retro64Banner=null;retro64AdLoading=false;slot.setVisibility(View.GONE);}
    }
    @Override protected void onDestroy(){paulscode.android.mupen64plusae.retro.PremiumClient.unwatch(this);retro64ClearHouse();retro64ClearBanner();if(mGridView!=null&&mGridView.getAdapter() instanceof GalleryItem.Adapter)((GalleryItem.Adapter)mGridView.getAdapter()).dispose();super.onDestroy();}

    private void retro64UpdateModeLabel()
    {
        android.widget.Button button =
            findViewById(R.id.retro64LibraryMode);

        button.setText(retro64LibraryMode == 2 ? "Coleção" : "Clássicos");
    }

    private DrawerLayout mDrawerLayout = null;
    private ActionBarDrawerToggle mDrawerToggle;
    private GameSidebar mDrawerList;
    private GameSidebar mGameSidebar;

    // Searching
    private SearchView mSearchView;
    private String mSearchQuery = "";

    // Resizable gallery thumbnails
    public int galleryWidth;
    public int galleryMaxWidth;
    public int galleryHalfSpacing;
    public int galleryColumns = 2;
    public float galleryAspectRatio;

    // Misc.
    private GalleryItem mSelectedItem = null;
    private boolean mDragging = false;

    private ScanRomsFragment mCacheRomInfoFragment = null;

    //If this is set to true, the gallery will be refreshed next time this activity is resumed
    boolean mRefreshNeeded = false;

    boolean mGameStartedExternally = false;

    String mPathToDelete = null;

    private int mCurrentVisiblePosition = 0;

    // Launch a game after searching is complete
    private String mLaunchGameAfterScan = "";
    private String mScanForGameOnResume = "";

    private ConfigFile mConfig;

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    List<GalleryItem> mItemsCache = new ArrayList<>();
    List<GalleryItem> mAllItems = new ArrayList<>();
    List<GalleryItem> mRecentItemsCache = new ArrayList<>();

    ActivityResultLauncher<Intent> mLaunchGame = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    // Call this here as well since onActivityResult happens before onResume
                    createSearchMenu();

                    mSearchQuery = "";

                    if (mSearchView != null) {
                        mSearchView.setQuery( mSearchQuery, true );
                    }

                    if( mDrawerLayout.isDrawerOpen( GravityCompat.START ) )
                    {
                        mDrawerLayout.closeDrawer( GravityCompat.START );
                    }

                    if(mGameStartedExternally) mGameStartedExternally=false; // Return to collection even for externally opened ROM.
                }
            });

    ActivityResultLauncher<Intent> mLaunchScanRoms = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                Intent data = result.getData();
                if (result.getResultCode() == Activity.RESULT_OK && data != null) {
                    // Call this here as well since onActivityResult happens before onResume
                    createSearchMenu();

                    final Bundle extras = data.getExtras();

                    if (extras != null) {
                        final String searchUri = extras.getString( ActivityHelper.Keys.SEARCH_PATH );
                        final boolean searchZips = extras.getBoolean( ActivityHelper.Keys.SEARCH_ZIPS );
                        final boolean downloadArt = extras.getBoolean( ActivityHelper.Keys.DOWNLOAD_ART );
                        final boolean clearGallery = extras.getBoolean( ActivityHelper.Keys.CLEAR_GALLERY );
                        final boolean searchSubdirectories = extras.getBoolean( ActivityHelper.Keys.SEARCH_SUBDIR );
                        final boolean searchSingleFile = extras.getBoolean( ActivityHelper.Keys.SEARCH_SINGLE_FILE );

                        if (searchUri != null)
                        {
                            refreshRoms(searchUri, searchZips, downloadArt, clearGallery, searchSubdirectories, searchSingleFile);
                        }
                    }
                }
            });

    private void loadGameFromExtras( Bundle extras) {

        Intent intent = new Intent(CoreService.SERVICE_EVENT);
        if (extras != null) {

            // You can also include some extra data.
            intent.putExtra(CoreService.SERVICE_QUIT, true);
            sendBroadcast(intent);

            int currentAttempt = 0;
            while (ActivityHelper.isServiceRunning(this, ActivityHelper.coreServiceProcessName) &&
                    currentAttempt++ < 100) {
                Log.i("GalleryActivity", "Waiting on pevious instance to exit");

                // Sleep for 10 ms to prevent a tight loop
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }

            if (!extras.getBoolean(KEY_IS_LEANBACK)) {
                Log.i("GalleryActivity", "Loading ROM from other app");
                final String givenRomPath = extras.getString( ActivityHelper.Keys.ROM_PATH );

                if( !TextUtils.isEmpty( givenRomPath ) ) {
                    getIntent().replaceExtras((Bundle)null);

                    launchGameOnCreation(givenRomPath, true);
                }
            } else {

                mGameStartedExternally = true;
                
                Log.i("GalleryActivity", "Loading ROM from leanback");
                String romPath = extras.getString(ActivityHelper.Keys.ROM_PATH );
                String zipPath = extras.getString(ActivityHelper.Keys.ZIP_PATH );
                String md5 = extras.getString(ActivityHelper.Keys.ROM_MD5);
                String crc = extras.getString(ActivityHelper.Keys.ROM_CRC);
                String headerName = extras.getString(ActivityHelper.Keys.ROM_HEADER_NAME);

                byte countryCode;
                if (extras.getBoolean(KEY_IS_SHORTCUT)) {
                    countryCode = (byte)extras.getInt(ActivityHelper.Keys.ROM_COUNTRY_CODE);
                } else {
                    countryCode = extras.getByte(ActivityHelper.Keys.ROM_COUNTRY_CODE);
                }

                String artPath = extras.getString(ActivityHelper.Keys.ROM_ART_PATH);
                String goodName = extras.getString(ActivityHelper.Keys.ROM_GOOD_NAME);
                String displayName = extras.getString(ActivityHelper.Keys.ROM_DISPLAY_NAME);

                if (displayName == null) {
                    displayName = goodName;
                }

                launchGameActivity( romPath, zipPath,  md5, crc, headerName, countryCode, artPath, goodName, displayName, true,
                        false, false);
                getIntent().replaceExtras((Bundle)null);
            }
        } else {
            // You can also include some extra data.
            intent.putExtra(CoreService.SERVICE_RESUME, true);
            sendBroadcast(intent);
        }
    }

    @Override
    protected void onNewIntent( Intent intent )
    {
        Log.i("GalleryActivity", "onNewIntent");

        // If the activity is already running and is launched again (e.g. from a file manager app),
        // the existing instance will be reused rather than a new one created. This behavior is
        // specified in the manifest (launchMode = singleTask). In that situation, any activities
        // above this on the stack (e.g. GameActivity, GamePrefsActivity) will be destroyed
        // gracefully and onNewIntent() will be called on this instance. onCreate() will NOT be
        // called again on this instance.
        super.onNewIntent( intent );

        // Only remember the last intent used
        setIntent( intent );

        // Get the ROM path if it was passed from another activity/app
        if (getIntent() != null)
        {
            boolean launchedFromHistory = (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0;
            if (!launchedFromHistory) {
                final Bundle extras = getIntent().getExtras();
                loadGameFromExtras(extras);
            }
        }
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        if(TextUtils.isEmpty(LocaleContextWrapper.getLocalCode()))
        {
            super.attachBaseContext(newBase);
        }
        else
        {
            super.attachBaseContext(LocaleContextWrapper.wrap(newBase,LocaleContextWrapper.getLocalCode()));
        }
    }

    @Override
    protected void onCreate( Bundle savedInstanceState )
    {
        Log.i("GalleryActivity", "onCreate");

        super.onCreate( savedInstanceState );

        if( savedInstanceState != null )
        {
            retro64ArtTarget=savedInstanceState.getString("retro64_art_target");retro64ArtIsBanner=savedInstanceState.getBoolean("retro64_art_banner");
            mSelectedItem = null;
            final String sideBarMd5 = savedInstanceState.getString( STATE_SIDEBAR );
            if( sideBarMd5 != null )
            {
                mSelectedItem = new GalleryItem(this, sideBarMd5, null, null,
                        CountryCode.DEMO, null, null, null, null, null, 0, 0.0f);
            }

            final String query = savedInstanceState.getString( STATE_QUERY );
            if( query != null )
                mSearchQuery = query;

            mPathToDelete = savedInstanceState.getString( STATE_FILE_TO_DELETE );
            mRefreshNeeded = savedInstanceState.getBoolean(STATE_GALLERY_REFRESH_NEEDED);
            mGameStartedExternally = savedInstanceState.getBoolean(STATE_GAME_STARTED_EXTERNALLY);
            mCurrentVisiblePosition = savedInstanceState.getInt(STATE_SCROLL_TO_POSITION);
            mLaunchGameAfterScan = savedInstanceState.getString(STATE_LAUNCH_GAME_AFTER_SCAN);
        }

        // Get app data and user preferences
        mAppData = new AppData( this );
        mGlobalPrefs = new GlobalPrefs( this, mAppData );
        mConfig = new ConfigFile(mGlobalPrefs.romInfoCacheCfg);

        // Lay out the content
        setContentView( R.layout.gallery_activity );
        mGridView = findViewById( R.id.gridview );
        mGridView.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if((r-l!=or-ol||b-t!=ob-ot)&&r>l&&b>t&&mDrawerLayout!=null)
                v.post(()->{if(!isFinishing())refreshGrid(mItemsCache,mRecentItemsCache);});
        });
        findViewById(R.id.retro64Footer).addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->retro64UpdateFooterSpacing());

        retro64LibraryMode = getSharedPreferences(
            "retro64_ui", MODE_PRIVATE
        ).getInt("library_mode", 0);

        if (retro64LibraryMode < 0 ||
            retro64LibraryMode > 2)
            retro64LibraryMode = 0;

        retro64UpdateModeLabel();
        retro64ApplyTheme();
        retro64HeroOrientation();
        retro64UpdateSelection();
        findViewById(R.id.retro64Prev).setOnClickListener(v->retro64StepHero(-1));
        findViewById(R.id.retro64Next).setOnClickListener(v->retro64StepHero(1));
        findViewById(R.id.retro64HeroArt).setOnClickListener(v->{if(mSelectedItem!=null)onGalleryItemLongClick(mSelectedItem);else onFabRefreshRomsClick(v);});
        findViewById(R.id.retro64HeroArt).setOnTouchListener((v,e)->{if(e.getAction()==android.view.MotionEvent.ACTION_DOWN){retro64HeroDown=e.getX();return true;}if(e.getAction()==android.view.MotionEvent.ACTION_UP){float delta=e.getX()-retro64HeroDown;if(Math.abs(delta)>40*getResources().getDisplayMetrics().density)retro64StepHero(delta<0?1:-1);else v.performClick();return true;}return true;});
        findViewById(R.id.retro64Pro).setOnClickListener(v->retro64PremiumPreview());
        findViewById(R.id.retro64Premium).setOnClickListener(v->retro64PremiumPreview());
        findViewById(R.id.retro64Media).setOnClickListener(v->retro64OpenMiniStudio());
        findViewById(R.id.retro64Games).setOnClickListener(v->retro64Mode(1));
        findViewById(R.id.retro64NavGames).setOnClickListener(v->retro64Mode(1));
        View legal=findViewById(R.id.retro64LegalGames);legal.setVisibility(BuildConfig.RETRO64_HOMEBREW_REVIEWED?View.VISIBLE:View.GONE);
        legal.setOnClickListener(v->{if(BuildConfig.RETRO64_HOMEBREW_REVIEWED)try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://hubplayer.com.br/?p=retro64-homebrew")));}catch(Exception ignored){}});
        findViewById(R.id.retro64Home).setOnClickListener(v->retro64Mode(0));
        findViewById(R.id.retro64SeeAll).setOnClickListener(v->retro64Mode(1));
        findViewById(R.id.retro64ThemeToggle).setOnClickListener(v->{
            android.widget.PopupMenu menu=new android.widget.PopupMenu(this,v);
            menu.getMenu().add(0,1,0,"Configurações");menu.getMenu().add(0,2,1,retro64LightMode()?"Tema escuro":"Tema claro");
            menu.getMenu().add(0,3,2,"Privacidade e faixa etária");
            menu.setOnMenuItemClickListener(i->{
                if(i.getItemId()==1)onOpenDrawerButtonClicked(v);
                else if(i.getItemId()==3)paulscode.android.mupen64plusae.retro.PrivacyGate.review(this,this::retro64PrivacyChanged);
                else{getSharedPreferences("retro64_ui",MODE_PRIVATE).edit().putBoolean("light",!retro64LightMode()).apply();retro64ApplyTheme();}
                return true;
            });menu.show();
        });
        findViewById(R.id.retro64Remove).setOnClickListener(v->retro64ConfirmRemove());
        findViewById(R.id.retro64LibraryMode).setOnLongClickListener(v -> { retro64OpenMiniStudio(); return true; });
        findViewById(R.id.retro64SelectedTitle).setOnClickListener(v -> { if (mSelectedItem != null && mSelectedItem.romUri != null) retro64OpenGameMenu(mSelectedItem); });
        findViewById(R.id.retro64EditControls).setOnClickListener(v -> ActivityHelper.startManageTouchscreenProfilesActivity(this));
        findViewById(R.id.retro64Continue).setOnClickListener(v -> {
            String last=getSharedPreferences("retro64_ui",MODE_PRIVATE).getString("last_played","");
            for(GalleryItem item:mAllItems)if(item.romUri!=null&&last.equals(item.md5)){onGalleryItemLongClick(item);return;}
            if(mSelectedItem!=null)onGalleryItemLongClick(mSelectedItem);
        });
        findViewById(R.id.retro64GameSettings).setOnLongClickListener(v->{boolean enabled=paulscode.android.mupen64plusae.retro.AdaptiveTuner.enabled(this);new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Otimização adaptativa").setMessage("Ajustes automáticos locais de resolução quando o perfil do jogo é padrão. Uma inicialização interrompida usa perfil seguro na próxima tentativa.").setPositiveButton(enabled?"Desativar":"Ativar",(d,w)->paulscode.android.mupen64plusae.retro.AdaptiveTuner.setEnabled(this,!enabled)).setNeutralButton("Relatar",(d,w)->paulscode.android.mupen64plusae.retro.AdaptiveTuner.report(this)).setNegativeButton("Fechar",null).show();return true;});
        findViewById(R.id.retro64GameSettings).setOnClickListener(v -> { if (mSelectedItem != null && mSelectedItem.romUri != null) { GalleryItem item = mSelectedItem; tagForRefreshNeeded(); ActivityHelper.startGamePrefsActivity(this, item.romUri, item.md5, item.crc, item.headerName, item.goodName, item.displayName, item.countryCode.getValue()); } });

        findViewById(R.id.retro64LibraryMode)
            .setOnClickListener(v -> {
                retro64LibraryMode =
                    retro64LibraryMode == 2 ? 0 : 2;

                getSharedPreferences(
                    "retro64_ui", MODE_PRIVATE
                ).edit().putInt(
                    "library_mode", retro64LibraryMode
                ).apply();

                retro64UpdateModeLabel();retro64HeroOrientation();retro64ApplyTheme();
                mCurrentVisiblePosition = 0;
                refreshGridAsync();
            });


        FloatingActionButton floatingActionButton = findViewById(R.id.menuItem_refreshRoms);

        if (floatingActionButton != null) {
            mGridView.addOnScrollListener(
                    new RecyclerView.OnScrollListener()
                    {
                        @Override
                        public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState)
                        {
                            super.onScrollStateChanged(recyclerView, newState);

                            if(newState == RecyclerView.SCROLL_STATE_IDLE)
                            {
                                floatingActionButton.setVisibility(View.GONE);
                            }
                            else
                            {
                                floatingActionButton.hide();
                            }
                        }

                        @Override
                        public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy)
                        {
                            super.onScrolled(recyclerView, dx, dy);
                        }
                    }
            );
        }

        // Add the toolbar to the activity (which supports the fancy menu/arrow animation)
        final Toolbar toolbar = findViewById( R.id.toolbar );
        toolbar.setTitle( R.string.app_name );
        final View firstGridChild = mGridView.getChildAt(0);

        if(firstGridChild != null)
        {
            toolbar.setNextFocusDownId(firstGridChild.getId());
        }

        setSupportActionBar( toolbar );

        // Configure the navigation drawer
        mDrawerLayout = findViewById( R.id.drawerLayout );
        mDrawerToggle = new ActionBarDrawerToggle( this, mDrawerLayout, toolbar, 0, 0 )
        {
            @Override
            public void onDrawerStateChanged( int newState )
            {
                // Intercepting the drawer open animation and re-closing it causes onDrawerClosed to
                // not fire,
                // So detect when this happens and wait until the drawer closes to handle it
                // manually
                if( newState == DrawerLayout.STATE_DRAGGING )
                {
                    // INTERCEPTED!
                    mDragging = true;
                    hideSoftKeyboard();
                }
                else if( newState == DrawerLayout.STATE_IDLE )
                {
                    if( mDragging && !mDrawerLayout.isDrawerOpen( GravityCompat.START ) )
                    {
                        // onDrawerClosed from dragging it
                        mDragging = false;
                        mDrawerList.setVisibility( View.VISIBLE );
                        mGameSidebar.setVisibility( View.GONE );
                        retro64UpdateSelection();
                    }
                }
            }

            @Override
            public void onDrawerClosed( View drawerView )
            {
                // Hide the game information sidebar
                mDrawerList.setVisibility( View.VISIBLE );
                mGameSidebar.setVisibility( View.GONE );
                mGridView.requestFocus();

                if(mGridView.getAdapter() != null && mGridView.getAdapter().getItemCount() != 0)
                {
                    mGridView.getAdapter().notifyItemChanged(0);
                }

                retro64UpdateSelection();

                super.onDrawerClosed( drawerView );
            }

            @Override
            public void onDrawerOpened( View drawerView )
            {
                hideSoftKeyboard();
                super.onDrawerOpened( drawerView );

                mDrawerList.requestFocus();
                mDrawerList.setSelection(0);
            }
        };

        mDrawerToggle.setDrawerIndicatorEnabled(false);

        mDrawerLayout.addDrawerListener( mDrawerToggle );

        // Configure the list in the navigation drawer
        mDrawerList = findViewById( R.id.drawerNavigation );
        mDrawerList.setMenuResource( R.menu.gallery_drawer );
        if (BuildConfig.RETRO64_PLAY_DISTRIBUTION) {
            mDrawerList.getMenu().findItem(R.id.menuItem_settings).getSubMenu().removeItem(R.id.menuItem_categoryNetplay);
            mDrawerList.getMenu().findItem(R.id.menuItem_settings).getSubMenu().removeItem(R.id.menuItem_categoryRetroAchievements);
            mDrawerList.reload();
        }

        // Set up the header image in the navigation drawer
        mDrawerList.setImage(R.drawable.ouya_icon);
        mDrawerList.hideTitle();

        //Remove touch screen profile configuration if in TV mode
        if(mGlobalPrefs.isBigScreenMode)
        {
            final MenuItem profileGroupItem = mDrawerList.getMenu().findItem(R.id.menuItem_profiles);
            profileGroupItem.getSubMenu().removeItem(R.id.menuItem_touchscreenProfiles);
            
            final MenuItem settingsGroupItem = mDrawerList.getMenu().findItem(R.id.menuItem_settings);
            settingsGroupItem.getSubMenu().removeItem(R.id.menuItem_categoryTouchscreen);
        }

        // Select the Library section
        mDrawerList.getMenu().getItem( 0 ).setChecked( true );

        // Handle menu item selections
        mDrawerList.setOnClickListener(GalleryActivity.this::onOptionsItemSelected);

        mDrawerList.requestFocus();

        // Configure the game information drawer
        mGameSidebar = findViewById( R.id.gameSidebar );

        // Handle events from the side bar
        mGameSidebar.setActionHandler(this, R.menu.gallery_game_drawer);

        // find the retained fragment on activity restarts
        final FragmentManager fm = getSupportFragmentManager();
        mCacheRomInfoFragment = (ScanRomsFragment) fm.findFragmentByTag(STATE_CACHE_ROM_INFO_FRAGMENT);

        if(mCacheRomInfoFragment == null)
        {
            mCacheRomInfoFragment = new ScanRomsFragment();
            fm.beginTransaction().add(mCacheRomInfoFragment, STATE_CACHE_ROM_INFO_FRAGMENT).commit();
        }

        // Don't call the async version otherwise the scroll position is lost
        refreshGrid();

        if(getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT )
        {
            DisplayWrapper.drawBehindSystemBars(this);
        }

        CoordinatorLayout coordLayout = findViewById(R.id.coordLayout);

        ViewCompat.setOnApplyWindowInsetsListener(coordLayout, (v, insets) -> {

            Resources r = getResources();
            int margin = (int) TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    80,
                    r.getDisplayMetrics()
            );

            if (floatingActionButton != null) {
                CoordinatorLayout.LayoutParams params = (CoordinatorLayout.LayoutParams)floatingActionButton.getLayoutParams();
                params.bottomMargin = margin;
                floatingActionButton.setLayoutParams(params);
            }

            DrawerLayout.LayoutParams params = (DrawerLayout.LayoutParams)coordLayout.getLayoutParams();
            params.topMargin = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()).top;
            params.bottomMargin = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            params.leftMargin = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()).left;
            params.rightMargin = insets.getInsets(WindowInsetsCompat.Type.systemBars()).right;
            coordLayout.setLayoutParams(params);

            return insets;
        });

        mDrawerLayout.setOnHoverListener((v, event) -> {
            mHandler.postDelayed(() -> v.setPointerIcon(PointerIcon.getSystemIcon(GalleryActivity.this, PointerIcon.TYPE_ARROW)), 100);
            return false;
        });

        mDrawerLayout.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int oldWidth = oldRight - oldLeft;
            int oldHeight = oldBottom - oldTop;
            if( v.getWidth() != oldWidth || v.getHeight() != oldHeight )
            {
                refreshGrid(mItemsCache, mRecentItemsCache);
            }
        });

        // Get the ROM path if it was passed from another activity/app
        if (getIntent() != null)
        {
            boolean launchedFromHistory = (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0;
            if (!launchedFromHistory) {
                final Bundle extras = getIntent().getExtras();
                loadGameFromExtras(extras);
            }
        }

        if(ActivityHelper.isServiceRunning(this, ActivityHelper.coreServiceProcessName)) {
            Log.i("GalleryActivity", "CoreService is running");
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if( mDrawerLayout.isDrawerOpen( GravityCompat.START ) )
                {
                    mDrawerLayout.closeDrawer( GravityCompat.START );
                }
                else if(mSearchView != null && !TextUtils.isEmpty(mSearchQuery)) {
                    mSearchQuery = "";
                    mSearchView.setQuery( mSearchQuery, true );
                }
            }
        });

    }

    @Override
    public void onPause() {
        Log.i("GalleryActivity", "onPause");

        retro64AdsForeground=false;retro64BreakSession=false;retro64BreakClock.removeCallbacks(retro64EndBreak);
        retro64ConsentRequested=false;retro64UmpInfo=null;
        paulscode.android.mupen64plusae.retro.PremiumClient.unwatch(this);
        retro64ClearHouse();
        retro64ClearBanner();
        android.widget.FrameLayout adSlot=findViewById(R.id.retro64BannerSlot);
        if(adSlot!=null)adSlot.removeAllViews();
        super.onPause();

        GridLayoutManager layoutManager = (GridLayoutManager)mGridView.getLayoutManager();
        if (layoutManager != null) {
            mCurrentVisiblePosition = ((GridLayoutManager)mGridView.getLayoutManager()).findFirstCompletelyVisibleItemPosition();
        }
    }

    @Override
    public void onResume()
    {
        Log.i("GalleryActivity", "onResume");

        super.onResume();
        retro64AdsForeground=true;
        retro64BreakSession=paulscode.android.mupen64plusae.retro.AdBreakLedger.consume(this);
        retro64BreakClock.removeCallbacks(retro64EndBreak);
        if(retro64BreakSession)retro64BreakClock.postDelayed(retro64EndBreak,paulscode.android.mupen64plusae.retro.AdBreakPolicy.DISPLAY_MS);
        if(!retro64PrivacyStarted){retro64PrivacyStarted=true;paulscode.android.mupen64plusae.retro.PrivacyGate.ensure(this,this::retro64PrivacyChanged);}
        retro64RefreshEntitlement();
        paulscode.android.mupen64plusae.retro.PremiumClient.watch(this,this::retro64RefreshEntitlement);
        paulscode.android.mupen64plusae.retro.PremiumClient.updateDonationButton(this,findViewById(R.id.retro64Donate));
        android.content.SharedPreferences nav=getSharedPreferences("retro64_ui",MODE_PRIVATE);
        if(nav.contains("studio_return_mode")){
            int destination=nav.getInt("studio_return_mode",0);nav.edit().remove("studio_return_mode").apply();
            retro64Mode(destination==1?1:0);
        }
        retro64ApplyTheme();

        //mRefreshNeeded will be set to true whenever a game is launched
        if(mRefreshNeeded)
        {
            mRefreshNeeded = false;
            reloadCacheAndRefreshGrid();

            mGameSidebar.setVisibility( View.GONE );
            mDrawerList.setVisibility( View.VISIBLE );
        }

        // This is called here rather than onCreate otherwise onQueryTextChange is called on creation
        createSearchMenu();

        // A game that did not exist in the gallery was requested to be searched for
        if (!TextUtils.isEmpty(mScanForGameOnResume)) {
            mCacheRomInfoFragment.refreshRoms(mScanForGameOnResume, true, false, false, false,
                    true, mAppData, mGlobalPrefs);
        }
    }

    @Override
    public void onSaveInstanceState( @NonNull Bundle savedInstanceState )
    {
        Log.i("GalleryActivity", "onSaveInstanceState");

        if( mSearchView != null )
            savedInstanceState.putString( STATE_QUERY, mSearchView.getQuery().toString() );
        if( mSelectedItem != null )
            savedInstanceState.putString( STATE_SIDEBAR, mSelectedItem.md5 );
        savedInstanceState.putBoolean(STATE_GALLERY_REFRESH_NEEDED, mRefreshNeeded);
        savedInstanceState.putBoolean(STATE_GAME_STARTED_EXTERNALLY, mGameStartedExternally);
        savedInstanceState.putString("retro64_art_target",retro64ArtTarget);savedInstanceState.putBoolean("retro64_art_banner",retro64ArtIsBanner);
        savedInstanceState.putString(STATE_FILE_TO_DELETE, mPathToDelete);
        savedInstanceState.putInt(STATE_SCROLL_TO_POSITION, mCurrentVisiblePosition);
        savedInstanceState.putString(STATE_LAUNCH_GAME_AFTER_SCAN, mLaunchGameAfterScan);

        super.onSaveInstanceState( savedInstanceState );
    }

    private void tagForRefreshNeeded()
    {
        mRefreshNeeded = true;
        GridLayoutManager layoutManager = (GridLayoutManager)mGridView.getLayoutManager();
        if (layoutManager != null) {
            mCurrentVisiblePosition = ((GridLayoutManager)mGridView.getLayoutManager()).findFirstCompletelyVisibleItemPosition();
        }
    }

    public void hideSoftKeyboard()
    {
        // Hide the soft keyboard if needed
        if( mSearchView == null )
            return;

        final InputMethodManager imm = (InputMethodManager) getSystemService( Context.INPUT_METHOD_SERVICE );

        if (imm != null) {
            imm.hideSoftInputFromWindow( mSearchView.getWindowToken(), 0 );
        }
    }

    @Override
    protected void onPostCreate( Bundle savedInstanceState )
    {
        super.onPostCreate( savedInstanceState );
        mDrawerToggle.syncState();
    }

    @Override
    public void onConfigurationChanged( @NonNull Configuration newConfig )
    {
        super.onConfigurationChanged( newConfig );
        mDrawerToggle.onConfigurationChanged( newConfig );
        retro64ClearBanner();retro64RefreshEntitlement();
        retro64HeroOrientation();
        mGridView.post(()->{if(!isFinishing())refreshGridAsync();});
    }

    public void createSearchMenu()
    {
        mSearchView = findViewById(R.id.menuItem_search);
        mSearchView.setOnQueryTextListener( new OnQueryTextListener()
        {
            @Override
            public boolean onQueryTextSubmit( String query )
            {
                return false;
            }

            @Override
            public boolean onQueryTextChange( String query )
            {
                if (!mSearchView.isIconified()) {
                    mSearchQuery = query;
                    refreshGridAsync();
                }

                return false;
            }
        } );

        if( !"".equals( mSearchQuery ) )
        {
            mSearchView.setQuery( mSearchQuery, true );
        }

        mSearchView.setOnQueryTextFocusChangeListener((view, hasFocus) -> {
            if (hasFocus) {
                showInputMethod(view.findFocus());
            }
        });
    }

    private void showInputMethod(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(view, 0);
        }
    }

    private void launchGameOnCreation(String givenRomPath, boolean scanOnFailure)
    {
        if (givenRomPath == null) {
            return;
        }

        Log.i("GalleryActivity", "Rom path = " + givenRomPath);

        boolean isUri = !new File(givenRomPath).exists();

        mGameStartedExternally = true;

        Uri romPathUri;

        if (isUri) {
            romPathUri = Uri.parse(givenRomPath);
        } else {
            romPathUri = Uri.fromFile(new File(givenRomPath));
        }

        // Check if we have a cache of this game first
        GalleryItem foundItem = null;
        for (GalleryItem item : mAllItems) {

            try {
                String decodedPath = URLDecoder.decode(romPathUri.toString(), "UTF-8");
                String decodedItemZip = item.zipUri != null ? URLDecoder.decode(item.zipUri, "UTF-8") : null;
                String decodedItemRom = item.romUri != null ? URLDecoder.decode(item.romUri, "UTF-8") : null;

                if ((decodedItemZip != null && decodedItemZip.equals(decodedPath)) ||
                        (decodedItemRom != null && decodedItemRom.equals(decodedPath)))
                {
                    foundItem = item;
                    break;
                }

            } catch (UnsupportedEncodingException|java.lang.IllegalArgumentException e) {
                e.printStackTrace();
            }
        }

        // We found the item, use the pre-existing one
        if (foundItem != null)
        {
            launchGameActivity(foundItem.romUri,
                    foundItem.zipUri,
                    foundItem.md5, foundItem.crc,
                    foundItem.headerName, foundItem.countryCode.getValue(), foundItem.artPath,
                    foundItem.goodName, foundItem.displayName, true,
                    false, false);
            finishAffinity();
        } else if (scanOnFailure){
            // We want to launch the game after scan completes
            mLaunchGameAfterScan = givenRomPath;
            mScanForGameOnResume = romPathUri.toString();
        }
    }

    @Override
    public boolean onOptionsItemSelected( MenuItem item )
    {
        if(item.getItemId()==R.id.retro64RemoteController){startActivity(new Intent(this,paulscode.android.mupen64plusae.retro.RemoteControllerActivity.class));return true;}
        if (item.getItemId() == R.id.menuItem_refreshRoms) {
            Intent intent = new Intent(this, ScanRomsActivity.class);
            mLaunchScanRoms.launch(intent);
            return true;
        } else if (item.getItemId() == R.id.menuItem_categoryLibrary) {
            tagForRefreshNeeded();
            ActivityHelper.startLibraryPrefsActivity(this);
            return true;
        } else if (item.getItemId() == R.id.menuItem_categoryDisplay) {
            tagForRefreshNeeded();
            ActivityHelper.startDisplayPrefsActivity( this );
            return true;
        } else if (item.getItemId() == R.id.menuItem_categoryShaders) {
            tagForRefreshNeeded();
            ActivityHelper.startShadersPrefsActivity( this );
            return true;
        } else if (item.getItemId() == R.id.menuItem_categoryAudio) {
            ActivityHelper.startAudioPrefsActivity( this );
            return true;
        } else if (item.getItemId() == R.id.menuItem_categoryTouchscreen) {
            tagForRefreshNeeded();
            ActivityHelper.startTouchscreenPrefsActivity( this );
            return true;
        } else if (item.getItemId() == R.id.menuItem_categoryInput) {
            ActivityHelper.startInputPrefsActivity( this );
            return true;
        } else if (item.getItemId() == R.id.menuItem_categoryData) {
            tagForRefreshNeeded();
            ActivityHelper.startDataPrefsActivity( this );
            return true;
        } else if (item.getItemId() == R.id.menuItem_categoryNetplay) {
            if (!BuildConfig.RETRO64_PLAY_DISTRIBUTION) ActivityHelper.startNetplayPrefsActivity( this );
            return true;
        } else if (item.getItemId() == R.id.menuItem_categoryRetroAchievements) {
            if (!BuildConfig.RETRO64_PLAY_DISTRIBUTION) ActivityHelper.startRetroAchievementsPrefsActivity( this );
            return true;
         } else if (item.getItemId() == R.id.menuItem_categoryDefaults) {
            ActivityHelper.startDefaultPrefsActivity( this );
            return true;
        } else if (item.getItemId() == R.id.menuItem_emulationProfiles) {
            ActivityHelper.startManageEmulationProfilesActivity(this);
            return true;
        } else if (item.getItemId() == R.id.menuItem_touchscreenProfiles) {
            ActivityHelper.startManageTouchscreenProfilesActivity(this);
            return true;
        } else if (item.getItemId() == R.id.menuItem_controllerProfiles) {
            ActivityHelper.startManageControllerProfilesActivity(this);
            return true;
        } else if (item.getItemId() == R.id.menuItem_faq) {
            final Popups pop = Popups.newInstance(this, STATE_FAQ_POPUP);
            final FragmentManager fm = getSupportFragmentManager();
            pop.show(fm, STATE_FAQ_POPUP);
            return true;
        } else if (item.getItemId() == R.id.menuItem_helpForum) {
            ActivityHelper.launchUri(this, R.string.uri_forum);
            return true;
        } else if (item.getItemId() == R.id.menuItem_controllerDiagnostics) {
            ActivityHelper.startDiagnosticActivity(this);
            return true;
        } else if (item.getItemId() == R.id.menuItem_reportBug) {
            ActivityHelper.launchUri(this, R.string.uri_bugReport);
            return true;
        } else if (item.getItemId() == R.id.menuItem_appVersion) {
            final Popups pop = Popups.newInstance(this, STATE_SHOW_APP_VERSION_POPUP);
            final FragmentManager fm = getSupportFragmentManager();
            pop.show(fm, STATE_SHOW_APP_VERSION_POPUP);
            return true;
        } else if (item.getItemId() == R.id.menuItem_logcat) {
            ActivityHelper.startLogcatActivity(this);
            return true;
        } else if (item.getItemId() == R.id.menuItem_hardwareInfo) {
            final Popups pop = Popups.newInstance(this, STATE_HARDWARE_INFO_POPUP);
            final FragmentManager fm = getSupportFragmentManager();
            pop.show(fm, STATE_HARDWARE_INFO_POPUP);
            return true;
        } else if (item.getItemId() == R.id.menuItem_credits) {
            ActivityHelper.launchUri(GalleryActivity.this, R.string.uri_credits);
            return true;
        } else if (item.getItemId() == R.id.menuItem_localeOverride) {
            final CharSequence title = getText( R.string.menuItem_localeOverride );
            final LocaleDialog localeDialog = LocaleDialog.newInstance(title.toString());
            final FragmentManager fm = getSupportFragmentManager();
            localeDialog.show(fm, STATE_LOCALE_DIALOG);
            return true;
        } else if (item.getItemId() == R.id.menuItem_extract) {
            ActivityHelper.starExtractTextureActivity(this);
            return true;
        } else if (item.getItemId() == R.id.menuItem_clear) {
            ActivityHelper.startDeleteTextureActivity(this);
            return true;
        } else if (item.getItemId() == R.id.menuItem_clearShaderCache) {
            final CharSequence title = getText( R.string.confirm_title );
            final CharSequence message = getText( R.string.menuItem_ConfirmationClearShaderCache );

            final ConfirmationDialog confirmationDialog =
                    ConfirmationDialog.newInstance(CLEAR_SHADER_CACHE_DIALOG_ID, title.toString(), message.toString());

            final FragmentManager fm = getSupportFragmentManager();
            confirmationDialog.show(fm, STATE_CLEAR_SHADERCACHE_DIALOG);
            return true;
        } else if (item.getItemId() == R.id.menuItem_importExportData) {
            ActivityHelper.startImportExportActivity(this);
            return true;
        } else {
            return super.onOptionsItemSelected(item);
        }
    }

    private void createGameShortcut(GalleryItem item)
    {
        if (ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {

            Intent gameIntent = new Intent(this, SplashActivity.class);
            gameIntent.putExtra(GalleryActivity.KEY_IS_LEANBACK, true);
            gameIntent.putExtra(GalleryActivity.KEY_IS_SHORTCUT, true);
            gameIntent.putExtra(ActivityHelper.Keys.ROM_PATH, item.romUri);
            gameIntent.putExtra(ActivityHelper.Keys.ZIP_PATH, item.zipUri);
            gameIntent.putExtra(ActivityHelper.Keys.ROM_MD5, item.md5);
            gameIntent.putExtra(ActivityHelper.Keys.ROM_CRC, item.crc);
            gameIntent.putExtra(ActivityHelper.Keys.ROM_HEADER_NAME, item.headerName);
            gameIntent.putExtra(ActivityHelper.Keys.ROM_COUNTRY_CODE, (int) item.countryCode.getValue());
            gameIntent.putExtra(ActivityHelper.Keys.ROM_ART_PATH, item.artPath);
            gameIntent.putExtra(ActivityHelper.Keys.ROM_GOOD_NAME, item.goodName);
            gameIntent.putExtra(ActivityHelper.Keys.ROM_DISPLAY_NAME, item.displayName);
            gameIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
            gameIntent.setAction("LOCATION_SHORTCUT");

            Bitmap bitmap;
            if (item.artBitmap != null) {
                bitmap = item.artBitmap.getBitmap();
            } else {
                bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.default_coverart);
            }

            if (bitmap != null) {
                int dimension = Math.min(bitmap.getWidth(), bitmap.getHeight());
                Bitmap croppedBitmap = ThumbnailUtils.extractThumbnail(bitmap, dimension, dimension);

                IconCompat icon = IconCompat.createWithBitmap(croppedBitmap);
                ShortcutInfoCompat shortcut = new ShortcutInfoCompat.Builder(this, item.md5)
                        .setIcon(icon)
                        .setIntent(gameIntent)
                        .setShortLabel(item.displayName)
                        .build();

                try {
                    ShortcutManagerCompat.requestPinShortcut(this, shortcut, null);
                } catch (java.lang.IllegalStateException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    @Override
    public void onGameSidebarAction(MenuItem menuItem)
    {
        final GalleryItem item = mSelectedItem;
        if( item == null || item.romUri == null)
            return;

        if (menuItem.getItemId() == R.id.menuItem_resume) {
            launchGameActivity( item.romUri,
                    item.zipUri,
                    item.md5, item.crc, item.headerName,
                    item.countryCode.getValue(), item.artPath, item.goodName, item.displayName, false,
                    false, false);
        } else if (menuItem.getItemId() == R.id.menuItem_start) {
            launchGameActivity(item.romUri,
                    item.zipUri,
                    item.md5, item.crc,
                    item.headerName, item.countryCode.getValue(), item.artPath,
                    item.goodName, item.displayName, true,
                    false, false);
        } else if (menuItem.getItemId() == R.id.menuItem_connectNetplayServer) {
            if (BuildConfig.RETRO64_PLAY_DISTRIBUTION) return;
            launchGameActivity(item.romUri,
                    item.zipUri,
                    item.md5, item.crc,
                    item.headerName, item.countryCode.getValue(), item.artPath,
                    item.goodName, item.displayName, true,
                    true, false);
        } else if (menuItem.getItemId() == R.id.menuItem_startNetplayServer) {
            if (BuildConfig.RETRO64_PLAY_DISTRIBUTION) return;
            launchGameActivity(item.romUri,
                    item.zipUri,
                    item.md5, item.crc,
                    item.headerName, item.countryCode.getValue(), item.artPath,
                    item.goodName, item.displayName, true,
                    true, true);
        } else if (menuItem.getItemId() == R.id.menuItem_settings) {
            tagForRefreshNeeded();
            ActivityHelper.startGamePrefsActivity( GalleryActivity.this, item.romUri,
                    item.md5, item.crc, item.headerName, item.goodName, item.displayName, item.countryCode.getValue());
        } else if (menuItem.getItemId() == R.id.menuItem_remove) {
            final CharSequence title = getText( R.string.confirm_title );
            final CharSequence message = getText( R.string.confirmRemoveFromLibrary_message );

            final ConfirmationDialog confirmationDialog =
                    ConfirmationDialog.newInstance(REMOVE_FROM_LIBRARY_DIALOG_ID, title.toString(), message.toString());

            final FragmentManager fm = getSupportFragmentManager();
            confirmationDialog.show(fm, STATE_REMOVE_FROM_LIBRARY_DIALOG);
        } else if (menuItem.getItemId() == R.id.retro64ChooseCover || menuItem.getItemId()==R.id.retro64ChooseBanner) {
            retro64ArtTarget=item.md5;retro64ArtIsBanner=menuItem.getItemId()==R.id.retro64ChooseBanner;
            retro64ArtPicker.launch("image/*");
        } else if (menuItem.getItemId() == R.id.menuItem_createShortcut) {
            createGameShortcut(item);
        }
    }

    @Override
    public void onPromptDialogClosed(int id, int which)
    {
        Log.i( "GalleryActivity", "onPromptDialogClosed" );

        if( which == DialogInterface.BUTTON_POSITIVE )
        {
            if(id == REMOVE_FROM_LIBRARY_DIALOG_ID && mSelectedItem != null)
            {
                mConfig.remove(mSelectedItem.md5);
                mConfig.save();
                mSelectedItem=null;
                retro64UpdateSelection();
                mDrawerLayout.closeDrawer( GravityCompat.START, false );
                refreshGridAsync();
            }

            if (id == CLEAR_SHADER_CACHE_DIALOG_ID) {
                FileUtil.deleteFolder(new File(mGlobalPrefs.shaderCacheDir));
            }
        }
    }

    public void onGalleryItemClick(GalleryItem item)
    {
        if(item==null||item.romUri==null)return;
        mSelectedItem = item;
        retro64UpdateSelection();
        
        retro64OpenGameMenu(item);
    }

    private void retro64OpenGameMenu(GalleryItem item)
    {

        // Show the game info sidebar
        mDrawerList.setVisibility(View.GONE);
        mGameSidebar.setVisibility(View.VISIBLE);
        mGameSidebar.scrollTo(0, 0);

        // Check if valid image
        if (retro64ArtPath(item,false)!=null && FileUtil.isFileImage(new File(retro64ArtPath(item,false)))) {
            // Set the cover art in the sidebar
            if(retro64ArtPath(item,false).equals(item.artPath)){
                item.loadBitmap(this);mGameSidebar.setImage(item.artBitmap);
            }else{
                android.graphics.drawable.BitmapDrawable custom=new android.graphics.drawable.BitmapDrawable(getResources(),retro64ArtPath(item,false));
                mGameSidebar.setImage(custom);
            }
        } else {
            mGameSidebar.setImage(null);
        }

        // Set the game title
        mGameSidebar.setTitle(item.displayName);


        // Restore the menu
        mGameSidebar.setActionHandler(GalleryActivity.this, R.menu.gallery_game_drawer);

        if (mAppData.isAndroidTv)
        {
            mGameSidebar.getMenu().removeItem(R.id.menuItem_createShortcut);
            mGameSidebar.reload();
        }

        // Open the navigation drawer
        mDrawerLayout.openDrawer(GravityCompat.START);

        mGameSidebar.requestFocus();
        mGameSidebar.setSelection(0);
    }

    public boolean onGalleryItemLongClick( GalleryItem item )
    {
        if (item == null || item.romUri == null) {
            return false;
        }

        launchGameActivity( item.romUri, item.zipUri,
            item.md5, item.crc, item.headerName, item.countryCode.getValue(),
            item.artPath, item.goodName, item.displayName, false, false, false );
        return true;
    }

    private void refreshRoms(final String searchUri, boolean searchZips, boolean downloadArt, boolean clearGallery, boolean searchSubdirectories,
                             boolean searchSingleFile)
    {
        // Don't let the activity sleep in the middle of scan
        getWindow().setFlags( WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON );

        mCacheRomInfoFragment.refreshRoms(searchUri, searchZips, !BuildConfig.RETRO64_PLAY_DISTRIBUTION && downloadArt, clearGallery, searchSubdirectories,
                searchSingleFile, mAppData, mGlobalPrefs);
    }

    void refreshGrid()
    {
        Log.i("GalleryActivity", "refreshGrid");

        //Reload global prefs
        mAppData = new AppData( this );
        mGlobalPrefs = new GlobalPrefs( this, mAppData );

        GalleryRefreshTask galleryRefreshTask = new GalleryRefreshTask(this, this, mGlobalPrefs, mSearchQuery, mConfig);
        
        galleryRefreshTask.generateGridItemsAndSaveConfig(mItemsCache, mAllItems, mRecentItemsCache);
        refreshGrid(mItemsCache, mRecentItemsCache);

        SyncProgramsJobService.syncProgramsForChannel(this, mAppData.getChannelId());
    }

    void refreshGridAsync()
    {
        Log.i("GalleryActivity", "refreshGridAsync");

        //Reload global prefs
        mAppData = new AppData( this );
        mGlobalPrefs = new GlobalPrefs( this, mAppData );

        GalleryRefreshTask galleryRefreshTask = new GalleryRefreshTask(this, this, mGlobalPrefs, mSearchQuery, mConfig);
        galleryRefreshTask.doInBackground();

        SyncProgramsJobService.syncProgramsForChannel(this, mAppData.getChannelId());
    }

    void reloadCacheAndRefreshGrid()
    {
        // This is called once ROM scan is finished, so no longer require the screen to remain on at this point
        getWindow().setFlags( 0, WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON );

        mConfig = new ConfigFile(mGlobalPrefs.romInfoCacheCfg);

        refreshGridAsync();
    }

    @Override
    public void onGalleryRefreshFinished(List<GalleryItem> items, List<GalleryItem> allItems, List<GalleryItem> recentItems)
    {
        mItemsCache = items;
        mAllItems = allItems;
        mRecentItemsCache = recentItems;
        runOnUiThread(() -> refreshGrid(mItemsCache, mRecentItemsCache));
    }

    synchronized void refreshGrid(List<GalleryItem> items, List<GalleryItem> recentItems)
    {
        if( retro64LibraryMode == 1 && mGlobalPrefs.isRecentShown && TextUtils.isEmpty(mSearchQuery) && recentItems.size() > 0 )
        {
            List<GalleryItem> combinedItems = new ArrayList<>();

            combinedItems.add( new GalleryItem( this, getString( R.string.galleryRecentlyPlayed ) ) );
            combinedItems.addAll( recentItems );

            combinedItems.add( new GalleryItem( this, getString( R.string.galleryLibrary ) ) );
            combinedItems.addAll( items );

            items = combinedItems;
        }

        // Allow the headings to take up the entire width of the layout
        final List<GalleryItem> finalItems = items;
        final GridLayoutManager layoutManager = new GridLayoutManager( this, galleryColumns );
        layoutManager.setSpanSizeLookup( new GridLayoutManager.SpanSizeLookup()
        {
            @Override
            public int getSpanSize( int position )
            {
                // Headings will take up every span (column) in the grid
                if( finalItems.get( position ).isHeading )
                    return galleryColumns;

                // Games will fit in a single column
                return 1;
            }
        } );

        mGridView.setLayoutManager( layoutManager );

        // Update the grid layout
        galleryMaxWidth = (int) (getResources().getDimension( R.dimen.galleryImageWidth ) * mGlobalPrefs.coverArtScale);
        galleryHalfSpacing = (int) getResources().getDimension( R.dimen.galleryHalfSpacing );
        galleryAspectRatio = galleryMaxWidth * 1.0f
                / getResources().getDimension( R.dimen.galleryImageHeight )/mGlobalPrefs.coverArtScale;

        int widthPixels = mDrawerLayout.getWidth();

        int width = widthPixels - galleryHalfSpacing * 2;
        width = Math.max(width, galleryHalfSpacing*4);
        galleryColumns = (int) Math
                .ceil( width * 1.0 / ( galleryMaxWidth + galleryHalfSpacing * 2 ) );
        galleryWidth = width / galleryColumns - galleryHalfSpacing * 2;

        if (retro64LibraryMode == 0)
        {
            int available=mGridView.getHeight();
            float density=getResources().getDisplayMetrics().density;
            if(available<=0)available=Math.round(getResources().getConfiguration().screenHeightDp*density*.38f);
            galleryAspectRatio=1.25f;
            galleryColumns=items.size()>3 && available>=Math.round(150*density)?2:1;
            int rowAvailable=available/galleryColumns-getResources().getDimensionPixelSize(R.dimen.galleryTextHeight)-galleryHalfSpacing*2;
            galleryWidth=Math.max(Math.round(58*density), Math.min((width-mGridView.getPaddingLeft()-mGridView.getPaddingRight())/3-galleryHalfSpacing*2,(int)(rowAvailable*galleryAspectRatio)));

            layoutManager.setOrientation(
                RecyclerView.HORIZONTAL);
        }
        else if (retro64LibraryMode == 1)
        {
            galleryColumns=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?5:3;
            galleryWidth=Math.max(1,(width-mGridView.getPaddingLeft()-mGridView.getPaddingRight())/galleryColumns-galleryHalfSpacing*2);
        }
        else if (retro64LibraryMode == 2)
        {
            galleryColumns = 1;
            galleryWidth = Math.min(
                galleryMaxWidth, width);
        }

        layoutManager.setSpanCount(
            Math.max(1, galleryColumns));


        mGridView.setFocusable(false);
        mGridView.setFocusableInTouchMode(false);

        List<GalleryItem> galleryItems = items;
        RecyclerView.Adapter previous=mGridView.getAdapter();
        mGridView.setAdapter( new GalleryItem.Adapter( this, items ) );
        if(previous instanceof GalleryItem.Adapter)((GalleryItem.Adapter)previous).dispose();
        retro64HeroItems.clear();java.util.HashSet<String> seen=new java.util.HashSet<>();for(GalleryItem candidate:galleryItems)if(candidate.romUri!=null&&seen.add(candidate.md5))retro64HeroItems.add(candidate);
        retro64HeroIndex=0;
        GalleryItem selected = null;
        for (GalleryItem candidate : galleryItems) {
            if (candidate.romUri == null) continue;
            if (selected == null) selected = candidate;
            if(mSelectedItem==null&&getSharedPreferences("retro64_ui",MODE_PRIVATE).getString("last_played","").equals(candidate.md5))selected=candidate;
            if (mSelectedItem != null && candidate.md5.equals(mSelectedItem.md5)) {selected=candidate;break;}
        }
        mSelectedItem=selected;
        retro64UpdateSelection();

        if (mGridView.getAdapter() != null) {
            mGridView.getAdapter().notifyDataSetChanged();
        }

        if(galleryItems.size() > 0) {
            findViewById(R.id.gallery_empty_icon).setVisibility(View.INVISIBLE);
        } else {
            findViewById(R.id.gallery_empty_icon).setVisibility(View.VISIBLE);
        }

        if (mGridView.getLayoutManager() != null) {
            mGridView.getLayoutManager().scrollToPosition(mCurrentVisiblePosition);
        }
        mCurrentVisiblePosition = 0;

        // We were asked to launch a game after a scan completes, so do it here
        if (!TextUtils.isEmpty(mLaunchGameAfterScan)) {
            launchGameOnCreation(mLaunchGameAfterScan, false);
        }
    }

    public void launchGameActivity( String romPath, String zipPath, String romMd5, String romCrc,
            String romHeaderName, byte romCountryCode, String romArtPath, String romGoodName, String romDisplayName,
            boolean isRestarting, boolean isNetplayEnabled, boolean isNetplayServer)
    {
        Log.i( "GalleryActivity", "launchGameActivity" );
        getSharedPreferences("retro64_ui",MODE_PRIVATE).edit().putString("last_played",romMd5).apply();

        // Make sure that the storage is accessible
        if( !ExtractAssetsOrCleanupTask.areAllAssetsPresent(SplashActivity.SOURCE_DIR, mAppData.coreSharedDataDir))
        {
            Log.e( "GalleryActivity", "SD Card not accessible" );
            Notifier.showToast( this, R.string.toast_sdInaccessible );

            mAppData.putAssetCheckNeeded(true);
            ActivityHelper.startSplashActivity(this);
            finishAffinity();
            return;
        }

        // Update the ConfigSection with the new value for lastPlayed
        final String lastPlayed = Integer.toString( (int) ( new Date().getTime() / 1000 ) );

        mConfig.put(romMd5, "lastPlayed", lastPlayed);
        mConfig.save();

        ///Drawer layout can be null if this method is called from onCreate
        if (mDrawerLayout != null) {
            //Close drawer without animation
            mDrawerLayout.closeDrawer(GravityCompat.START, false);
        }

        tagForRefreshNeeded();

        // Retain selected game while returning from gameplay.
        // Launch the game activity
        startGameActivity(romPath, zipPath, romMd5, romCrc, romHeaderName, romCountryCode,
                romArtPath, romGoodName, romDisplayName, isRestarting, isNetplayEnabled, isNetplayServer);
    }

    void startGameActivity(String romPath, String zipPath, String romMd5, String romCrc,
                                  String romHeaderName, byte romCountryCode, String romArtPath, String romGoodName, String romDisplayName,
                                  boolean doRestart, boolean isNetplayEnabled, boolean isNetplayServer) {
        Intent intent = new Intent(this, GameActivity.class);
        intent.putExtra( ActivityHelper.Keys.ROM_PATH, romPath );
        intent.putExtra( ActivityHelper.Keys.ZIP_PATH, zipPath );
        intent.putExtra( ActivityHelper.Keys.ROM_MD5, romMd5 );
        intent.putExtra( ActivityHelper.Keys.ROM_CRC, romCrc );
        intent.putExtra( ActivityHelper.Keys.ROM_HEADER_NAME, romHeaderName );
        intent.putExtra( ActivityHelper.Keys.ROM_COUNTRY_CODE, romCountryCode );
        intent.putExtra( ActivityHelper.Keys.ROM_ART_PATH, romArtPath );
        intent.putExtra( ActivityHelper.Keys.ROM_GOOD_NAME, romGoodName );
        intent.putExtra( ActivityHelper.Keys.ROM_DISPLAY_NAME, romDisplayName );
        intent.putExtra( ActivityHelper.Keys.DO_RESTART, doRestart );
        intent.putExtra( ActivityHelper.Keys.NETPLAY_ENABLED, !BuildConfig.RETRO64_PLAY_DISTRIBUTION && isNetplayEnabled );
        intent.putExtra( ActivityHelper.Keys.NETPLAY_SERVER, !BuildConfig.RETRO64_PLAY_DISTRIBUTION && isNetplayServer );
        mLaunchGame.launch(intent);
    }

    @Override
    public boolean onKey(View view, int i, KeyEvent keyEvent) {
        return false;
    }

    public void onOpenDrawerButtonClicked(View view)
    {
        mDrawerLayout.openDrawer(GravityCompat.START);
    }

    public void onFabRefreshRomsClick(View view)
    {
        Intent intent = new Intent(this, ScanRomsActivity.class);
        mLaunchScanRoms.launch(intent);
    }
}
