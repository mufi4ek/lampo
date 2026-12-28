package ua.svitlo.app;

import android.content.Context;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.appcheck.FirebaseAppCheck;
import java.net.HttpURLConnection;
import java.util.concurrent.TimeUnit;

final class ApiAuth {
 static final String BASE="https://api.lampo.pp.ua/";
 static boolean trusted(java.net.URL u) {
  return u!=null&&"https".equalsIgnoreCase(u.getProtocol())&&"api.lampo.pp.ua".equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443);
 }
 static void apply(Context c,HttpURLConnection h) {
  if (!trusted(h.getURL())) throw new IllegalArgumentException("Unexpected API host");
  h.setInstanceFollowRedirects(false);
  String key=Alerts.settings(c).getString("apiToken","");
  if(!key.isEmpty())h.setRequestProperty("Authorization","Bearer "+key);
  try {
   String token=Tasks.await(FirebaseAppCheck.getInstance().getAppCheckToken(false),12,TimeUnit.SECONDS).getToken();
   if(!token.isEmpty())h.setRequestProperty("X-Firebase-AppCheck",token);
  } catch(InterruptedException e){Thread.currentThread().interrupt();}
    catch(Exception ignored){ /* Beta credentials remain usable while App Check is optional. */ }
 }
 private ApiAuth(){}
}
