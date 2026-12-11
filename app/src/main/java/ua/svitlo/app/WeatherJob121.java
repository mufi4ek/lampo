package ua.svitlo.app;
import android.app.job.JobParameters;
import android.app.job.JobService;
public final class WeatherJob121 extends JobService {
 private volatile Thread task;
 @Override public boolean onStartJob(JobParameters params){
  String city=WeatherSync121.active(this);if(!WeatherSync121.valid(city)||!WeatherSync121.due(this,city))return false;
  Thread worker=new Thread(()->{boolean retry=false;try{if(city.equals(WeatherSync121.active(this)))WeatherSync121.refresh(this,city,false);}catch(InterruptedException e){Thread.currentThread().interrupt();}catch(Exception e){retry=true;}finally{if(task==Thread.currentThread()){task=null;jobFinished(params,retry);}}},"lampo-weather");
  Thread old=task;task=worker;if(old!=null)old.interrupt();worker.start();return true;
 }
 @Override public boolean onStopJob(JobParameters params){Thread old=task;task=null;if(old!=null)old.interrupt();return true;}
}
