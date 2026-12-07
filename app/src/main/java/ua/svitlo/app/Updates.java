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
 private static final String SITE="https://lampo-svit.pp.ua";
 private static final long MAX=50L*1024*1024;
 private static long code(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
 private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}
 private static HttpURLConnection connection(String url)throws Exception {
  URI u=URI.create(url);
  if(!"https".equals(u.getScheme())||!"lampo-svit.pp.ua".equals(u.getHost())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))throw new IOException("Wrong host");
  HttpURLConnection c=(HttpURLConnection)u.toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(20000);return c;
 }
 static void check(Activity a,ExecutorService worker,boolean manual){
  worker.execute(()->{try{
   JSONObject j;HttpURLConnection c=connection(SITE+"/version.json");
   try{if(c.getResponseCode()!=200)throw new IOException("HTTP");try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>65536)throw new IOException("Large manifest");out.write(b,0,n);}j=new JSONObject(out.toString("UTF-8"));}}finally{c.disconnect();}
   if(j.optLong("versionCode",0)<=code(a.getPackageManager().getPackageInfo(a.getPackageName(),0))){if(manual)toast(a,"Немає нової версії");return;}
   String version=j.getString("version"),url=j.getString("url"),hash=j.getString("sha256");long size=j.getLong("size"),versionCode=j.getLong("versionCode");
   if(!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")||!hash.matches("[a-fA-F0-9]{64}")||size<=0||size>MAX||!"/download/apk".equals(URI.create(url).getPath()))throw new IOException("Invalid manifest");
   JSONObject notes=j.optJSONObject("changelog");String changelog=notes==null?"":notes.optString("uk");
   a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;new AlertDialog.Builder(a).setTitle("ЛампоСвіт "+version).setMessage(changelog+"\n"+String.format(Locale.ROOT,"%.1f МБ",size/1048576.0)).setNegativeButton("Пізніше",null).setPositiveButton("Завантажити",(d,w)->{
    if(!a.getPackageManager().canRequestPackageInstalls()){new AlertDialog.Builder(a).setTitle("Дозвіл на встановлення").setMessage("Android потребує дозволу для встановлення оновлень із цього застосунку. Після надання дозволу повтори перевірку.").setNegativeButton("Скасувати",null).setPositiveButton("Налаштування",(x,y)->a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())))).show();return;}
    if(Reliability.dataSaver(a)&&Reliability.metered(a)){new AlertDialog.Builder(a).setTitle("Економія трафіку").setMessage("Великі оновлення завантажуються через Wi-Fi. Підключись до Wi-Fi або вимкни економію трафіку.").setPositiveButton("OK",null).show();return;}download(a,worker,url,hash,size,versionCode);
   }).show();});
  }catch(Exception e){if(manual)toast(a,"Не вдалося перевірити оновлення");}});
 }
 private static void toast(Activity a,String text){a.runOnUiThread(()->{if(!a.isDestroyed())Toast.makeText(a,text,Toast.LENGTH_LONG).show();});}
 private static final java.util.concurrent.atomic.AtomicBoolean DOWNLOADING=new java.util.concurrent.atomic.AtomicBoolean(false);
 private static void download(Activity a,ExecutorService worker,String url,String expected,long size,long version){
  if(!DOWNLOADING.compareAndSet(false,true)){toast(a,"Оновлення вже завантажується");return;}
  java.util.concurrent.atomic.AtomicBoolean canceled=new java.util.concurrent.atomic.AtomicBoolean(false);
  android.widget.LinearLayout layout=new android.widget.LinearLayout(a);layout.setOrientation(android.widget.LinearLayout.VERTICAL);int dp=(int)(20*a.getResources().getDisplayMetrics().density);layout.setPadding(dp,dp,dp,dp);
  android.widget.TextView label=new android.widget.TextView(a);label.setText("Підготовка…");layout.addView(label);
  android.widget.ProgressBar bar=new android.widget.ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);layout.addView(bar,new android.widget.LinearLayout.LayoutParams(-1,-2));
  AlertDialog dialog=new AlertDialog.Builder(a).setTitle("Оновлення ЛампоСвіт").setView(layout).setNegativeButton("Скасувати",(d,w)->canceled.set(true)).create();dialog.setOnCancelListener(d->canceled.set(true));dialog.show();
  worker.execute(()->{File dir=new File(a.getCacheDir(),"updates"),file=new File(dir,"lampo.apk"),part=new File(dir,"lampo.part");boolean verified=false;
   try{
    if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cache");
    // Restart interrupted transfers; never append an unverified partial file.
    part.delete();file.delete();
    MessageDigest sha=MessageDigest.getInstance("SHA-256");long total=0,last=0;HttpURLConnection c=connection(url);
    try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(part)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){if(canceled.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();total+=n;if(total>size||total>MAX)throw new IOException("Size");sha.update(b,0,n);out.write(b,0,n);if(System.currentTimeMillis()-last>150){last=System.currentTimeMillis();final long done=total;a.runOnUiThread(()->{if(dialog.isShowing()){bar.setProgress((int)(done*1000/size));label.setText(String.format(Locale.ROOT,"%.1f / %.1f МБ",done/1048576.0,size/1048576.0));}});}}out.getFD().sync();}}finally{c.disconnect();}
    if(canceled.get())throw new InterruptedIOException();
    if(total!=size||!hex(sha.digest()).equalsIgnoreCase(expected))throw new IOException("Hash");
    if(!part.renameTo(file))throw new IOException("Rename");
    PackageManager pm=a.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
    PackageInfo installed=pm.getPackageInfo(a.getPackageName(),flags),candidate=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
    if(candidate==null||!a.getPackageName().equals(candidate.packageName)||code(candidate)!=version||code(candidate)<=code(installed))throw new IOException("Package/version");
    if(!signatures(installed).equals(signatures(candidate))||signatures(candidate).isEmpty())throw new IOException("Signature");
    if(canceled.get())throw new InterruptedIOException();verified=true;
    a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;dialog.dismiss();if(canceled.get())return;try{Uri uri=FileProvider.getUriForFile(a,a.getPackageName()+".updates",file);Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivity(install);}catch(Exception e){toast(a,"Не вдалося відкрити інсталятор");}});
   }catch(Exception e){a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;dialog.dismiss();if(!canceled.get())new AlertDialog.Builder(a).setTitle("Оновлення не завантажено").setMessage("Файл не пройшов перевірку або з’єднання перервано. Неповний файл видалено.").setNegativeButton("Закрити",null).setPositiveButton("Повторити",(d,w)->download(a,worker,url,expected,size,version)).show();});}
   finally{part.delete();if(!verified)file.delete();DOWNLOADING.set(false);}
  });
 }
 private static Set<String> signatures(PackageInfo p){Set<String> out=new HashSet<>();Signature[] sig=Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;if(sig!=null)for(Signature s:sig)out.add(s.toCharsString());return out;}
}
