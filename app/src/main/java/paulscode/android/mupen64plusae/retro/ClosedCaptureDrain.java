package paulscode.android.mupen64plusae.retro;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;

/** Coordinates only the closed Play same-process capture lifecycle.
 * No process exit while an accepted capture start or file finalization is pending. */
public final class ClosedCaptureDrain {
 public static final int VIDEO=0,AUDIO=1;
 private static final Handler MAIN=new Handler(Looper.getMainLooper());
 private static final boolean[] pending=new boolean[2], stopWanted=new boolean[2];
 private static final Runnable[] stopActions=new Runnable[2];
 private static final ArrayList<Runnable> after=new ArrayList<>();
 private ClosedCaptureDrain(){}
 public static synchronized boolean busy(){return pending[0]||pending[1];}
 public static synchronized boolean request(int kind){
  if(busy())return false;pending[kind]=true;stopWanted[kind]=false;stopActions[kind]=null;return true;
 }
 public static synchronized boolean begin(int kind,Runnable stop){
  if(!pending[kind]||stopWanted[kind])return false;
  stopActions[kind]=stop;return true;
 }
 public static void drainThen(Runnable action){
  if(Looper.myLooper()!=Looper.getMainLooper()){MAIN.post(()->drainThen(action));return;}
  Runnable[] stops;
  synchronized(ClosedCaptureDrain.class){
   if(!busy()){stops=null;}
   else{after.add(action);for(int i=0;i<2;i++)if(pending[i])stopWanted[i]=true;stops=stopActions.clone();}
  }
  if(stops==null){action.run();return;}
  for(Runnable stop:stops)if(stop!=null)stop.run();
 }
 /** Called only after muxer/MediaStore output and resources are finalized,
  * or after service start was rejected before a worker existed. */
 public static void finished(int kind){
  if(Looper.myLooper()!=Looper.getMainLooper()){MAIN.post(()->finished(kind));return;}
  ArrayList<Runnable> run=null;
  synchronized(ClosedCaptureDrain.class){
   if(!pending[kind])return;
   pending[kind]=false;stopWanted[kind]=false;stopActions[kind]=null;
   if(!busy()){run=new ArrayList<>(after);after.clear();}
  }
  if(run!=null)for(Runnable action:run)action.run();
 }
}
