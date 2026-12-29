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
   String status="empty", detail="";
   for(int attempt=0;attempt<2;attempt++){
    try {
     String value=Tasks.await(FirebaseAppCheck.getInstance().getAppCheckToken(force),30,TimeUnit.SECONDS).getToken();
     if(value!=null&&!value.isEmpty()){retry.succeeded();diagnostic(c,"ready");return value;}
     status="empty";detail="SDK returned no token";
    }catch(InterruptedException e){Thread.currentThread().interrupt();diagnostic(c,"interrupted");return "";}
    catch(Exception e){AppCheckDiagnostic204 result=AppCheckDiagnostic204.from(e);status=result.status;detail=result.detail;}
    diagnostic(c,status,detail);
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
 private static void diagnostic(Context c,String status){diagnostic(c,status,"");}
 private static void diagnostic(Context c,String status,String detail){
  Alerts.settings(c).edit().putString("appCheckStatus203",status).putString("appCheckDetail204",detail).putLong("appCheckAt203",System.currentTimeMillis()).apply();
  if(!detail.isEmpty())android.util.Log.w("LampoAppCheck",status+" · "+detail);
 }
 @SuppressWarnings("deprecation")
 private static String signingFingerprint(Context c){
  try{
   android.content.pm.PackageManager pm=c.getPackageManager();
   android.content.pm.Signature[] signatures;
   if(android.os.Build.VERSION.SDK_INT>=28){
    android.content.pm.PackageInfo info=pm.getPackageInfo(c.getPackageName(),android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES);
    signatures=info.signingInfo==null?null:info.signingInfo.getApkContentsSigners();
   }else signatures=pm.getPackageInfo(c.getPackageName(),android.content.pm.PackageManager.GET_SIGNATURES).signatures;
   if(signatures==null||signatures.length==0)return "—";
   StringBuilder out=new StringBuilder();
   for(android.content.pm.Signature signature:signatures){
    if(out.length()>0)out.append("\n");
    byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(signature.toByteArray());
    for(int i=0;i<digest.length;i++){if(i>0)out.append(':');out.append(String.format(java.util.Locale.ROOT,"%02X",digest[i]&255));}
   }
   return out.toString();
  }catch(Exception e){return "—";}
 }
 static String diagnostic(Context c){
  android.content.SharedPreferences p=Alerts.settings(c);
  String installer;try{installer=c.getPackageManager().getInstallerPackageName(c.getPackageName());}catch(Exception e){installer=null;}
  String detail=p.getString("appCheckDetail204","");
  return "App Check: "+p.getString("appCheckStatus203","очікування")+" · HTTP: "+(p.contains("appCheckHttp203")?p.getInt("appCheckHttp203",0):"—")+" · "+("com.android.vending".equals(installer)?"Google Play":"інше джерело")
   +(detail.isEmpty()?"":"\nДіагностика: "+detail)+"\nSHA-256: "+signingFingerprint(c);
 }
 private ApiAuth(){}
}
