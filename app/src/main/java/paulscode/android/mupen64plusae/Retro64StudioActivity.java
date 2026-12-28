package paulscode.android.mupen64plusae;

import android.app.Activity;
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
    private boolean light,dragging,ready,autoPlay,exporting;
    private VideoView player;
    private SeekBar seek;
    private TextView clock,status;
    private Button play,remove,share,trimVideo,trimAudio,extractAudio;
    private Spinner selector;
    private boolean updatingSelector;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String value,int size,int color){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(7),0,dp(7));return v;}
    private Button button(String title,Runnable action){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(fg);b.setMinHeight(dp(46));b.setBackgroundTintList(ColorStateList.valueOf(buttonBg));b.setOnClickListener(v->action.run());return b;}
    private void add(LinearLayout root,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);root.addView(v,p);}
    private void addRow(LinearLayout root,Button... buttons){LinearLayout row=new LinearLayout(this);for(Button b:buttons){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);row.addView(b,p);}add(root,row);}
    @Override public void onCreate(Bundle state){
        prefs=getSharedPreferences("retro64_studio_local",MODE_PRIVATE);light=getSharedPreferences("retro64_ui", MODE_PRIVATE).getBoolean("light",false);
        setTheme(light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
        super.onCreate(state);
        bg=light?0xffebf1f0:0xff141925;fg=light?0xff172b2a:0xfff4f8fa;muted=light?0xff425b5a:0xffcbd5e1;accent=light?0xff087963:0xff64dfc5;buttonBg=light?0xffd1e5de:0xff283444;
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(light?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR):0);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(16),dp(18),dp(20));scroll.addView(root);setContentView(scroll);
        if(Build.VERSION.SDK_INT>=30){scroll.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());root.setPadding(dp(18)+bars.left,dp(16)+bars.top,dp(18)+bars.right,dp(20)+bars.bottom);return insets;});scroll.requestApplyInsets();}else scroll.setFitsSystemWindows(true);
        add(root,label("RETRO64 • MINI STUDIO",18,accent));
        addRow(root,button("Voltar",this::finish),button(light?"Modo escuro":"Modo claro",()->{savePlayback();getSharedPreferences("retro64_ui", MODE_PRIVATE).edit().putBoolean("light",!light).apply();recreate();}));
        add(root,label("Minha playlist",26,fg));status=label("Escolha arquivos de música ou vídeo do aparelho",15,muted);add(root,status);
        add(root,button("Adicionar músicas / vídeos",()->pick(SELECT_MEDIA)));
        selector=new Spinner(this);add(root,selector);selector.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(!updatingSelector&&pos>=0&&pos<playlist.size()&&pos!=index){index=pos;resumePosition=0;load(true);}}public void onNothingSelected(AdapterView<?> p){}});
        player=new VideoView(this);root.addView(player,new LinearLayout.LayoutParams(-1,dp(190)));player.setVisibility(View.GONE);
        seek=new SeekBar(this);seek.setProgressTintList(ColorStateList.valueOf(accent));seek.setThumbTintList(ColorStateList.valueOf(accent));add(root,seek);
        clock=label("00:00 / 00:00",16,fg);add(root,clock);
        play=button("Reproduzir",()->{if(ready){if(player.isPlaying())player.pause();else player.start();}else if(!playlist.isEmpty())load(true);});
        addRow(root,button("Anterior",()->move(-1)),play,button("Próximo",()->move(1)));
        remove=button("Retirar da lista",this::removeCurrent);share=button("Compartilhar",()->{if(!playlist.isEmpty())shareUri(playlist.get(index));});addRow(root,remove,share);
        add(root,label("Edição e exportação",23,fg));
        trimVideo=button("Recortar vídeo MP4",()->edit(false,false));trimAudio=button("Recortar áudio WAV",()->edit(true,false));extractAudio=button("Extrair áudio WAV 48 kHz estéreo",()->edit(true,true));
        add(root,trimVideo);add(root,trimAudio);add(root,extractAudio);
        add(root,button("Recortar, converter ou comprimir imagem",()->pick(SELECT_IMAGE)));
        add(root,label("MP4: começa no quadro-chave anterior. WAV: PCM de 16 bits, estéreo, 48 kHz. Exportações são salvas em Movies, Music ou Pictures/Retro64.",13,muted));
        player.setOnPreparedListener(mp->{ready=true;int d=Math.max(1,player.getDuration());seek.setMax(d);if(resumePosition>0)player.seekTo(Math.min(resumePosition,d));if(autoPlay)player.start();});
        player.setOnCompletionListener(mp->{if(index+1<playlist.size())move(1);else savePlayback();});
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
        index=Math.max(0,Math.min(prefs.getInt("index",0),playlist.size()-1));resumePosition=Math.max(0,prefs.getInt("position",0));
    }
    private void savePlayback(){
        if(ready){try{resumePosition=player.getCurrentPosition();}catch(Exception ignored){}}
        JSONArray arr=new JSONArray();for(Uri u:playlist)arr.put(u.toString());
        prefs.edit().putString("playlist",arr.toString()).putInt("index",index).putInt("position",resumePosition).apply();
    }
    private void move(int delta){if(playlist.isEmpty())return;index=(index+delta+playlist.size())%playlist.size();resumePosition=0;refreshSelector();load(true);}
    private void load(boolean autoplay){
        if(playlist.isEmpty())return;ready=false;autoPlay=autoplay;player.stopPlayback();player.setVisibility(View.VISIBLE);Uri u=playlist.get(index);status.setText(name(u)+" • "+(index+1)+"/"+playlist.size());player.setVideoURI(u);savePlayback();
    }
    private void removeCurrent(){if(playlist.isEmpty())return;new AlertDialog.Builder(this).setTitle("Retirar da playlist?").setMessage("O arquivo original não será excluído.").setNegativeButton("Cancelar",null).setPositiveButton("Retirar",(d,w)->{Uri removed=playlist.remove(index);ready=false;player.stopPlayback();try{getContentResolver().releasePersistableUriPermission(removed,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}index=Math.max(0,Math.min(index,playlist.size()-1));resumePosition=0;refreshSelector();if(playlist.isEmpty()){player.setVisibility(View.GONE);status.setText("Playlist vazia");clock.setText("00:00 / 00:00");seek.setProgress(0);}else load(false);savePlayback();}).show();}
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
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(audio?"Recortar áudio WAV":"Recortar vídeo MP4").setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Exportar",null).create();dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{try{double x=Double.parseDouble(start.getText().toString().replace(',','.')),y=Double.parseDouble(end.getText().toString().replace(',','.'));if(!Double.isFinite(x)||!Double.isFinite(y)||x<0||y<=x||y>duration/1000.0+0.01)throw new IllegalArgumentException();dialog.dismiss();runExport(uri,Math.round(x*1000000),Math.round(y*1000000),audio);}catch(Exception e){toast("Informe um intervalo válido.");}}));dialog.show();
    }
    private void runExport(Uri uri,long start,long end,boolean audio){
        exporting=true;refreshSelector();if(ready)player.pause();status.setText("Exportando arquivo local…");
        new Thread(()->{try{Uri out=audio?AudioTrim.trim(getApplicationContext(),uri,start,end):StudioClipTrim.trim(getApplicationContext(),uri,start,end);runOnUiThread(()->{if(isFinishing()||isDestroyed())return;exporting=false;refreshSelector();status.setText("Exportação concluída");new AlertDialog.Builder(this).setTitle("Arquivo salvo").setMessage(audio?"Music/Retro64":"Movies/Retro64").setNegativeButton("Fechar",null).setPositiveButton("Compartilhar",(d,w)->shareUri(out)).show();});}catch(Exception e){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;exporting=false;refreshSelector();status.setText("Não foi possível exportar.");toast(e.getMessage()==null?"Formato não suportado.":e.getMessage());});}},"Retro64-export").start();
    }
    private void shareUri(Uri uri){try{String type=getContentResolver().getType(uri);Intent i=new Intent(Intent.ACTION_SEND).setType(type==null?"application/octet-stream":type).putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("Arquivo",uri));startActivity(Intent.createChooser(i,"Compartilhar"));}catch(Exception e){toast("Não foi possível compartilhar.");}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private final Runnable tick=new Runnable(){public void run(){if(ready){try{int p=player.getCurrentPosition(),d=player.getDuration();if(!dragging)seek.setProgress(p);clock.setText(time(p)+" / "+time(d));play.setText(player.isPlaying()?"Pausar":"Reproduzir");}catch(Exception ignored){}}handler.postDelayed(this,300);}};
    private String time(int ms){int s=Math.max(0,ms)/1000;return String.format(Locale.ROOT,"%02d:%02d",s/60,s%60);}
    @Override protected void onPause(){super.onPause();savePlayback();if(ready)player.pause();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);player.stopPlayback();super.onDestroy();}
}
