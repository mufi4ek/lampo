package ua.svitlo.app;
import android.app.job.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
public final class AlertJob extends JobService {
 private final ConcurrentHashMap<Integer,Thread> tasks=new ConcurrentHashMap<>();
 @Override public boolean onStartJob(JobParameters p){
  Thread t=new Thread(()->{try{Set<String> regions=Alerts.regions(this);for(String r:regions){if(Thread.currentThread().isInterrupted())break;try{Reliability.Result result=Reliability.fetch(this,r);Alerts.accept(this,r,result.data,result.checked,result.etag);Reliability.diagnostic(this,"ok");Reliability.signal(this,r);}catch(Exception e){Reliability.diagnostic(this,Reliability.reason(e));}}if(!Thread.currentThread().isInterrupted()){Alerts.scan(this);CommunityAlerts.poll(this);}}finally{if(tasks.remove(p.getJobId(),Thread.currentThread()))jobFinished(p,false);}},"lampo-alerts");
  Thread old=tasks.put(p.getJobId(),t);if(old!=null)old.interrupt();t.start();return true;
 }
 @Override public boolean onStopJob(JobParameters p){Thread t=tasks.remove(p.getJobId());if(t!=null)t.interrupt();return true;}
}
