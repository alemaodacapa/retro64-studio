package paulscode.android.mupen64plusae;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.Locale;

public class Retro64StudioActivity extends Activity {
    private final ArrayList<Uri> playlist = new ArrayList<>();
    private int index = 0;
    private VideoView player;
    private SeekBar seek;
    private TextView clock, status;
    private Button play;
    private boolean dragging, ready;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView label(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); t.setPadding(0,dp(8),0,dp(8)); return t;
    }
    private Button button(String title, Runnable action) {
        Button b = new Button(this); b.setText(title); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff283444)); b.setOnClickListener(v -> action.run()); return b;
    }
    private void add(LinearLayout root, View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(8); root.addView(v,p);
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff141925); getWindow().setNavigationBarColor(0xff141925);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(0xff141925);
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(20),dp(16),dp(20),dp(20)); scroll.addView(root); setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
            root.setPadding(dp(20)+bars.left,dp(16)+bars.top,dp(20)+bars.right,dp(20)+bars.bottom);
            return insets;
        });
        if(android.os.Build.VERSION.SDK_INT<30) { scroll.setOnApplyWindowInsetsListener(null); scroll.setFitsSystemWindows(true); }
        scroll.requestApplyInsets();
        add(root,label("RETRO64 • MINI STUDIO",18,0xff64dfc5));
        add(root,label("Retro64 Player",30,Color.WHITE));
        View divider=new View(this); divider.setBackgroundColor(0xff64dfc5); root.addView(divider,new LinearLayout.LayoutParams(-1,dp(2)));
        status=label("Escolha suas músicas ou vídeos locais",16,0xffcbd5e1); add(root,status);
        add(root,button("Abrir músicas / MP4",()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("*/*"); i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","video/*"}); i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true); i.addCategory(Intent.CATEGORY_OPENABLE); startActivityForResult(i,101);
        }));
        player=new VideoView(this); root.addView(player,new LinearLayout.LayoutParams(-1,dp(200))); player.setVisibility(View.GONE);
        seek=new SeekBar(this); seek.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff64dfc5)); seek.setThumbTintList(android.content.res.ColorStateList.valueOf(0xff64dfc5)); add(root,seek);
        clock=label("00:00 / 00:00",16,Color.WHITE); add(root,clock);
        LinearLayout row=new LinearLayout(this); add(root,row);
        play=button("Reproduzir",()->{if(!ready)return; if(player.isPlaying())player.pause();else player.start();});
        Button[] controls={button("Anterior",()->move(-1)),play,button("Próximo",()->move(1))};
        for(Button b:controls){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);row.addView(b,p);}
        add(root,label("Arquivos do seu aparelho • player independente do jogo",14,0xffcbd5e1));
        add(root,button("Voltar à coleção",this::finish));
        player.setOnPreparedListener(mp->{ready=true;seek.setMax(Math.max(1,player.getDuration()));player.start();});
        player.setOnCompletionListener(mp->{if(index+1<playlist.size())move(1);});
        player.setOnErrorListener((mp,w,e)->{ready=false;status.setText("Formato não suportado pelo player Android");return true;});
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){dragging=true;}
            public void onStopTrackingTouch(SeekBar s){if(ready)player.seekTo(s.getProgress());dragging=false;}
            public void onProgressChanged(SeekBar s,int p,boolean user){}
        });
        handler.post(tick);
    }
    private final Runnable tick=new Runnable(){public void run(){
        if(ready){int p=player.getCurrentPosition(),d=player.getDuration();if(!dragging)seek.setProgress(p);clock.setText(time(p)+" / "+time(d));play.setText(player.isPlaying()?"Pausar":"Reproduzir");}
        handler.postDelayed(this,300);
    }};
    private String time(int ms){int s=Math.max(0,ms)/1000;return String.format(Locale.ROOT,"%02d:%02d",s/60,s%60);}
    private void move(int delta){if(playlist.isEmpty())return;index=(index+delta+playlist.size())%playlist.size();load();}
    private void load(){ready=false;Uri uri=playlist.get(index);player.stopPlayback();player.setVisibility(View.VISIBLE);status.setText("Arquivo "+(index+1)+" de "+playlist.size());player.setVideoURI(uri);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=101||result!=RESULT_OK||data==null)return;playlist.clear();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)playlist.add(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)playlist.add(data.getData());index=0;if(!playlist.isEmpty())load();}
    @Override protected void onPause(){super.onPause();if(ready)player.pause();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);player.stopPlayback();super.onDestroy();}
}
