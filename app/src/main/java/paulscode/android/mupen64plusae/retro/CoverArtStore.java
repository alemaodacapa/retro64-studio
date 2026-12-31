package paulscode.android.mupen64plusae.retro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Per-ROM cover/banner storage. Never changes or uploads the source image. */
public final class CoverArtStore {
    private CoverArtStore(){}
    public static File file(Context context,String md5,boolean banner){
        if(md5==null||!md5.matches("(?i)[a-f0-9]{32}"))return null;
        return new File(new File(context.getFilesDir(),"retro64-art"), md5.toLowerCase(java.util.Locale.ROOT)+(banner?"-banner.png":"-cover.png"));
    }
    public static void write(Context context,String md5,boolean banner,Uri uri)throws IOException{
        File target=file(context,md5,banner);
        if(target==null||uri==null)throw new IOException("Imagem inválida");
        File dir=target.getParentFile();
        if(!dir.isDirectory()&&!dir.mkdirs()&&!dir.isDirectory())throw new IOException("Pasta indisponível");
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        try(InputStream stream=context.getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(stream,null,options);}
        if(options.outWidth<=0||options.outHeight<=0)throw new IOException("Imagem inválida");
        options.inSampleSize=1;
        while(options.outWidth/options.inSampleSize>1400||options.outHeight/options.inSampleSize>1400)options.inSampleSize*=2;
        options.inJustDecodeBounds=false;
        Bitmap bitmap;
        try(InputStream stream=context.getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(stream,null,options);}
        if(bitmap==null)throw new IOException("Imagem inválida");
        File tmp=null;
        try{
            tmp=File.createTempFile("cover-", ".tmp",dir);
            try(FileOutputStream out=new FileOutputStream(tmp)){
                if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Falha ao salvar imagem");
                out.getFD().sync();
            }
            // Same directory, atomic replacement on Android's private storage.
            if(!tmp.renameTo(target))throw new IOException("Falha ao salvar imagem");
        }finally{
            bitmap.recycle();
            if(tmp!=null&&tmp.exists())tmp.delete();
        }
    }
    public static boolean clear(Context c,String md5){
        File target=file(c,md5,false);
        return target!=null&&(!target.exists()||target.delete());
    }
}
