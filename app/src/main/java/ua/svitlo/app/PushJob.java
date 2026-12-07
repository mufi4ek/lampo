package ua.svitlo.app;
import android.app.job.*;
import java.util.concurrent.ConcurrentHashMap;
public final class PushJob extends JobService {
 private final ConcurrentHashMap<Integer,Thread> tasks=new ConcurrentHashMap<>();
 @Override public boolean onStartJob(JobParameters p){
  Thread t=new Thread(()->{boolean retry=true;try{retry=!PushSync.sync(this);}catch(Exception ignored){}finally{if(tasks.remove(p.getJobId(),Thread.currentThread()))jobFinished(p,retry);}},"lampo-push");
  Thread old=tasks.put(p.getJobId(),t);if(old!=null)old.interrupt();t.start();return true;
 }
 @Override public boolean onStopJob(JobParameters p){Thread t=tasks.remove(p.getJobId());if(t!=null)t.interrupt();return true;}
}
