package ua.svitlo.app;
import android.app.job.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
public final class AlertJob extends JobService {
 private final ConcurrentHashMap<Integer,Thread> tasks=new ConcurrentHashMap<>();
 @Override public boolean onStartJob(JobParameters p){
  Thread t=new Thread(()->{try{Set<String> regions=new LinkedHashSet<>();for(org.json.JSONObject place:Alerts.active(this))regions.add(place.optString("region"));for(String r:regions){if(Thread.currentThread().isInterrupted())break;try{Alerts.accept(this,r,Alerts.fetch(this,r));}catch(Exception ignored){}}if(!Thread.currentThread().isInterrupted())Alerts.scan(this);}finally{if(tasks.remove(p.getJobId(),Thread.currentThread()))jobFinished(p,false);}},"lampo-alerts");
  Thread old=tasks.put(p.getJobId(),t);if(old!=null)old.interrupt();t.start();return true;
 }
 @Override public boolean onStopJob(JobParameters p){Thread t=tasks.remove(p.getJobId());if(t!=null)t.interrupt();return true;}
}
