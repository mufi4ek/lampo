package ua.svitlo.app;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.net.*;
import java.util.concurrent.locks.ReentrantLock;
import org.json.JSONObject;
final class WeatherSync121 {
 private static final int JOB=12150;
 private static final ReentrantLock LOCK=new ReentrantLock();
 static boolean valid(String city){return city!=null&&city.matches("(?:[a-z-]{2,40}|gn-[0-9]{1,12})");}
 static JSONObject cached(Context c,String city){if(!valid(city))return null;try{return new JSONObject(Alerts.settings(c).getString("weatherData150_"+city,""));}catch(Exception e){return null;}}
 static long received(Context c,String city){SharedPreferences p=Alerts.settings(c);long value=p.getLong("weatherReceived121_"+city,0);if(value>0)return value;JSONObject j=cached(c,city);return j==null?0:j.optLong("checked",0)*1000;}
 static boolean due(Context c,String city){return valid(city)&&WeatherCadence121.due(System.currentTimeMillis(),received(c,city));}
 static void active(Context c,String city){
  String selected=valid(city)?city:"";SharedPreferences p=Alerts.settings(c);
  if(!selected.equals(p.getString("weatherActive121","")))p.edit().putString("weatherActive121",selected).apply();
  JobScheduler jobs=c.getSystemService(JobScheduler.class);if(jobs==null)return;
  if(selected.isEmpty()){jobs.cancel(JOB);return;}
  JobInfo old=jobs.getPendingJob(JOB);long check=60L*60*1000;if(old==null||old.getIntervalMillis()!=check)jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,WeatherJob121.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(check,15L*60*1000).setPersisted(true).setBackoffCriteria(30L*60*1000,JobInfo.BACKOFF_POLICY_LINEAR).build());
 }
 static String active(Context c){return Alerts.settings(c).getString("weatherActive121","");}
 static JSONObject refresh(Context context,String city,boolean force)throws Exception{
  try{return refreshOnce203(context,city,force);}catch(Reliability.HttpError e){if(!ApiAuth.retryGet(e.status))throw e;return refreshOnce203(context,city,force);}
 }
 static JSONObject refreshOnce203(Context context,String city,boolean force)throws Exception{
  if(!valid(city))throw new IOException("Invalid city");
  LOCK.lockInterruptibly();
  try{
   if(!force&&!due(context,city)){JSONObject old=cached(context,city);if(old!=null)return old;}
   HttpURLConnection h=(HttpURLConnection)new URL(ApiAuth.BASE+"weather/"+city).openConnection();
   h.setInstanceFollowRedirects(false);h.setConnectTimeout(8000);h.setReadTimeout(30000);
   try{
    ApiAuth.apply(context,h);int status=ApiAuth.responseCode(context,h);if(status!=200)throw new Reliability.HttpError(status,h.getHeaderField("Retry-After"));
    JSONObject result;try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;long deadline=android.os.SystemClock.elapsedRealtime()+35000;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted()||android.os.SystemClock.elapsedRealtime()>deadline||out.size()+n>65536)throw new IOException("Forecast response limit");out.write(buf,0,n);}result=new JSONObject(out.toString("UTF-8"));}
    if(!city.equals(result.optString("city"))||result.optJSONObject("current")==null)throw new IOException("Invalid forecast");
    SharedPreferences.Editor e=Alerts.settings(context).edit().putString("weatherData150_"+city,result.toString()).putLong("weatherReceived121_"+city,System.currentTimeMillis());
    if(city.startsWith("gn-")&&!result.optString("name").isEmpty())e.putString("weatherName108_"+city,result.optString("name"));e.apply();return result;
   }finally{h.disconnect();}
  }finally{LOCK.unlock();}
 }
 private WeatherSync121(){}
}
