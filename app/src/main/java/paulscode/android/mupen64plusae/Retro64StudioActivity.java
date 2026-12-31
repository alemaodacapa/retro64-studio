package paulscode.android.mupen64plusae;

import android.app.Activity;
import paulscode.android.mupen64plusae.retro.StudioUi;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.Locale;
import org.json.JSONArray;
import paulscode.android.mupen64plusae.retro.AudioTrim;
import paulscode.android.mupen64plusae.retro.ImageStudio;
import paulscode.android.mupen64plusae.retro.StudioClipTrim;

/** Local media tools. Documents stay on the device; no media is uploaded. */
public class Retro64StudioActivity extends Activity {
    private static final int SELECT_MEDIA=101, SELECT_IMAGE=102, MAX_ITEMS=250;
    private final ArrayList<Uri> playlist=new ArrayList<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private int index=0, bg, fg, muted, accent, buttonBg, resumePosition;
    private boolean light,dragging,ready,autoPlay,exporting,shuffle,repeat;
    private VideoView player;
    private SeekBar seek;
    private TextView clock,status;
    private Button play,remove,share,trimVideo,trimAudio,extractAudio,premiumButton;
    private Spinner selector;
    private boolean updatingSelector;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String value,int size,int color){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(7),0,dp(7));return v;}
    private android.graphics.drawable.GradientDrawable panel(int fill,int stroke,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setOrientation(android.graphics.drawable.GradientDrawable.Orientation.TL_BR);d.setColors(new int[]{fill,fill});d.setCornerRadius(dp(radius));d.setStroke(dp(1),stroke);return d;}
    private Button button(String title,Runnable action){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(fg);b.setTextSize(14);b.setMinHeight(dp(48));b.setGravity(android.view.Gravity.CENTER);b.setIncludeFontPadding(false);b.setPadding(dp(5),dp(5),dp(5),dp(5));b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x3377ffaa),StudioUi.surface(this,light?0xfff0fbf5:0xff083426,buttonBg,light?0xff13815e:0xff1ea572,13),null));b.setOnClickListener(v->action.run());return b;}
    private void add(LinearLayout root,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);root.addView(v,p);}
    private void addRow(LinearLayout root,Button... buttons){LinearLayout row=new LinearLayout(this);for(Button b:buttons){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);row.addView(b,p);}add(root,row);}
    private void applyIcon(Button b,String name,int color){
        int id=switch(name){
            case "record"->R.drawable.retro64_icon_record;
            case "camera"->R.drawable.retro64_icon_camera;
            case "wave"->R.drawable.retro64_icon_wave;
            case "scissors"->R.drawable.retro64_icon_scissors;
            case "trim"->R.drawable.retro64_icon_trim;
            case "photo"->R.drawable.retro64_icon_photo;
            case "home"->R.drawable.retro64_icon_home;
            case "games"->R.drawable.retro64_icon_games;
            case "studio"->R.drawable.retro64_icon_studio;
            case "premium"->R.drawable.retro64_icon_premium;
            default->R.drawable.retro64_icon_media;
        };
        if(id!=0){android.graphics.drawable.Drawable d=getDrawable(id).mutate();d.setTint(color);int size=dp(b.getMinHeight()>=dp(88)?34:24);d.setBounds(0,0,size,size);b.setCompoundDrawables(null,d,null,null);b.setCompoundDrawablePadding(dp(5));}
    }
    private Button tile(String icon,String title,String detail,Runnable action){Button b=button(title+"\n"+detail,action);b.setMinHeight(dp(88));b.setGravity(android.view.Gravity.CENTER);applyIcon(b,icon,light?accent:switch(icon){
            case "record"->0xffff5054;case "camera","wave"->0xff25c6ff;
            case "trim"->0xffcb78ff;case "photo"->0xff72f93a;default->0xff18ffdb;});
        b.setMinHeight(dp(102));b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);b.setMaxLines(3);
        b.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);return b;}
    private void transport(Button b,int id){
        if(Integer.valueOf(id).equals(b.getTag()))return;
        b.setTag(id);b.setCompoundDrawablesWithIntrinsicBounds(0,id,0,0);
        b.setCompoundDrawableTintList(ColorStateList.valueOf(b.getCurrentTextColor()));
        b.setTextSize(0);b.setMinWidth(0);b.setPadding(0,0,0,0);
        if(b!=play)b.setBackgroundColor(0);
    }
    private void returnToLibrary(int mode){savePlayback();getSharedPreferences("retro64_ui",MODE_PRIVATE).edit().putInt("studio_return_mode",mode).apply();finish();}
    private void premium(){StudioUi.premium(this,()->paulscode.android.mupen64plusae.retro.PremiumClient.show(this,this::updatePremiumButton));}
    private void updatePremiumButton(){
        if(premiumButton==null||isFinishing()||isDestroyed())return;
        premiumButton.setText(BuildConfig.RETRO64_CLOSED_OFFLINE?"Conhecer o Premium":paulscode.android.mupen64plusae.retro.PremiumClient.active(this)?"Premium ativo • Gerenciar":
            paulscode.android.mupen64plusae.retro.PremiumClient.play()?"Ver opções no Google Play":
            paulscode.android.mupen64plusae.retro.PremiumClient.direct(this)?"Desbloquear por R$ 5,00":"Sobre Premium");
    }
    @Override protected void onResume(){super.onResume();updatePremiumButton();paulscode.android.mupen64plusae.retro.PremiumClient.refresh(this,this::updatePremiumButton);}
    private void unavailable(){paulscode.android.mupen64plusae.retro.StudioUi.dialog(this).setTitle("Capturar durante o jogo").setMessage("Abra um jogo em modo retrato e use os botões Vídeo, Áudio, Foto ou Recorte no cabeçalho. Após salvar, importe a captura aqui para editar.").setPositiveButton("OK",null).show();}
    @Override public void onCreate(Bundle state){
        prefs=getSharedPreferences("retro64_studio_local",MODE_PRIVATE);light=getSharedPreferences("retro64_ui", MODE_PRIVATE).getBoolean("light",false);
        setTheme(light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
        super.onCreate(state);
        bg=light?0xfff2f8f3:0xff010e08;fg=light?0xff142e23:0xfff1fff6;muted=light?0xff435b50:0xffbdd7c9;accent=light?0xff08795a:0xff14e68b;buttonBg=light?0xffe1f2e9:0xff042017;
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(light?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR):0);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(12),dp(12),dp(16));scroll.addView(root);
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(1);shell.setBackgroundColor(bg);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=new LinearLayout(this);footer.setOrientation(0);footer.setPadding(dp(6),dp(3),dp(6),dp(3));shell.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        setContentView(shell);
        if(Build.VERSION.SDK_INT>=30){shell.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());shell.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});shell.requestApplyInsets();}else shell.setFitsSystemWindows(true);
        TextView title=label("Retro64 Mini Studio",23,fg);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        android.graphics.drawable.Drawable mark=getDrawable(R.drawable.retro64_icon_studio).mutate();
        mark.setTint(accent);title.setCompoundDrawablesWithIntrinsicBounds(mark,null,null,null);
        title.setCompoundDrawablePadding(dp(10));add(root,title);
        LinearLayout tabs=new LinearLayout(this);tabs.setOrientation(0);add(root,tabs);
        for(String t:new String[]{"Mídia","Gravar","Editar","Converter"}){
            Button tab=button(t,()->{});LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,dp(48),1);tp.setMargins(dp(3),0,dp(3),0);tabs.addView(tab,tp);
            tab.setTag(t);tab.setMaxLines(1);tab.setAutoSizeTextTypeUniformWithConfiguration(9,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        LinearLayout mediaCard=new LinearLayout(this);mediaCard.setOrientation(1);mediaCard.setPadding(dp(12),dp(10),dp(12),dp(12));mediaCard.setBackground(StudioUi.surface(this,light?0xfff1fbf6:0xff07382a,light?0xffe2f1e8:0xff020f0a,accent,18));add(root,mediaCard);
        status=label("Minha playlist",19,fg);
        status.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        status.setMaxLines(2);status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        android.graphics.drawable.Drawable note=getDrawable(R.drawable.retro64_icon_note).mutate();
        note.setTint(light?accent:0xffad94ff);note.setBounds(0,0,dp(44),dp(44));
        status.setCompoundDrawables(note,null,null,null);status.setCompoundDrawablePadding(dp(12));add(mediaCard,status);
        add(mediaCard,button("＋ Adicionar mídia",()->pick(SELECT_MEDIA)));
        selector=new Spinner(this);add(mediaCard,selector);selector.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(!updatingSelector&&pos>=0&&pos<playlist.size()&&pos!=index){index=pos;resumePosition=0;load(true);}}public void onNothingSelected(AdapterView<?> p){}});
        player=new VideoView(this);mediaCard.addView(player,new LinearLayout.LayoutParams(-1,dp(150)));player.setVisibility(View.GONE);
        clock=label("00:00 / 00:00",15,muted);add(mediaCard,clock);
        seek=new SeekBar(this);seek.setProgressTintList(ColorStateList.valueOf(accent));seek.setThumbTintList(ColorStateList.valueOf(accent));add(mediaCard,seek);
        play=button("",()->{if(ready){if(player.isPlaying())player.pause();else player.start();}else if(!playlist.isEmpty())load(true);});
        play.setBackground(panel(accent,accent,24));play.setTextColor(light?0xffffffff:0xff052419);play.setContentDescription("Reproduzir ou pausar");
        Button mix=button("",()->{}),loop=button("",()->{});mix.setContentDescription("Ordem aleatória");loop.setContentDescription("Repetir faixa");
        mix.setOnClickListener(v->{shuffle=!shuffle;mix.setTextColor(shuffle?accent:fg);mix.setCompoundDrawableTintList(ColorStateList.valueOf(mix.getCurrentTextColor()));prefs.edit().putBoolean("shuffle",shuffle).apply();});loop.setOnClickListener(v->{repeat=!repeat;loop.setTextColor(repeat?accent:fg);loop.setCompoundDrawableTintList(ColorStateList.valueOf(loop.getCurrentTextColor()));prefs.edit().putBoolean("repeat",repeat).apply();});
        shuffle=prefs.getBoolean("shuffle",false);repeat=prefs.getBoolean("repeat",false);mix.setTextColor(shuffle?accent:fg);loop.setTextColor(repeat?accent:fg);
        Button back=button("",()->move(-1)),next=button("",()->move(1));
        back.setContentDescription("Anterior");next.setContentDescription("Próxima");
        transport(mix,R.drawable.retro64_icon_shuffle);transport(loop,R.drawable.retro64_icon_repeat);
        transport(back,R.drawable.retro64_icon_back);transport(next,R.drawable.retro64_icon_next);
        play.setBackground(panel(accent,accent,28));play.setTextColor(light?0xffffffff:0xff042017);
        transport(play,R.drawable.retro64_icon_play);
        addRow(mediaCard,mix,back,play,next,loop);
        remove=button("Retirar",this::removeCurrent);share=button("Compartilhar",()->{if(!playlist.isEmpty())shareUri(playlist.get(index));});addRow(mediaCard,remove,share);
        LinearLayout toolsCard=new LinearLayout(this);toolsCard.setOrientation(1);add(root,toolsCard);
        trimVideo=tile("scissors","Recortar vídeo","MP4",()->edit(false,false));trimAudio=tile("trim","Recortar áudio","WAV",()->edit(true,false));extractAudio=tile("wave","Extrair áudio","WAV · 48 kHz",()->edit(true,true));
        Button record=tile("record","Gravar tela","No jogo",this::unavailable),shot=tile("camera","Capturar tela","No jogo",this::unavailable),convert=tile("photo","Converter","JPG · PNG · WebP",()->pick(SELECT_IMAGE));
        addRow(toolsCard,record,shot,extractAudio);addRow(toolsCard,trimVideo,trimAudio,convert);
        LinearLayout premiumCard=new LinearLayout(this);premiumCard.setOrientation(1);premiumCard.setPadding(dp(12),dp(8),dp(12),dp(8));premiumCard.setBackground(StudioUi.surface(this,light?0xffdcffed:0xff004924,buttonBg,accent,18));add(root,premiumCard);
        TextView premiumHeading=label("Retro64 Studio Premium",20,fg);premiumHeading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        android.graphics.drawable.Drawable crown=getDrawable(R.drawable.retro64_icon_premium).mutate();crown.setTint(light?0xff8a6300:0xffffd441);crown.setBounds(0,0,dp(34),dp(34));premiumHeading.setCompoundDrawables(crown,null,null,null);premiumHeading.setCompoundDrawablePadding(dp(9));add(premiumCard,premiumHeading);
        add(premiumCard,label("Sem anúncios · Pagamento único",13,muted));
        premiumButton=button("Sobre Premium",this::premium);premiumButton.setBackground(panel(0xffffd34c,0xfff5c431,16));premiumButton.setTextColor(0xff251c00);add(premiumCard,premiumButton);updatePremiumButton();
        String[] navLabels={"Início","Jogos","Studio","Mídia","Premium"};
        String[] navIcons={"home","games","studio","media","premium"};
        Runnable[] navActions={()->returnToLibrary(0),()->returnToLibrary(1),()->scroll.smoothScrollTo(0,0),()->scroll.smoothScrollTo(0,mediaCard.getTop()),this::premium};
        for(int n=0;n<navLabels.length;n++){
            Button b=button(navLabels[n],navActions[n]);b.setTextSize(11);b.setMaxLines(1);b.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);b.setBackgroundColor(0);
            if(n==2){b.setBackground(StudioUi.surface(this,light?0xffcceedd:0xff0c4c32,light?0xffe9f7f0:0xff06281b,light?0xff23966b:0xff24d881,14));b.setTextColor(light?0xff115136:0xff61ffa5);}
            applyIcon(b,navIcons[n],n==4?(light?0xff765800:0xffffcf33):b.getCurrentTextColor());
            LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,dp(56),1);np.setMargins(dp(2),0,dp(2),0);footer.addView(b,np);
        }
        for(int i=0;i<tabs.getChildCount();i++){Button tab=(Button)tabs.getChildAt(i);final int section=i;tab.setOnClickListener(v->{for(int j=0;j<tabs.getChildCount();j++){Button b=(Button)tabs.getChildAt(j);b.setBackground(panel(j==section?accent:buttonBg,accent,20));b.setTextColor(j==section?(light?0xffffffff:0xff052419):fg);}if(section==0)scroll.smoothScrollTo(0,mediaCard.getTop());else if(section==1){scroll.smoothScrollTo(0,toolsCard.getTop());unavailable();}else if(section==2)scroll.smoothScrollTo(0,toolsCard.getTop());else pick(SELECT_IMAGE);});}Button first=(Button)tabs.getChildAt(0);first.setBackground(panel(accent,accent,20));first.setTextColor(light?0xffffffff:0xff052419);
        player.setOnPreparedListener(mp->{ready=true;int d=Math.max(1,player.getDuration());seek.setMax(d);if(resumePosition>0)player.seekTo(Math.min(resumePosition,d));if(autoPlay)player.start();});
        player.setOnCompletionListener(mp->{if(repeat){resumePosition=0;load(true);}else if(shuffle&&playlist.size()>1){int nextIndex=(index+1+new java.util.Random().nextInt(playlist.size()-1))%playlist.size();move(nextIndex-index);}else if(index+1<playlist.size())move(1);else savePlayback();});
        player.setOnErrorListener((mp,w,e)->{ready=false;autoPlay=false;status.setText("Não foi possível tocar o arquivo. Verifique a permissão ou o formato.");return true;});
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){dragging=true;}public void onStopTrackingTouch(SeekBar s){if(ready){player.seekTo(s.getProgress());resumePosition=s.getProgress();savePlayback();}dragging=false;}public void onProgressChanged(SeekBar s,int p,boolean user){}});
        restore();refreshSelector();if(!playlist.isEmpty())load(false);handler.post(tick);
    }
    private void pick(int request){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(request==SELECT_IMAGE?"image/*":"*/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        if(request==SELECT_MEDIA){i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","video/*"});i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);}
        try{startActivityForResult(i,request);}catch(Exception e){toast("Seletor de documentos indisponível.");}
    }
    private String name(Uri u){try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)return c.getString(0);}catch(Exception ignored){}return "Arquivo local";}
    private void refreshSelector(){
        updatingSelector=true;ArrayList<String> labels=new ArrayList<>();for(Uri u:playlist)labels.add(name(u));
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,labels);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);selector.setAdapter(a);if(!playlist.isEmpty())selector.setSelection(index,false);updatingSelector=false;
        boolean has=!playlist.isEmpty();remove.setEnabled(has);share.setEnabled(has);trimVideo.setEnabled(has&&!exporting);trimAudio.setEnabled(has&&!exporting);extractAudio.setEnabled(has&&!exporting);
    }
    private void restore(){
        try{JSONArray a=new JSONArray(prefs.getString("playlist","[]"));for(int i=0;i<a.length()&&i<MAX_ITEMS;i++){Uri u=Uri.parse(a.getString(i));boolean grant=false;for(android.content.UriPermission p:getContentResolver().getPersistedUriPermissions())if(p.isReadPermission()&&p.getUri().equals(u)){grant=true;break;}if(grant&&!playlist.contains(u))playlist.add(u);}}catch(Exception ignored){}
        // Restore by URI, not list index: a revoked SAF grant can shift the list.
        String previous=prefs.getString("selected_uri","");
        int saved=prefs.getInt("index",0);
        int found=previous.isEmpty()?-1:playlist.indexOf(Uri.parse(previous));
        index=found>=0?found:Math.max(0,Math.min(saved,playlist.size()-1));
        resumePosition=found>=0?Math.max(0,prefs.getInt("position",0)):0;
    }
    private void savePlayback(){
        if(ready){try{resumePosition=player.getCurrentPosition();}catch(Exception ignored){}}
        JSONArray arr=new JSONArray();for(Uri u:playlist)arr.put(u.toString());
        prefs.edit().putString("playlist",arr.toString()).putInt("index",index).putString("selected_uri",playlist.isEmpty()?"":playlist.get(index).toString()).putInt("position",resumePosition).apply();
    }
    private void move(int delta){if(playlist.isEmpty())return;index=(index+delta+playlist.size())%playlist.size();resumePosition=0;refreshSelector();load(true);}
    private void load(boolean autoplay){
        if(playlist.isEmpty())return;ready=false;autoPlay=autoplay;player.stopPlayback();Uri u=playlist.get(index);String mime;
        try{mime=getContentResolver().getType(u);}
        catch(SecurityException|IllegalArgumentException revoked){
            status.setText("Arquivo indisponível. Selecione a mídia novamente.");
            player.setVisibility(View.GONE);return;
        }
        player.setVisibility(View.VISIBLE);player.getLayoutParams().height=dp(mime!=null&&mime.startsWith("audio/")?1:150);player.requestLayout();status.setText(name(u)+" • "+(index+1)+"/"+playlist.size());player.setVideoURI(u);savePlayback();
    }
    private void removeCurrent(){if(playlist.isEmpty())return;paulscode.android.mupen64plusae.retro.StudioUi.dialog(this).setTitle("Retirar da playlist?").setMessage("O arquivo original não será excluído.").setNegativeButton("Cancelar",null).setPositiveButton("Retirar",(d,w)->{Uri removed=playlist.remove(index);ready=false;player.stopPlayback();try{getContentResolver().releasePersistableUriPermission(removed,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}index=Math.max(0,Math.min(index,playlist.size()-1));resumePosition=0;refreshSelector();if(playlist.isEmpty()){player.setVisibility(View.GONE);status.setText("Playlist vazia");clock.setText("00:00 / 00:00");seek.setProgress(0);}else load(false);savePlayback();}).show();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null)return;
        if(request==SELECT_IMAGE&&data.getData()!=null){ImageStudio.open(this,data.getData());return;}
        if(request!=SELECT_MEDIA)return;
        ArrayList<Uri> selected=new ArrayList<>();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)selected.add(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)selected.add(data.getData());
        int old=playlist.size(),failed=0;for(Uri u:selected){if(playlist.contains(u)||playlist.size()>=MAX_ITEMS)continue;try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);playlist.add(u);}catch(Exception e){failed++;}}
        if(playlist.size()>old){index=old;resumePosition=0;refreshSelector();load(true);}if(failed>0)toast(failed+" arquivo(s) não permitiram acesso permanente.");savePlayback();
    }
    private void edit(boolean audio,boolean full){
        if(exporting||playlist.isEmpty())return;if(Build.VERSION.SDK_INT<29){toast("Exportação exige Android 10+");return;}
        Uri uri=playlist.get(index);int duration=ready?player.getDuration():0;if(duration<=0){toast("Aguarde o carregamento do arquivo.");return;}
        if(full){runExport(uri,0,duration*1000L,true);return;}
        LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(dp(20),dp(8),dp(20),dp(8));
        EditText start=new EditText(this),end=new EditText(this);start.setHint("Início em segundos");end.setHint("Fim em segundos");start.setText("0");end.setText(String.format(Locale.ROOT,"%.3f",duration/1000.0));for(EditText e:new EditText[]{start,end}){e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);add(form,e);}
        AlertDialog dialog=paulscode.android.mupen64plusae.retro.StudioUi.dialog(this).setTitle(audio?"Recortar áudio WAV":"Recortar vídeo MP4").setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Exportar",null).create();dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{try{double x=Double.parseDouble(start.getText().toString().replace(',','.')),y=Double.parseDouble(end.getText().toString().replace(',','.'));if(!Double.isFinite(x)||!Double.isFinite(y)||x<0||y<=x||y>duration/1000.0+0.01)throw new IllegalArgumentException();dialog.dismiss();runExport(uri,Math.round(x*1000000),Math.round(y*1000000),audio);}catch(Exception e){toast("Informe um intervalo válido.");}}));dialog.show();
    }
    private void runExport(Uri uri,long start,long end,boolean audio){
        exporting=true;refreshSelector();if(ready)player.pause();status.setText("Exportando arquivo local…");
        new Thread(()->{try{Uri out=audio?AudioTrim.trim(getApplicationContext(),uri,start,end):StudioClipTrim.trim(getApplicationContext(),uri,start,end);runOnUiThread(()->{if(isFinishing()||isDestroyed())return;exporting=false;refreshSelector();status.setText("Exportação concluída");paulscode.android.mupen64plusae.retro.StudioUi.dialog(this).setTitle("Arquivo salvo").setMessage(audio?"Music/Retro64":"Movies/Retro64").setNegativeButton("Fechar",null).setPositiveButton("Compartilhar",(d,w)->shareUri(out)).show();});}catch(Exception e){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;exporting=false;refreshSelector();status.setText("Não foi possível exportar.");toast(e.getMessage()==null?"Formato não suportado.":e.getMessage());});}},"Retro64-export").start();
    }
    private void shareUri(Uri uri){try{String type=getContentResolver().getType(uri);Intent i=new Intent(Intent.ACTION_SEND).setType(type==null?"application/octet-stream":type).putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("Arquivo",uri));startActivity(Intent.createChooser(i,"Compartilhar"));}catch(Exception e){toast("Não foi possível compartilhar.");}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private final Runnable tick=new Runnable(){public void run(){if(ready){try{int p=player.getCurrentPosition(),d=player.getDuration();if(!dragging)seek.setProgress(p);clock.setText(time(p)+" / "+time(d));transport(play,player.isPlaying()?R.drawable.retro64_icon_pause:R.drawable.retro64_icon_play);}catch(Exception ignored){}}handler.postDelayed(this,300);}};
    private String time(int ms){int s=Math.max(0,ms)/1000;return String.format(Locale.ROOT,"%02d:%02d",s/60,s%60);}
    @Override protected void onPause(){super.onPause();autoPlay=false;savePlayback();if(ready)player.pause();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);player.stopPlayback();super.onDestroy();}
}
