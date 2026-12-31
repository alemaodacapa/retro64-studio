package paulscode.android.mupen64plusae.retro;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;

/** Edits user-selected images locally. Exports exact pixel dimensions and optional byte cap. */
public final class ImageStudio {
    public static void open(Activity a,Uri u){
        try{
            BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            try(InputStream in=a.getContentResolver().openInputStream(u)){BitmapFactory.decodeStream(in,null,bounds);}
            if(bounds.outWidth<=0||bounds.outHeight<=0)throw new IOException("Imagem inválida");
            BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=1;while(Math.max(bounds.outWidth,bounds.outHeight)/opt.inSampleSize>2048)opt.inSampleSize*=2;
            Bitmap input;try(InputStream in=a.getContentResolver().openInputStream(u)){input=BitmapFactory.decodeStream(in,null,opt);}
            if(input==null)throw new IOException("Imagem inválida");
            show(a,input);
        }catch(Exception e){Toast.makeText(a,e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    static int dp(Activity a,int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    static EditText num(Activity a,String hint,String def){EditText x=new EditText(a);x.setHint(hint);x.setText(def);x.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);return x;}
    public static void showCapture(Activity a,Bitmap src){show(a,src,true);}
    static void show(Activity a,Bitmap src){show(a,src,false);}
    static void show(Activity a,Bitmap src,boolean capture){
        ScrollView scroll=new ScrollView(a);LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(a,14),dp(a,12),dp(a,14),dp(a,12));scroll.addView(l);
        TextView info=new TextView(a);info.setText("Arraste as alças brancas para recortar. A exportação respeita a largura e altura selecionadas.");l.addView(info);
        CropView crop=new CropView(a,src);l.addView(crop,new LinearLayout.LayoutParams(-1,dp(a,290)));
        LinearLayout row=new LinearLayout(a);Button square=new Button(a);square.setText("Quadrado");square.setOnClickListener(v->crop.square());Button reset=new Button(a);reset.setText("Imagem inteira");reset.setOnClickListener(v->crop.reset());row.addView(square,new LinearLayout.LayoutParams(0,-2,1));row.addView(reset,new LinearLayout.LayoutParams(0,-2,1));l.addView(row);
        TextView size=new TextView(a);size.setText("Dimensões de saída em pixels (0 = tamanho do recorte)");l.addView(size);LinearLayout dims=new LinearLayout(a);EditText w=num(a,"Largura",capture?"0":"1400"),h=num(a,"Altura",capture?"0":"1400");dims.addView(w,new LinearLayout.LayoutParams(0,-2,1));dims.addView(h,new LinearLayout.LayoutParams(0,-2,1));l.addView(dims);
        Spinner fmt=new Spinner(a);fmt.setAdapter(new ArrayAdapter<String>(a,android.R.layout.simple_spinner_dropdown_item,new String[]{"JPEG (.jpg)","PNG (.png)","WebP (.webp)"}));l.addView(fmt);
        EditText max=num(a,"Limite em MB (0=sem limite)","2");l.addView(max);TextView cap=new TextView(a);cap.setText("JPEG/WebP ajustam a qualidade. PNG não possui controle de qualidade. Se o limite não for possível nas dimensões escolhidas, o arquivo não é exportado.");l.addView(cap);
        AlertDialog d=paulscode.android.mupen64plusae.retro.StudioUi.dialog(a).setTitle(capture?"Recorte da captura":"Estúdio de Imagem").setView(scroll).setNegativeButton("Cancelar",null).setPositiveButton("Exportar",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            try{int width=Integer.parseInt(w.getText().toString()),height=Integer.parseInt(h.getText().toString());double m=Double.parseDouble(max.getText().toString());Rect region=crop.pixels();if(width==0)width=region.width();if(height==0)height=region.height();if(width<1||height<1||width>4096||height>4096||(long)width*height>8_388_608||!Double.isFinite(m)||m<0||m>100)throw new Exception("Dimensões de 1 a 4096 px ou limite inválido");int f=fmt.getSelectedItemPosition();Rect r=crop.pixels();final int outW=width,outH=height;d.dismiss();new Thread(()->{try{Uri result=export(a,src,r,outW,outH,f,(long)(m*1_000_000));a.runOnUiThread(()->{if(!a.isFinishing())paulscode.android.mupen64plusae.retro.StudioUi.dialog(a).setTitle("Imagem exportada").setMessage("Salva em Pictures/Retro64").setNegativeButton("Fechar",null).setPositiveButton("Compartilhar",(di,wi)->share(a,result)).show();});}catch(Exception e){a.runOnUiThread(()->Toast.makeText(a,"Não exportado: "+e.getMessage(),Toast.LENGTH_LONG).show());}},"RetroImage").start();}catch(Exception e){Toast.makeText(a,e.getMessage(),Toast.LENGTH_LONG).show();}
        }));d.show();
    }
    public static Uri export(Activity a,Bitmap src,Rect r,int w,int h,int fmt,long cap)throws Exception{
        if(Build.VERSION.SDK_INT<29)throw new IOException("Exportação em armazenamento compartilhado exige Android 10+");
        Bitmap piece=Bitmap.createBitmap(src,r.left,r.top,r.width(),r.height());Bitmap scaled=Bitmap.createScaledBitmap(piece,w,h,true);Bitmap result=scaled;
        if(fmt==0){result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(result);c.drawColor(Color.WHITE);c.drawBitmap(scaled,0,0,null);}
        Bitmap.CompressFormat type=fmt==0?Bitmap.CompressFormat.JPEG:fmt==1?Bitmap.CompressFormat.PNG:Build.VERSION.SDK_INT>=30?Bitmap.CompressFormat.WEBP_LOSSY:Bitmap.CompressFormat.WEBP;
        byte[] data=null;int quality=95;
        while(quality>=5){ByteArrayOutputStream buf=new ByteArrayOutputStream();if(!result.compress(type,quality,buf))throw new IOException("Falha na compressão");data=buf.toByteArray();if(cap==0||data.length<=cap)break;if(fmt==1)throw new IOException("PNG excede limite; use JPEG/WebP");quality-=5;}
        if(data==null||cap>0&&data.length>cap)throw new IOException("Limite não atingido; aumente os MB ou reduza as dimensões");
        String[] ext={"jpg","png","webp"};String[] mime={"image/jpeg","image/png","image/webp"};
        ContentValues v=new ContentValues();v.put(MediaStore.Images.Media.DISPLAY_NAME,"Retro64-"+w+"x"+h+"-"+System.currentTimeMillis()+"."+ext[fmt]);v.put(MediaStore.Images.Media.MIME_TYPE,mime[fmt]);v.put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/Retro64");v.put(MediaStore.Images.Media.IS_PENDING,1);
        Uri uri=a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new IOException("Armazenamento indisponível");
        try{try(OutputStream out=a.getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Armazenamento indisponível");out.write(data);}v.clear();v.put(MediaStore.Images.Media.IS_PENDING,0);if(a.getContentResolver().update(uri,v,null,null)!=1)throw new IOException("Falha ao finalizar exportação");}catch(Exception e){a.getContentResolver().delete(uri,null,null);throw e;}
        return uri;
    }
    private static void share(Activity a,Uri u){String type=a.getContentResolver().getType(u);Intent i=new Intent(Intent.ACTION_SEND).setType(type==null?"image/*":type).putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("Imagem",u));a.startActivity(Intent.createChooser(i,"Compartilhar imagem"));}
    static class CropView extends View {
        Bitmap b;Paint p=new Paint(3);RectF image=new RectF(),crop=new RectF(0,0,1,1);float lastX,lastY;int handle;
        CropView(Activity a,Bitmap b){super(a);this.b=b;}
        void reset(){crop.set(0,0,1,1);invalidate();}
        void square(){float ratio=(float)b.getWidth()/b.getHeight();if(ratio>1){float w=1/ratio;crop.set((1-w)/2,0,(1+w)/2,1);}else{crop.set(0,(1-ratio)/2,1,(1+ratio)/2);}invalidate();}
        Rect pixels(){int w=b.getWidth(),h=b.getHeight();int l=Math.max(0,Math.min(w-1,Math.round(crop.left*w))),t=Math.max(0,Math.min(h-1,Math.round(crop.top*h)));return new Rect(l,t,Math.max(l+1,Math.min(w,Math.round(crop.right*w))),Math.max(t+1,Math.min(h,Math.round(crop.bottom*h))));}
        RectF box(){return new RectF(image.left+crop.left*image.width(),image.top+crop.top*image.height(),image.left+crop.right*image.width(),image.top+crop.bottom*image.height());}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float f=Math.min((float)getWidth()/b.getWidth(),(float)getHeight()/b.getHeight());float w=b.getWidth()*f,h=b.getHeight()*f;image.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);p.setColor(Color.WHITE);c.drawBitmap(b,null,image,p);RectF r=box();p.setColor(0x99000000);c.drawRect(image.left,image.top,image.right,r.top,p);c.drawRect(image.left,r.bottom,image.right,image.bottom,p);c.drawRect(image.left,r.top,r.left,r.bottom,p);c.drawRect(r.right,r.top,image.right,r.bottom,p);p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawRect(r,p);p.setStyle(Paint.Style.FILL);for(float x:new float[]{r.left,r.right})for(float y:new float[]{r.top,r.bottom})c.drawCircle(x,y,10,p);}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){float x=e.getX(),y=e.getY();RectF r=box();if(e.getAction()==MotionEvent.ACTION_DOWN){getParent().requestDisallowInterceptTouchEvent(true);lastX=x;lastY=y;handle=0;float best=55;float[][] pts={{r.left,r.top},{r.right,r.top},{r.left,r.bottom},{r.right,r.bottom}};for(int i=0;i<4;i++){float d=(float)Math.hypot(x-pts[i][0],y-pts[i][1]);if(d<best){best=d;handle=i+1;}}return true;}if(e.getAction()==MotionEvent.ACTION_MOVE){float dx=(x-lastX)/Math.max(1,image.width()),dy=(y-lastY)/Math.max(1,image.height());lastX=x;lastY=y;
            if(handle==0){dx=Math.max(-crop.left,Math.min(1-crop.right,dx));dy=Math.max(-crop.top,Math.min(1-crop.bottom,dy));crop.offset(dx,dy);}else{if(handle==1||handle==3)crop.left=Math.max(0,Math.min(crop.right-.05f,crop.left+dx));else crop.right=Math.min(1,Math.max(crop.left+.05f,crop.right+dx));if(handle<=2)crop.top=Math.max(0,Math.min(crop.bottom-.05f,crop.top+dy));else crop.bottom=Math.min(1,Math.max(crop.top+.05f,crop.bottom+dy));}invalidate();return true;}
            if(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL)getParent().requestDisallowInterceptTouchEvent(false);return true;}
    }
}
