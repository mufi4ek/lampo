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
    download(a,worker,url,hash,size,versionCode);
   }).show();});
  }catch(Exception e){if(manual)toast(a,"Не вдалося перевірити оновлення");}});
 }
 private static void toast(Activity a,String text){a.runOnUiThread(()->{if(!a.isDestroyed())Toast.makeText(a,text,Toast.LENGTH_LONG).show();});}
 private static void download(Activity a,ExecutorService worker,String url,String expected,long size,long version){
  toast(a,"Завантажуємо та перевіряємо оновлення…");
  worker.execute(()->{File dir=new File(a.getCacheDir(),"updates"),file=new File(dir,"lampo.apk");try{
   if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cache");
   MessageDigest sha=MessageDigest.getInstance("SHA-256");long total=0;HttpURLConnection c=connection(url);
   try{if(c.getResponseCode()!=200)throw new IOException("HTTP");try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(file)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){total+=n;if(total>size||total>MAX)throw new IOException("Size");sha.update(b,0,n);out.write(b,0,n);}}}finally{c.disconnect();}
   if(total!=size||!hex(sha.digest()).equalsIgnoreCase(expected))throw new IOException("Hash");
   PackageManager pm=a.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
   PackageInfo installed=pm.getPackageInfo(a.getPackageName(),flags),candidate=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
   if(candidate==null||!a.getPackageName().equals(candidate.packageName)||code(candidate)!=version||code(candidate)<=code(installed))throw new IOException("Package/version");
   if(!signatures(installed).equals(signatures(candidate))||signatures(candidate).isEmpty())throw new IOException("Signature");
   a.runOnUiThread(()->{if(a.isFinishing()||a.isDestroyed())return;try{Uri uri=FileProvider.getUriForFile(a,a.getPackageName()+".updates",file);Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivity(install);}catch(Exception e){toast(a,"Не вдалося відкрити інсталятор");}});
  }catch(Exception e){file.delete();toast(a,"Оновлення не пройшло перевірку або завантаження перервано.");}});
 }
 private static Set<String> signatures(PackageInfo p){Set<String> out=new HashSet<>();Signature[] sig=Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;if(sig!=null)for(Signature s:sig)out.add(s.toCharsString());return out;}
}
