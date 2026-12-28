package paulscode.android.mupen64plusae.retro;

import java.io.File;
import java.io.IOException;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/** Local autosave naming and retention. An interrupted write must never replace a valid checkpoint. */
public final class AutoSaveFiles {
    private static final String MATCH="^\\d{4}-\\d{2}-\\d{2}-\\d{2}-\\d{2}-\\d{2}\\..*sav$";
    private AutoSaveFiles() {}
    public static File newPath(File directory,long now) {
        String stamp=new SimpleDateFormat("yyyy-MM-dd-HH-mm-ss.SSS",Locale.US).format(new Date(now));
        return new File(directory,stamp+".v2."+UUID.randomUUID()+".sav");
    }
    public static File marker(File file){return new File(file.getPath()+".complete");}
    public static boolean isComplete(File file){
        if(!file.isFile()||file.length()<=0||!file.getName().matches(MATCH))return false;
        // Legacy states did not have a marker. All new v2 files require one.
        if(!file.getName().contains(".v2."))return true;
        File mark=marker(file);
        if(!mark.isFile())return false;
        // Older v2 states used an empty marker; only accept that for the legacy filename.
        if(mark.length()==0)return file.getName().endsWith(".v2.sav");
        if(mark.length()>160)return false;
        try(FileInputStream in=new FileInputStream(mark)){
            byte[] bytes=new byte[(int)mark.length()];
            int offset=0;while(offset<bytes.length){int n=in.read(bytes,offset,bytes.length-offset);if(n<0)return false;offset+=n;}
            return new String(bytes,StandardCharsets.US_ASCII).equals(signature(file));
        }catch(IOException e){return false;}
    }
    public static boolean markComplete(File file)throws IOException{
        if(!file.isFile()||file.length()<=0)return false;
        File mark=marker(file),tmp=new File(mark.getPath()+".tmp");
        try{
            try(FileOutputStream out=new FileOutputStream(tmp)){out.write(signature(file).getBytes(StandardCharsets.US_ASCII));out.getFD().sync();}
            return tmp.renameTo(mark);
        }finally{if(tmp.isFile())tmp.delete();}
    }
    private static String signature(File file)throws IOException{
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            try(FileInputStream in=new FileInputStream(file)){byte[] data=new byte[65536];int n;while((n=in.read(data))!=-1)digest.update(data,0,n);}
            StringBuilder hex=new StringBuilder();for(byte b:digest.digest())hex.append(String.format(Locale.US,"%02x",b&255));
            return file.length()+":"+hex;
        }catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}
    }
    public static File[] completed(File directory){
        File[] files=directory.listFiles(AutoSaveFiles::isComplete);
        if(files==null)return new File[0];
        Arrays.sort(files,(a,b)->a.getName().compareTo(b.getName()));return files;
    }
    public static File latest(File directory){
        File[] files=completed(directory);return files.length==0?null:files[files.length-1];
    }
    public static void retain(File directory,int count){
        if(count<1)return; // turning autosaves off does not erase existing progress
        File[] files=completed(directory);
        for(int i=0;i<files.length-count;i++){
            if(files[i].delete())marker(files[i]).delete();
        }
    }
}
