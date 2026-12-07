package ua.svitlo.app;

import android.Manifest;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import org.json.*;
import java.io.*;
import java.net.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.GZIPInputStream;

final class Alerts {
 static final int PERIODIC=4101, NOW=4102, ALARM=4103;
 static final String API="https://api.lampo.pp.ua/";
 static final String CHANNEL="lampo_schedule_v1";
 static final long MINUTE=60000L;
 static SharedPreferences settings(Context c){return c.getSharedPreferences("lampa",Context.MODE_PRIVATE);}
 static SharedPreferences cache(Context c){return c.getSharedPreferences("lampo_alerts",Context.MODE_PRIVATE);}
 static JSONArray places(Context c){try{return new JSONArray(settings(c).getString("addresses","[]"));}catch(Exception e){return new JSONArray();}}
 static String key(JSONObject p){return p.optString("region")+"|"+p.optString("group")+"|"+p.optString("address");}
 static boolean enabled(JSONObject p){return p!=null&&p.optBoolean("notify",false);}
 static boolean allowed(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);return n!=null&&n.areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED);}
 static List<JSONObject> active(Context c){List<JSONObject> list=new ArrayList<>();JSONArray a=places(c);for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(enabled(p))list.add(p);}return list;}
 static void configure(Context c,boolean immediate){
  JobScheduler jobs=c.getSystemService(JobScheduler.class);if(jobs==null)return;
  PushSync.schedule(c,immediate);
  if(regions(c).isEmpty()){jobs.cancel(PERIODIC);jobs.cancel(NOW);jobs.cancel(Reliability.SYNC_JOB);cancelAlarm(c);return;}
  ComponentName name=new ComponentName(c,AlertJob.class);
  long interval=(Reliability.saver(c)?60:15)*MINUTE;JobInfo existing=jobs.getPendingJob(PERIODIC);if(existing==null||existing.getIntervalMillis()!=interval)jobs.schedule(new JobInfo.Builder(PERIODIC,name).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(interval).setPersisted(true).build());
  if(immediate&&jobs.getPendingJob(NOW)==null)jobs.schedule(new JobInfo.Builder(NOW,name).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
 }
 static Set<String> regions(Context c){Set<String> out=new LinkedHashSet<>();JSONArray saved=places(c);if(!Reliability.saver(c))for(int i=0;i<saved.length();i++){JSONObject a=saved.optJSONObject(i);if(a!=null)out.add(a.optString("region"));}for(JSONObject p:active(c))out.add(p.optString("region"));JSONObject selected=places(c).optJSONObject(settings(c).getInt("selectedAddress",-1));if(settings(c).getBoolean("ongoing",false)&&selected!=null)out.add(selected.optString("region"));out.addAll(ScheduleWidget.regions(c));out.remove("");return out;}
 static boolean quiet(JSONObject p){if(!p.optBoolean("quiet",false))return false;int start=p.optInt("quietStart",22),end=p.optInt("quietEnd",7),hour=ZonedDateTime.now(Schedule.ZONE).getHour();return start==end|| (start<end?hour>=start&&hour<end:hour>=start||hour<end);}
 static String channel(String id){return CHANNEL+(id.endsWith("emergency")?"_emergency":id.endsWith("change")?"_change":id.endsWith("restore")?"_restore":"_before");}
 static void channels(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);if(n==null)return;String[] ids={"_before","_restore","_change","_emergency"};String[] names={"До вимкнення","До увімкнення","Зміни графіка","Аварійні відключення"};for(int i=0;i<ids.length;i++)n.createNotificationChannel(new NotificationChannel(CHANNEL+ids[i],names[i],NotificationManager.IMPORTANCE_HIGH));n.createNotificationChannel(new NotificationChannel(CHANNEL+"_status","Поточний статус",NotificationManager.IMPORTANCE_LOW));}
 static final int STATUS_ID=4199;
 static long status(Context c){
  NotificationManager n=c.getSystemService(NotificationManager.class);if(n==null)return Long.MAX_VALUE;
  JSONObject p=places(c).optJSONObject(settings(c).getInt("selectedAddress",-1));
  if(!settings(c).getBoolean("ongoing",false)||p==null||!allowed(c)){n.cancel(STATUS_ID);return Long.MAX_VALUE;}
  channels(c);String region=p.optString("region"),group=p.optString("group");JSONObject d=read(c,region);long fetched=cache(c).getLong("checked_"+region,0);
  try{JSONObject main=new JSONObject(settings(c).getString("data_"+region,"{}"));if(publication(main)>publication(d)||(publication(main)==publication(d)&&settings(c).getLong("fetched_"+region,0)>fetched)){d=main;fetched=settings(c).getLong("fetched_"+region,0);}}catch(Exception ignored){}
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);long clock=now.toInstant().toEpochMilli();
  ScheduleWindow w=new ScheduleWindow(slots(d,now.toLocalDate(),group),slots(d,now.toLocalDate().plusDays(1),group),now.getHour()*2+now.getMinute()/30);
  String freshness=Reliability.freshness(d,region,fetched,clock);boolean fresh="current".equals(freshness);
  String name=p.optString("name","").trim();if(name.isEmpty())name="Адреса";String title=name+" · "+group.replace("GPV","");
  String body,detail;long target=0,nextRefresh=Long.MAX_VALUE;
  if(fresh){
   String state=w.state==Schedule.ON?"Світло є":w.state==Schedule.OFF?"Світла немає":w.state==Schedule.MAYBE?"Можливе відключення":"Немає даних";
   target=w.target(now);
   body=target>0?state+" · до "+ScheduleWindow.time(w.end):state+" за графіком";
   if(w.state==Schedule.UNKNOWN)body="Немає даних для цієї підчерги";
   detail=state+(w.state!=Schedule.UNKNOWN?" · "+ScheduleWindow.range(w.start,w.end):"");
   if(target>0)detail+="\n"+(w.state==Schedule.ON?"До вимкнення: ":"До увімкнення: ")+ScheduleWindow.duration(target-clock);
   detail+="\n"+(w.next==Schedule.UNKNOWN?"Далі невідомо":(w.next==Schedule.ON?"Далі світло є":w.next==Schedule.OFF?"Далі без світла":"Далі можливе відключення")+" · "+ScheduleWindow.range(w.end,w.nextEnd));
   detail+="\nЗа графіком · "+Instant.ofEpochMilli(fetched).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));
   nextRefresh=Math.min(fetched+Reliability.FRESH+1000,ScheduleWindow.boundary(now.toLocalDate(),Math.min(48,now.getHour()*2+now.getMinute()/30+1)).toInstant().toEpochMilli()+1000);
   if(target>0)nextRefresh=Math.min(nextRefresh,target+1000);
  }else{body="suspended".equals(freshness)?"Планові графіки не діють":"Немає актуального графіка";detail=body+"\nВідкрий застосунок, щоб перевірити оновлення.";if("suspended".equals(freshness))nextRefresh=fetched+Reliability.FRESH+1000;}
  PendingIntent open=PendingIntent.getActivity(c,STATUS_ID,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification publicNote=new Notification.Builder(c,CHANNEL+"_status").setSmallIcon(R.drawable.ic_notification).setContentTitle("ЛампоСвіт").setContentText("Відкрий застосунок для перегляду графіка").setVisibility(Notification.VISIBILITY_PUBLIC).build();
  Notification.Builder notification=new Notification.Builder(c,CHANNEL+"_status").setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(detail)).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(publicNote);
  if(target>clock)notification.setWhen(target).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);else notification.setShowWhen(false);
  n.notify(STATUS_ID,notification.build());return nextRefresh>clock?nextRefresh:Long.MAX_VALUE;
 }
 static PendingIntent alarmIntent(Context c){return PendingIntent.getBroadcast(c,ALARM,new Intent(c,AlertReceiver.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static void cancelAlarm(Context c){AlarmManager a=c.getSystemService(AlarmManager.class);if(a!=null)a.cancel(alarmIntent(c));}
 static void nextAlarm(Context c,long when){AlarmManager a=c.getSystemService(AlarmManager.class);if(a==null)return;a.cancel(alarmIntent(c));if(when!=Long.MAX_VALUE)a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,Math.max(System.currentTimeMillis()+1000,when),alarmIntent(c));}
 static JSONObject read(Context c,String region){try{return new JSONObject(cache(c).getString("data_"+region,"{}"));}catch(Exception e){return new JSONObject();}}
 static String notice(JSONObject data){JSONObject a=data.optJSONObject("attention");return a==null?"":a.optString("text","").trim();}
 static String noticeEvent(String text){return hash(text);}
 static String hash(String value){try{byte[] bytes=java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte x:bytes)b.append(String.format(Locale.ROOT,"%02x",x&255));return b.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 // Only explicit operator notices. Do not classify ordinary scheduled outages as emergencies.
 static boolean emergency(String s){String t=s.toLowerCase(Locale.ROOT);return (t.contains("екстрен")||t.contains("аварійн")||t.contains("аварію")||t.contains("аварія"))&&(t.contains("відключ")||t.contains("графіки не діють")||t.contains("знеструм"));}
 static int[] slots(JSONObject data,LocalDate day,String group){
  int[] result=new int[48];JSONObject f=data.optJSONObject("fact"),days=f==null?null:f.optJSONObject("data");if(days==null)return result;
  for(Iterator<String> it=days.keys();it.hasNext();){String k=it.next();try{if(!Schedule.day(k).equals(day))continue;JSONObject d=days.optJSONObject(k),g=d==null?null:d.optJSONObject(group);if(g==null)continue;
   for(int h=0;h<24;h++){String value=g.optString(""+(h+1));result[h*2]=Schedule.half(value,0);result[h*2+1]=Schedule.half(value,1);}break;}catch(Exception ignored){}}
  return result;
 }
 static long publication(JSONObject d){try{JSONObject f=d.getJSONObject("fact");return LocalDateTime.parse(f.optString("update",f.optString("updateFact")),DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm")).atZone(Schedule.ZONE).toInstant().toEpochMilli();}catch(Exception e){return 0;}}
 static boolean valid(JSONObject d,String region){
  if(!region.equals(d.optString("regionId"))||publication(d)<=0)return false;
  JSONObject st=d.optJSONObject("lastUpdateStatus");if(st!=null&&(!st.optBoolean("ok",true)||"error".equals(st.optString("status"))))return false;
  JSONObject f=d.optJSONObject("fact"),days=f==null?null:f.optJSONObject("data");if(days==null)return false;
  String today=LocalDate.now(Schedule.ZONE).toString();
  for(Iterator<String> it=days.keys();it.hasNext();){try{if(Schedule.day(it.next()).toString().equals(today))return true;}catch(Exception ignored){}}
  return false;
 }
 static void post(Context c,String id,String title,String body){
  if(!allowed(c))return;NotificationManager n=c.getSystemService(NotificationManager.class);if(n==null||!n.areNotificationsEnabled())return;
  channels(c);
  PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification note=new Notification.Builder(c,channel(id)).setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
  n.notify(id,id.hashCode(),note);
 }
 static synchronized boolean once(Context c,String event){SharedPreferences p=cache(c);String k="sent_"+event;if(!allowed(c)||p.contains(k))return false;p.edit().putLong(k,System.currentTimeMillis()).apply();return true;}
 static void clean(Context c){SharedPreferences p=cache(c);SharedPreferences.Editor e=p.edit();long cutoff=System.currentTimeMillis()-4*24*60*MINUTE;for(Map.Entry<String,?> entry:p.getAll().entrySet())if(entry.getKey().startsWith("sent_")&&entry.getValue() instanceof Long&&(Long)entry.getValue()<cutoff)e.remove(entry.getKey());e.apply();}
 static String label(JSONObject p){return (p.optString("name","").trim().isEmpty()?p.optString("address"):p.optString("name"))+" · "+p.optString("group").replace("GPV","");}
 static boolean differentFuture(JSONObject old,JSONObject next,String group){
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);for(int day=0;day<2;day++){LocalDate date=now.toLocalDate().plusDays(day);int[] a=slots(old,date,group),b=slots(next,date,group);for(int i=day==0?now.getHour()*2+now.getMinute()/30+1:0;i<48;i++)if(a[i]!=Schedule.UNKNOWN&&b[i]!=Schedule.UNKNOWN&&a[i]!=b[i])return true;}return false;
 }
 static synchronized void accept(Context c,String region,JSONObject d){accept(c,region,d,System.currentTimeMillis(),"");}
 static synchronized void accept(Context c,String region,JSONObject d,long verified,String etag){
  if(!region.equals(d.optString("regionId"))||publication(d)<=0)return;
  JSONObject old=read(c,region);if(publication(old)>publication(d))return;
  SharedPreferences p=cache(c);p.edit().putString("data_"+region,d.toString()).putLong("checked_"+region,verified).putString("etag_"+region,etag).apply();
  if(!valid(d,region)||verified<=0||System.currentTimeMillis()-verified>Reliability.FRESH){status(c);ScheduleWidget.refresh(c);return;}
  if("current".equals(Reliability.freshness(d,region,verified,System.currentTimeMillis())))HistoryStore.record(c,region,d);
  for(JSONObject place:active(c)){
   if(!region.equals(place.optString("region")))continue;String group=place.optString("group"),id=key(place);
   if(!Reliability.suspended(d)&&!quiet(place)&&place.optBoolean("notifyChanges",true)&&publication(old)>0&&differentFuture(old,d,group)&&once(c,id+"|change|"+publication(d)))post(c,id+"change","Графік змінився",label(place)+". Перевір оновлені години у Лампо.");
   String text=notice(d);
   if(!quiet(place)&&place.optBoolean("notifyEmergency",true)&&emergency(text)&&once(c,id+"|emergency|"+noticeEvent(text)))post(c,id+"emergency","Повідомлення оператора про аварійні відключення",text+"\nПеревір, чи стосується повідомлення твого місця.");
  }
  scan(c);
 }
 static synchronized void scan(Context c){
  long now=System.currentTimeMillis(),next=Long.MAX_VALUE;
  for(JSONObject p:active(c)){
   if(quiet(p)||(!p.optBoolean("notifyBefore",true)&&!p.optBoolean("notifyRestore",false)))continue;
   String region=p.optString("region"),group=p.optString("group"),id=key(p);JSONObject d=read(c,region);
   // Do not warn based on cache not verified within the last two hours.
   long checked=cache(c).getLong("checked_"+region,0);if(!"current".equals(Reliability.freshness(d,region,checked,now)))continue;
   
   ZonedDateTime time=Instant.ofEpochMilli(now).atZone(Schedule.ZONE);
   int last=Schedule.UNKNOWN;int[] yesterday=slots(d,time.toLocalDate().minusDays(1),group);last=yesterday[47];
   for(int day=0;day<2;day++){
    LocalDate date=time.toLocalDate().plusDays(day);int[] values=slots(d,date,group);
    for(int i=0;i<48;i++){int state=values[i];String kind=Schedule.transition(last,state);last=state;if(kind.isEmpty())continue;boolean restore=kind.equals("restore");if(!p.optBoolean(restore?"notifyRestore":"notifyBefore",!restore))continue;int lead=p.optInt(restore?"restoreMinutes":"notifyMinutes",15)==30?30:15;
     long outage=date.atStartOfDay(Schedule.ZONE).plusMinutes(i*30L).toInstant().toEpochMilli(),due=outage-lead*MINUTE;
     if(outage<=now)continue;
     String event=id+"|"+kind+"|"+outage;if(cache(c).contains("sent_"+event))continue;
     if(due<=now){if(allowed(c)&&once(c,event)){long mins=Math.max(1,(outage-now+MINUTE-1)/MINUTE);post(c,id+kind,"За графіком світло "+(restore?"увімкнуть":"вимкнуть")+" приблизно через "+mins+" хв",label(p)+" · "+Schedule.time(i));}}
     else next=Math.min(next,due);
    }
   }
  }
  clean(c);long statusNext=status(c);nextAlarm(c,Math.min(next,statusNext));ScheduleWidget.refresh(c);
 }
 static JSONObject fetch(Context c,String region)throws Exception{
  if(!region.matches("[a-z0-9-]{1,40}"))throw new IOException("Invalid region");
  
  HttpURLConnection h=(HttpURLConnection)new URL(API+region+".json").openConnection();h.setInstanceFollowRedirects(false);h.setConnectTimeout(7000);h.setReadTimeout(9000);ApiAuth.apply(c,h);h.setRequestProperty("Accept-Encoding","gzip");h.setRequestProperty("User-Agent","Lampo-Android/0.5");
  try{if(h.getResponseCode()!=200)throw new IOException("HTTP "+h.getResponseCode());try(InputStream raw=h.getInputStream();InputStream in="gzip".equalsIgnoreCase(h.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream b=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(b.size()+n>2*1024*1024)throw new IOException("Large response");b.write(buf,0,n);}return new JSONObject(b.toString("UTF-8"));}}finally{h.disconnect();}
 }
 private Alerts(){}
}
