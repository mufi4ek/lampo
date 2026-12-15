package ua.svitlo.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ExecutorService;

final class Updates {
 private static final String SITE=UpdatePolicy.SITE;
 private static final long MAX=UpdatePolicy.MAX;
 private static long code(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
 private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}
 private static HttpURLConnection connection(String url)throws Exception {
  if(!UpdatePolicy.trusted(url))throw new IOException("Wrong host");
  URI u=URI.create(url);
  HttpURLConnection c=(HttpURLConnection)u.toURL().openConnection();c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setRequestProperty("Cache-Control","no-cache");c.setConnectTimeout(8000);c.setReadTimeout(20000);return c;
 }
 static boolean resume(MainActivity a,ExecutorService worker){android.content.SharedPreferences p=a.getSharedPreferences("lampa",Context.MODE_PRIVATE);if(!p.getBoolean("updatePermissionPending126",false))return false;p.edit().remove("updatePermissionPending126").apply();if(a.getPackageManager().canRequestPackageInstalls()){check(a,worker,true,true);return true;}a.updatePrompt126("Оновлення призупинено","Дозвіл на встановлення не надано. Можна повторити перевірку пізніше.","Перевірити оновлення",()->check(a,worker,true),"Закрити",null);return true;}
 static void check(MainActivity a,ExecutorService worker,boolean manual){check(a,worker,manual,false);}
 private static final java.util.Set<MainActivity> CHECKING=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<MainActivity,Boolean>());
 private static void check(MainActivity a,ExecutorService worker,boolean manual,boolean continuing){
  if(CHECKING.contains(a)||a.updateOfferOpen132()||DOWNLOADING.get()||worker.isShutdown())return;CHECKING.add(a);
  try{worker.execute(()->{try{
   JSONObject j;HttpURLConnection c=connection(SITE+"/version.json");
   try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream()){j=new JSONObject(new String(ResponseLimits.read(in,65536,20000,android.os.SystemClock::elapsedRealtime),java.nio.charset.StandardCharsets.UTF_8));}}finally{c.disconnect();}
   if(!UpdatePolicy.validVersion(j.optLong("versionCode",0)))throw new IOException("Invalid manifest");
   if(j.getLong("versionCode")<=code(a.getPackageManager().getPackageInfo(a.getPackageName(),0))){a.getSharedPreferences("lampa",Context.MODE_PRIVATE).edit().putLong("lastUpdateCheck",System.currentTimeMillis()).apply();if(manual)toast(a,"Немає нової версії");return;}
   String version=j.getString("version"),url=j.getString("url"),hash=j.getString("sha256");long size=j.getLong("size"),versionCode=j.getLong("versionCode");
   if(!UpdatePolicy.trusted(url))throw new IOException("Wrong host");
   if(!UpdatePolicy.validManifest(version,url,hash,size,versionCode))throw new IOException("Invalid manifest");
   JSONObject notes=j.optJSONObject("changelog");String changelog=notes==null?"":notes.optString("uk");
   a.runOnUiThread(()->{if(!a.updateVisible132()){if(continuing)a.getSharedPreferences("lampa",Context.MODE_PRIVATE).edit().putBoolean("updatePermissionPending126",true).apply();return;}a.getSharedPreferences("lampa",Context.MODE_PRIVATE).edit().putLong("lastUpdateCheck",System.currentTimeMillis()).apply();a.updateOffer127(continuing?"Продовжити оновлення":"ЛампоСвіт "+version,"Версія "+version+" · build "+versionCode+" · "+String.format(Locale.ROOT,"%.1f МБ",size/1048576.0),changelog,continuing?"Продовжити":"Завантажити",()->{
    if(!a.getPackageManager().canRequestPackageInstalls()){a.updatePrompt126("Дозвіл на встановлення","Android потребує дозволу для встановлення оновлення з ЛампоСвіт. Після повернення продовжимо оновлення.","Надати дозвіл",()->{android.content.SharedPreferences p=a.getSharedPreferences("lampa",Context.MODE_PRIVATE);p.edit().putBoolean("updatePermissionPending126",true).commit();try{a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}catch(Exception ex){p.edit().remove("updatePermissionPending126").apply();toast(a,"Не вдалося відкрити налаштування Android");}},"Скасувати",null);return;}
    if(Reliability.dataSaver(a)&&Reliability.metered(a)){a.updatePrompt126("Економія трафіку","Великі оновлення завантажуються через Wi-Fi. Підключись до Wi-Fi або вимкни економію трафіку.","Зрозуміло",null,null,null);return;}download(a,worker,url,hash,size,versionCode);
   });});
  }catch(Exception e){if(manual)a.runOnUiThread(()->{if(a.updateVisible132())a.updatePrompt126("Не вдалося перевірити оновлення","Перевір інтернет і повтори спробу. "+error126(e),"Повторити",()->check(a,worker,true,continuing),"Закрити",null);});}finally{a.runOnUiThread(()->CHECKING.remove(a));}});}catch(java.util.concurrent.RejectedExecutionException e){CHECKING.remove(a);}
 }
 private static void toast(Activity a,String text){a.runOnUiThread(()->{if(!a.isDestroyed())Toast.makeText(a,text,Toast.LENGTH_LONG).show();});}
 private static final java.util.concurrent.atomic.AtomicBoolean DOWNLOADING=new java.util.concurrent.atomic.AtomicBoolean(false);
 private static void download(MainActivity a,ExecutorService worker,String url,String expected,long size,long version){
  if(!DOWNLOADING.compareAndSet(false,true)){toast(a,"Оновлення вже завантажується");return;}
  java.util.concurrent.atomic.AtomicBoolean canceled=new java.util.concurrent.atomic.AtomicBoolean(false);
  android.widget.LinearLayout layout=new android.widget.LinearLayout(a);layout.setOrientation(android.widget.LinearLayout.VERTICAL);int dp=(int)(20*a.getResources().getDisplayMetrics().density);layout.setPadding(dp,dp,dp,dp);
  android.widget.TextView label=new android.widget.TextView(a);label.setText("Підготовка…");layout.addView(label);
  android.widget.ProgressBar bar=new android.widget.ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);layout.addView(bar,new android.widget.LinearLayout.LayoutParams(-1,-2));
  java.util.concurrent.atomic.AtomicBoolean finished=new java.util.concurrent.atomic.AtomicBoolean(false);Dialog dialog=a.updateProgress126("Оновлення ЛампоСвіт",layout,()->canceled.set(true));dialog.setOnDismissListener(d->{if(!finished.get())canceled.set(true);});
  try{worker.execute(()->{File dir=new File(a.getCacheDir(),"updates"),file=new File(dir,"lampo.apk"),part=new File(dir,"lampo.part");boolean verified=false;
   try{
    if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cache");
    // Restart interrupted transfers; never append an unverified partial file.
    part.delete();file.delete();
    MessageDigest sha=MessageDigest.getInstance("SHA-256");long total=0,last=0;HttpURLConnection c=connection(url);
    try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());long length=c.getContentLengthLong();if(length>=0&&length!=size)throw new IOException("Hash");long started=android.os.SystemClock.elapsedRealtime();try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(part)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){if(canceled.get())throw new InterruptedIOException();ResponseLimits.check(started,android.os.SystemClock.elapsedRealtime(),300000);total+=n;if(total>size||total>MAX)throw new IOException("Size");sha.update(b,0,n);out.write(b,0,n);if(System.currentTimeMillis()-last>150){last=System.currentTimeMillis();final long done=total;a.runOnUiThread(()->{if(dialog.isShowing()){bar.setProgress((int)(done*1000/size));label.setText(String.format(Locale.ROOT,"%.1f / %.1f МБ",done/1048576.0,size/1048576.0));}});}}out.getFD().sync();}}finally{c.disconnect();}
    if(canceled.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    if(total!=size||!hex(sha.digest()).equalsIgnoreCase(expected))throw new IOException("Hash");
    if(!part.renameTo(file))throw new IOException("Rename");
    PackageManager pm=a.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
    PackageInfo installed=pm.getPackageInfo(a.getPackageName(),flags),candidate=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
    if(candidate==null||!a.getPackageName().equals(candidate.packageName)||code(candidate)!=version||code(candidate)<=code(installed))throw new IOException("Package/version");
    if(!signatures(installed).equals(signatures(candidate))||signatures(candidate).isEmpty())throw new IOException("Signature");
    if(canceled.get())throw new InterruptedIOException();verified=true;
    a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;finished.set(true);dialog.dismiss();if(canceled.get())return;try{Uri uri=FileProvider.getUriForFile(a,a.getPackageName()+".updates",file);Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivity(install);}catch(Exception e){toast(a,"Не вдалося відкрити інсталятор");}});
    }catch(Exception e){String reason=error126(e);a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;finished.set(true);dialog.dismiss();if(!canceled.get())a.updatePrompt126("Оновлення не завантажено",reason+" Неповний файл видалено.","Повторити",()->check(a,worker,true),"Закрити",null);});}
   finally{part.delete();if(!verified)file.delete();DOWNLOADING.set(false);}
  });}catch(java.util.concurrent.RejectedExecutionException e){DOWNLOADING.set(false);finished.set(true);dialog.dismiss();toast(a,"Не вдалося почати завантаження");}
 }
 private static String error126(Exception e){String code=e.getMessage();if("Invalid manifest".equals(code)||"Large manifest".equals(code))return "Некоректні дані версії на сервері.";if("Wrong host".equals(code))return "Неприпустима адреса файлу оновлення.";if("Hash".equals(code))return "Не збігається розмір або SHA-256 APK.";if("Size".equals(code))return "Файл більший за заявлений розмір.";if("Signature".equals(code))return "Підпис APK не відповідає встановленому застосунку.";if("Package/version".equals(code))return "Неправильний пакет або номер збірки.";if(code!=null&&code.matches("HTTP [0-9]{3}"))return "Сервер повернув "+code+".";if("Cache".equals(code)||"Rename".equals(code))return "Не вдалося зберегти файл.";return "З’єднання перервано або файл не пройшов перевірку.";}
 private static Set<String> signatures(PackageInfo p){Set<String> out=new HashSet<>();Signature[] sig=Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;if(sig!=null)for(Signature s:sig)out.add(s.toCharsString());return out;}
}
