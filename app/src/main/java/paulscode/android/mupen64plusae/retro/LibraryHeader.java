package paulscode.android.mupen64plusae.retro;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ScrollView;

/** On narrow windows keep the controls scrollable and leave room for games and the bottom bar. */
public final class LibraryHeader extends ScrollView {
    public LibraryHeader(Context context,AttributeSet attrs){super(context,attrs);}
    @Override protected void onMeasure(int width,int height){
        if(MeasureSpec.getMode(height)!=MeasureSpec.UNSPECIFIED){
            int available=MeasureSpec.getSize(height);
            int reserve=StudioUi.dp(getContext(),190);
            if(getParent() instanceof android.view.ViewGroup){
                android.view.ViewGroup column=(android.view.ViewGroup)getParent();
                for(int i=0;i<column.getChildCount();i++){
                    View child=column.getChildAt(i);
                    if(child instanceof android.widget.FrameLayout && child.getVisibility()!=GONE &&
                        child.getLayoutParams().height>0)reserve+=child.getLayoutParams().height+StudioUi.dp(getContext(),14);
                }
            }
            int cap=Math.min(available,Math.max(StudioUi.dp(getContext(),64),available-reserve));
            height=MeasureSpec.makeMeasureSpec(cap,MeasureSpec.AT_MOST);
        }
        super.onMeasure(width,height);
    }
}
