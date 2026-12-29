package ua.svitlo.app;
import android.app.job.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
public final class AlertJob extends JobService {
 private final ConcurrentHashMap<Integer,Thread> tasks=new ConcurrentHashMap<>();
 private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
 @Override public boolean onStartJob(JobParameters p){
  if(p.getJobId()==Alerts.STATUS_RESTORE){try{Alerts.status(this);}catch(RuntimeException e){android.util.Log.w("LampoAlerts","Local status retry failed",e);}return false;}
  try{Alerts.status(this);}catch(RuntimeException e){android.util.Log.w("LampoAlerts","Local status before sync failed",e);}
  Thread t=new Thread(()->{boolean retry=false;try{Set<String> regions=Alerts.regions(this);for(String r:regions){if(Thread.currentThread().isInterrupted())break;try{Reliability.Result result=Reliability.fetch(this,r);if(Thread.currentThread().isInterrupted())break;Alerts.accept(this,r,result.data,result.checked,result.etag);String fresh=Reliability.freshness(result.data,r,result.checked,System.currentTimeMillis());Reliability.diagnostic(this,"current".equals(fresh)||"suspended".equals(fresh)?"ok":"invalid");Reliability.signal(this,r);}catch(Exception e){if(Thread.currentThread().isInterrupted())break;String reason=Reliability.reason(e);Reliability.diagnostic(this,reason);if(Arrays.asList("timeout","network","server","limit").contains(reason))retry=true;}}if(!Thread.currentThread().isInterrupted()){Alerts.scan(this);CommunityAlerts.poll(this);}}finally{Thread finished=Thread.currentThread();boolean reschedule=retry&&p.getJobId()!=Alerts.PERIODIC;main.post(()->{if(tasks.remove(p.getJobId(),finished))jobFinished(p,reschedule);});}},"lampo-alerts");
  Thread old=tasks.put(p.getJobId(),t);if(old!=null)old.interrupt();t.start();return true;
 }
 @Override public boolean onStopJob(JobParameters p){Thread t=tasks.remove(p.getJobId());if(t!=null)t.interrupt();return true;}
}
