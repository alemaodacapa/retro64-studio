package paulscode.android.mupen64plusae.retro;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
public final class AutoSaveFilesTest {
    private static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("retro64-save").toFile();
        try{
            long time=System.currentTimeMillis();
            File first=AutoSaveFiles.newPath(dir,time),second=AutoSaveFiles.newPath(dir,time+1),partial=AutoSaveFiles.newPath(dir,time+2);
            check(!first.equals(AutoSaveFiles.newPath(dir,time)),"unique names");
            Files.write(first.toPath(),new byte[]{1,2,3});Files.write(second.toPath(),new byte[]{4,5,6});
            Files.write(partial.toPath(),new byte[]{7});check(AutoSaveFiles.markComplete(first),"commit first");
            check(AutoSaveFiles.markComplete(second),"commit second");check(AutoSaveFiles.latest(dir).equals(second),"newest complete");
            check(!AutoSaveFiles.isComplete(partial),"partial rejected");
            Files.write(second.toPath(),new byte[]{4,9,6});check(!AutoSaveFiles.isComplete(second),"same-size corruption detected");
            check(AutoSaveFiles.latest(dir).equals(first),"fallback to previous");
            AutoSaveFiles.retain(dir,0);check(first.isFile(),"disable does not erase");
            File third=AutoSaveFiles.newPath(dir,time+3);Files.write(third.toPath(),new byte[]{8});AutoSaveFiles.markComplete(third);
            AutoSaveFiles.retain(dir,1);check(!first.exists()&&third.isFile()&&partial.isFile(),"prune complete only");
            File legacy=new File(dir,"2000-01-01-00-00-00.v2.sav");Files.write(legacy.toPath(),new byte[]{1});AutoSaveFiles.marker(legacy).createNewFile();
            check(AutoSaveFiles.isComplete(legacy),"legacy complete state retained");
            System.out.println("Autosave integrity, uniqueness, fallback and retention passed");
        }finally{for(File f:dir.listFiles())f.delete();dir.delete();}
    }
}
