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
 static void apply(Context c,HttpURLConnection h) throws IOException {
  if (!trusted(h.getURL())) throw new IllegalArgumentException("Unexpected API host");
  h.setInstanceFollowRedirects(false);
  String key=Alerts.settings(c).getString("apiToken","");
  if(!key.isEmpty())h.setRequestProperty("Authorization","Bearer "+key);
  String token=token(c);
  if(!token.isEmpty())h.setRequestProperty("X-Firebase-AppCheck",token);
  else if(key.isEmpty()){Alerts.settings(c).edit().remove("appCheckHttp203").apply();throw new Unavailable();}
 }
 private static String token(Context c) {
  synchronized(tokenLock) {
   if(Thread.currentThread().isInterrupted())return "";
   long now=SystemClock.elapsedRealtime();
   if(!retry.canAttempt(now))return "";
   boolean force=retry.takeForce(now);
   String status="empty";
   for(int attempt=0;attempt<2;attempt++){
    try {
     String value=Tasks.await(FirebaseAppCheck.getInstance().getAppCheckToken(force),30,TimeUnit.SECONDS).getToken();
     if(value!=null&&!value.isEmpty()){retry.succeeded();diagnostic(c,"ready");return value;}
     status="empty";
    }catch(InterruptedException e){Thread.currentThread().interrupt();diagnostic(c,"interrupted");return "";}
    catch(Exception e){Throwable cause=e.getCause();status=e instanceof java.util.concurrent.TimeoutException?"timeout":classify(cause==null?e:cause);}
    diagnostic(c,status);
    // Retry a transient completed SDK failure once; never start another request after a timeout,
    // explicit attestation rejection or Firebase throttling.
    if(attempt!=0||!AppCheckRetry203.transientFailure(status))break;
    try{Thread.sleep(1000);}catch(InterruptedException e){Thread.currentThread().interrupt();return "";}
   }
   retry.failed(SystemClock.elapsedRealtime(),status);
   return "";
  }
 }
 static final class Unavailable extends IOException {Unavailable(){super("Firebase App Check unavailable");}}
 private static String classify(Throwable e){
  String message=String.valueOf(e.getMessage()).toLowerCase(java.util.Locale.ROOT);
  if(message.contains("too many attempts")||message.contains("429"))return "rate_limited";
  if(message.contains("app not registered")||message.contains("app not found"))return "app_not_registered";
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
 // A 401 explicitly emitted by the authentication middleware precedes handler execution.
 // Other failures, including timeouts and generic Unauthorized, must never replay mutations.
 static boolean retryDenied(HttpURLConnection h,int code){
  if(!trusted(h.getURL())||!retryGet(code))return false;
  try(java.io.InputStream in=h.getErrorStream()){
   if(in==null)return false;
   String json=new String(ResponseLimits.read(in,4096,4000,SystemClock::elapsedRealtime),java.nio.charset.StandardCharsets.UTF_8);
   return AppCheckRetry203.preHandlerDenial(code,new org.json.JSONObject(json).optString("error"));
  }catch(Exception ignored){return false;}
 }
 private static void diagnostic(Context c,String status){Alerts.settings(c).edit().putString("appCheckStatus203",status).putLong("appCheckAt203",System.currentTimeMillis()).apply();}
 static String diagnostic(Context c){
  android.content.SharedPreferences p=Alerts.settings(c);
  String installer;try{installer=c.getPackageManager().getInstallerPackageName(c.getPackageName());}catch(Exception e){installer=null;}
  return "App Check: "+p.getString("appCheckStatus203","очікування")+" · HTTP: "+(p.contains("appCheckHttp203")?p.getInt("appCheckHttp203",0):"—")+" · "+("com.android.vending".equals(installer)?"Google Play":"інше джерело");
 }
 private ApiAuth(){}
}
