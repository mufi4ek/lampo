package ua.svitlo.app;

import android.content.Context;
import android.os.SystemClock;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.appcheck.FirebaseAppCheck;
import java.net.HttpURLConnection;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

final class ApiAuth {
 static final String BASE="https://api.lampo.pp.ua/";
 private static final AppCheckRetry203 retry=new AppCheckRetry203();
 private static final Object tokenLock=new Object();
 static boolean trusted(java.net.URL u) {
  return u!=null&&"https".equalsIgnoreCase(u.getProtocol())&&"api.lampo.pp.ua".equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443);
 }
 static void apply(Context c,HttpURLConnection h) {
  if (!trusted(h.getURL())) throw new IllegalArgumentException("Unexpected API host");
  h.setInstanceFollowRedirects(false);
  String key=Alerts.settings(c).getString("apiToken","");
  if(!key.isEmpty())h.setRequestProperty("Authorization","Bearer "+key);
  String token=token(c);
  if(!token.isEmpty())h.setRequestProperty("X-Firebase-AppCheck",token);
 }
 private static String token(Context c) {
  synchronized(tokenLock) {
   if(Thread.currentThread().isInterrupted())return "";
   long now=SystemClock.elapsedRealtime();
   if(!retry.canAttempt(now))return "";
   boolean force=retry.takeForce(now);
   try {
    String token=Tasks.await(FirebaseAppCheck.getInstance().getAppCheckToken(force),20,TimeUnit.SECONDS).getToken();
    if(token==null||token.isEmpty()) {retry.failed(SystemClock.elapsedRealtime());diagnostic(c,"empty");return "";}
    retry.succeeded();diagnostic(c,"ready");return token;
   } catch(InterruptedException e){Thread.currentThread().interrupt();diagnostic(c,"interrupted");}
   catch(Exception e){retry.failed(SystemClock.elapsedRealtime());Throwable cause=e.getCause();diagnostic(c,e instanceof java.util.concurrent.TimeoutException?"timeout":classify(cause==null?e:cause));}
   return "";
  }
 }
 private static String classify(Throwable e){
  String message=String.valueOf(e.getMessage()).toLowerCase(java.util.Locale.ROOT);
  if(message.contains("too many attempts")||message.contains("429"))return "rate_limited";
  if(message.contains("attestation failed")||message.contains("403"))return "attestation_rejected";
  if(message.contains("network")||message.contains("timeout"))return "network_or_timeout";
  if(message.contains("play store")||message.contains("play integrity"))return "play_integrity";
  return e.getClass().getSimpleName();
 }
 static void warmUp(Context c){token(c);}
 static int responseCode(Context c,HttpURLConnection h)throws IOException{
  int code=h.getResponseCode();
  if(trusted(h.getURL())){
   if(code==401)retry.rejected();
   Alerts.settings(c).edit().putInt("appCheckHttp203",code).apply();
  }
  return code;
 }
 static boolean retryGet(int code){return code==401&&retry.canForce(SystemClock.elapsedRealtime());}
 private static void diagnostic(Context c,String status){Alerts.settings(c).edit().putString("appCheckStatus203",status).putLong("appCheckAt203",System.currentTimeMillis()).apply();}
 static String diagnostic(Context c){
  android.content.SharedPreferences p=Alerts.settings(c);
  return "App Check: "+p.getString("appCheckStatus203","очікування")+" · HTTP: "+(p.contains("appCheckHttp203")?p.getInt("appCheckHttp203",0):"—");
 }
 private ApiAuth(){}
}
