package paulscode.android.mupen64plusae.retro;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.gms.ads.nativead.AdChoicesView;
import com.google.android.gms.ads.nativead.MediaView;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdView;

/** Native ad assets are rendered inside a dedicated, visibly marked SDK-owned view. */
public final class NativeAdCard {
    private static int dp(Context context,int value) {
        return Math.round(value*context.getResources().getDisplayMetrics().density);
    }
    private static TextView label(Context context,String text,int size,int color) {
        TextView view=new TextView(context);
        view.setText(text);view.setTextSize(size);view.setTextColor(color);
        return view;
    }
    public static NativeAdView create(Context context,NativeAd ad) {
        NativeAdView view=new NativeAdView(context);
        view.setBackgroundColor(0xff10231b);
        LinearLayout body=new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(context,5),dp(context,3),dp(context,5),dp(context,3));
        view.addView(body,new FrameLayout.LayoutParams(-1,-1));
        FrameLayout heading=new FrameLayout(context);
        TextView attribution=label(context,"Anúncio",10,Color.WHITE);
        attribution.setBackgroundColor(0xff44544b);
        attribution.setPadding(dp(context,4),0,dp(context,4),0);
        heading.addView(attribution,new FrameLayout.LayoutParams(-2,-2,Gravity.START|Gravity.CENTER_VERTICAL));
        AdChoicesView choices=new AdChoicesView(context);
        heading.addView(choices,new FrameLayout.LayoutParams(dp(context,18),dp(context,18),Gravity.END|Gravity.CENTER_VERTICAL));
        view.setAdChoicesView(choices);
        body.addView(heading,new LinearLayout.LayoutParams(-1,dp(context,18)));
        LinearLayout row=new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        body.addView(row,new LinearLayout.LayoutParams(-1,0,1));
        MediaView media=new MediaView(context);
        row.addView(media,new LinearLayout.LayoutParams(dp(context,120),dp(context,120)));
        view.setMediaView(media);
        if(ad.getMediaContent()!=null)media.setMediaContent(ad.getMediaContent());
        LinearLayout words=new LinearLayout(context);
        words.setPadding(dp(context,6),0,0,0);words.setOrientation(LinearLayout.VERTICAL);
        row.addView(words,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout headlineRow=new LinearLayout(context);
        headlineRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon=new ImageView(context);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if(ad.getIcon()!=null){icon.setImageDrawable(ad.getIcon().getDrawable());headlineRow.addView(icon,new LinearLayout.LayoutParams(dp(context,32),dp(context,32)));}else icon.setVisibility(View.GONE);
        TextView headline=label(context,ad.getHeadline(),14,Color.WHITE);
        headline.setMaxLines(2);headlineRow.addView(headline,new LinearLayout.LayoutParams(0,-2,1));
        words.addView(headlineRow,new LinearLayout.LayoutParams(-1,-2));
        TextView description=label(context,ad.getBody(),11,0xffd4eadf);
        description.setMaxLines(2);description.setVisibility(ad.getBody()==null?View.GONE:View.VISIBLE);
        words.addView(description,new LinearLayout.LayoutParams(-1,0,1));
        Button callToAction=new Button(context);callToAction.setAllCaps(false);callToAction.setTextSize(12);
        callToAction.setText(ad.getCallToAction());callToAction.setVisibility(ad.getCallToAction()==null?View.GONE:View.VISIBLE);
        words.addView(callToAction,new LinearLayout.LayoutParams(-1,dp(context,44)));
        view.setHeadlineView(headline);
        if(ad.getIcon()!=null)view.setIconView(icon);
        view.setBodyView(description);view.setCallToActionView(callToAction);
        view.setNativeAd(ad); // Ad SDK owns click and impression handling.
        return view;
    }
    private NativeAdCard() {}
}
