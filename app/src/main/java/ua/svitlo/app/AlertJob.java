package ua.svitlo.app;
import android.app.job.*;
import java.util.*;
public final class AlertJob extends JobService {
 private volatile Thread running;
 @Override public boolean onStartJob(JobParameters p){
  Thread t=new Thread(()->{try{Set<String> regions=new LinkedHashSet<>();for(org.json.JSONObject place:Alerts.active(this))regions.add(place.optString("region"));for(String r:regions){if(Thread.currentThread().isInterrupted())break;try{Alerts.accept(this,r,Alerts.fetch(this,r));}catch(Exception ignored){}}Alerts.scan(this);}finally{if(running==Thread.currentThread()){running=null;jobFinished(p,false);}}},"lampo-alerts");
  running=t;t.start();return true;
 }
 @Override public boolean onStopJob(JobParameters p){Thread t=running;running=null;if(t!=null)t.interrupt();return true;}
}
