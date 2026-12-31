package paulscode.android.mupen64plusae.retro;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** First-party contextual banners. No network requests or tracking until a user opens a link. */
public final class HouseBanner {
    private static final String[][] CAMPAIGNS={
        {"♪","Alemaodacapa no Spotify","Ouça o perfil do artista","https://promocards.byspotify.com/api/share/18ad50e5-592d-4018-93da-3658d053a543"},
        {"↗","Monetiza Brasil","Marketing digital e presença online","https://monetizabrasil.com.br"},
        {"</>","Fitowaylabs","Tecnologia, sites e soluções digitais","https://fitowaylabs.com.br"},
        {"♫","Reggae Roots","Cultura, música e vibrações positivas","https://reggaeroots.com.br"},
        {"▦","Mercado Agenda Livre","Agendamentos online para seu negócio","https://mercadoagendalivre.com.br"},
        {"◆","Fitowaylabs Academy","Aprenda e desenvolva suas habilidades","https://academy.fitowaylabs.com.br"}
    };
    private static final int[][] COLORS={{0xff086943,0xff001a14},{0xff087b9c,0xff10266c},{0xff073f78,0xff072b35},{0xff126838,0xff332510},{0xff58289a,0xff251545},{0xff0d7868,0xff11466b}};
    private final FrameLayout slot;private final Runnable onPremium;private final Handler handler=new Handler(Looper.getMainLooper());private int index;private boolean running;
    public HouseBanner(FrameLayout slot){this(slot,()->{});}
    public HouseBanner(FrameLayout slot,Runnable onPremium){this.slot=slot;this.onPremium=onPremium;index=(int)(System.currentTimeMillis()/15000%CAMPAIGNS.length);}
    private int dp(int n){return Math.round(n*slot.getResources().getDisplayMetrics().density);}
    public void start(){if(running)return;if(!PremiumClient.verifiedFreeForAds(slot.getContext())||!PrivacyGate.canRequestGoogleAds(slot.getContext())){hidePremium();return;}slot.setVisibility(View.VISIBLE);running=true;render();handler.postDelayed(tick,15000);}
    private void hidePremium(){stop();slot.setVisibility(View.GONE);onPremium.run();}
    public void stop(){running=false;handler.removeCallbacks(tick);slot.removeAllViews();slot.setVisibility(View.GONE);}
    private final Runnable tick=new Runnable(){public void run(){if(!running)return;if(!PremiumClient.verifiedFreeForAds(slot.getContext())||!PrivacyGate.canRequestGoogleAds(slot.getContext())){hidePremium();return;}index=(index+1)%CAMPAIGNS.length;render();handler.postDelayed(this,15000);}};
    private TextView text(String s,float size,int color,boolean bold){TextView v=new TextView(slot.getContext());v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setMaxLines(1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private void render(){
        Context c=slot.getContext();slot.removeAllViews();String[] campaign=CAMPAIGNS[index];LinearLayout row=new LinearLayout(c);row.setOrientation(0);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(9),dp(3),dp(9),dp(3));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,COLORS[index]);bg.setCornerRadius(dp(9));bg.setStroke(dp(1),0xff54cda1);row.setBackground(bg);
        TextView icon=text(campaign[0],23,index==2?0xffffd84b:Color.WHITE,true);icon.setGravity(Gravity.CENTER);row.addView(icon,new LinearLayout.LayoutParams(dp(42),-1));
        LinearLayout words=new LinearLayout(c);words.setOrientation(1);words.addView(text(campaign[1],14,Color.WHITE,true));words.addView(text(c.getResources().getConfiguration().screenWidthDp<400?"Promoção própria":campaign[2],10,0xffe8fff6,false));row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView label=text("Promoção própria ›",10,Color.WHITE,true);if(c.getResources().getConfiguration().screenWidthDp>=400)row.addView(label);else words.getChildAt(1).setContentDescription("Promoção própria");
        TextView close=text("×",20,Color.WHITE,true);close.setGravity(Gravity.CENTER);close.setContentDescription("Fechar promoção");row.addView(close,new LinearLayout.LayoutParams(dp(42),-1));close.setOnClickListener(v->stop());
        row.setContentDescription("Promoção própria: "+campaign[1]+". Abrir site.");row.setOnClickListener(v->{if(!PremiumClient.verifiedFreeForAds(c)||!PrivacyGate.canRequestGoogleAds(c)){hidePremium();return;}try{c.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(campaign[3])));}catch(Exception ignored){}});
        slot.addView(row,new FrameLayout.LayoutParams(-1,-1));
    }
}
