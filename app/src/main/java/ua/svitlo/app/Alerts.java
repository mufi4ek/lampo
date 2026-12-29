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
 static final int PERIODIC=4101, NOW=4102, ALARM=4103, STATUS_RESTORE=4104;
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
 static void scheduleStatusRestore(Context c){
  JobScheduler jobs=c.getSystemService(JobScheduler.class);if(jobs==null)return;
  if(!settings(c).getBoolean("ongoing",true)||pinned(c)==null||!allowed(c)){jobs.cancel(STATUS_RESTORE);return;}
  if(jobs.getPendingJob(STATUS_RESTORE)==null){
   // Independent local-only retry: deliberately no network requirement.
   jobs.schedule(new JobInfo.Builder(STATUS_RESTORE,new ComponentName(c,AlertJob.class))
    .setMinimumLatency(5000).setOverrideDeadline(30000).build());
  }
 }
 static void configure(Context c,boolean immediate){
  JobScheduler jobs=c.getSystemService(JobScheduler.class);if(jobs==null)return;
  PushSync.schedule(c,immediate);
  if(!settings(c).getBoolean("ongoing",true)||pinned(c)==null||!allowed(c))jobs.cancel(STATUS_RESTORE);
  if(regions(c).isEmpty()){jobs.cancel(PERIODIC);jobs.cancel(NOW);jobs.cancel(Reliability.SYNC_JOB);cancelAlarm(c);return;}
  ComponentName name=new ComponentName(c,AlertJob.class);
  long interval=(Reliability.saver(c)?60:15)*MINUTE;JobInfo existing=jobs.getPendingJob(PERIODIC);if(existing==null||existing.getIntervalMillis()!=interval)jobs.schedule(new JobInfo.Builder(PERIODIC,name).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(interval).setPersisted(true).build());
  if(immediate&&jobs.getPendingJob(NOW)==null)jobs.schedule(new JobInfo.Builder(NOW,name).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
 }
 static JSONObject pinned(Context c){JSONArray list=places(c);for(int i=0;i<list.length();i++){JSONObject p=list.optJSONObject(i);if(p!=null&&p.optBoolean("pinned",false))return p;}return null;}
 static Set<String> regions(Context c){Set<String> out=new LinkedHashSet<>();JSONArray saved=places(c);if(!Reliability.saver(c))for(int i=0;i<saved.length();i++){JSONObject a=saved.optJSONObject(i);if(a!=null)out.add(a.optString("region"));}for(JSONObject p:active(c))out.add(p.optString("region"));JSONObject selected=pinned(c);if(settings(c).getBoolean("ongoing",true)&&selected!=null)out.add(selected.optString("region"));if(settings(c).getBoolean("communityDiscrepancy",false)||settings(c).getBoolean("communityReminder",false))for(int i=0;i<saved.length();i++){JSONObject a=saved.optJSONObject(i);if(a!=null)out.add(a.optString("region"));}out.addAll(ScheduleWidget.regions(c));out.remove("");return out;}
 static boolean quiet(JSONObject p){if(!p.optBoolean("quiet",false))return false;int start=p.optInt("quietStart",22),end=p.optInt("quietEnd",7),hour=ZonedDateTime.now(Schedule.ZONE).getHour();return start==end|| (start<end?hour>=start&&hour<end:hour>=start||hour<end);}
 static String channel(String id){String k=id.substring(id.lastIndexOf("|")+1);for(String kind:new String[]{"emergency","cancel","tomorrow","charge","test","restore","change","discrepancy","vote"})if(k.endsWith(kind))return CHANNEL+"_"+kind;return CHANNEL+"_before";}
 static int[] leads(JSONObject p,boolean restore){String key=restore?"restoreLeads":"notifyLeads";int fallback=ReminderRules.clamp(p.optInt(restore?"restoreMinutes":"notifyMinutes",restore?15:30),restore?15:30);ArrayList<Integer> values=new ArrayList<>();JSONArray a=p.optJSONArray(key);if(a!=null)for(int i=0;i<Math.min(a.length(),30);i++)values.add(a.optInt(i,0));return ReminderRules.normalize(values,fallback);}
 static JSONArray jsonLeads(int[] values){JSONArray a=new JSONArray();for(int v:values)a.put(v);return a;}
 static boolean channelAllowed(Context c,String id){if(!allowed(c))return false;channels(c);NotificationManager n=c.getSystemService(NotificationManager.class);NotificationChannel ch=n.getNotificationChannel(channel(id));return ch!=null&&ch.getImportance()!=NotificationManager.IMPORTANCE_NONE;}
 static boolean sendOnce(Context c,String id,String event,String title,String body){if(!channelAllowed(c,id))return false;if(!once(c,event))return false;post(c,id,title,body);return true;}
 static String eventKey(String id,String kind,long at,int lead){return id+"|"+kind+"|"+at+"|"+lead;}
 static boolean legacySent(Context c,String id,String kind,long at,int lead){return (lead==15||lead==30)&&cache(c).contains("sent_"+id+"|"+kind+"|"+at);}
 static void reminder(Context c,JSONObject p,String kind,long at,int lead){String id=key(p);if(legacySent(c,id,kind,at,lead))return;long remaining=at-System.currentTimeMillis();if(remaining<=0)return;String title=kind.equals("restore")?"Скоро увімкнення світла":kind.equals("charge")?"Час зарядити пристрої":"Скоро відключення світла";String body=label(p)+" · "+(kind.equals("charge")?"За графіком можливе тривале відключення о ":"За графіком — о ")+Instant.ofEpochMilli(at).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"))+" · "+ScheduleWindow.duration(remaining);sendOnce(c,id+"|"+kind,eventKey(id,kind,at,lead),title,body);}

 static void channels(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);if(n==null)return;String[] ids={"_before","_restore","_change","_emergency","_cancel","_tomorrow","_charge","_test","_discrepancy","_vote"};String[] names={"До вимкнення","До увімкнення","Зміни графіка","Аварійні відключення","Скасування відключень","Графік на завтра","Заряджання пристроїв","Тест сповіщень","Розбіжності з графіком","Актуальність голосу"};for(int i=0;i<ids.length;i++)n.createNotificationChannel(new NotificationChannel(CHANNEL+ids[i],names[i],NotificationManager.IMPORTANCE_HIGH));n.createNotificationChannel(new NotificationChannel(CHANNEL+"_status","Поточний статус",NotificationManager.IMPORTANCE_LOW));}
 static final int STATUS_ID=4199;
 static long status(Context c){
  NotificationManager n=c.getSystemService(NotificationManager.class);if(n==null)return Long.MAX_VALUE;
  JSONObject p=pinned(c);
  if(!settings(c).getBoolean("ongoing",true)||p==null||!allowed(c)){n.cancel(STATUS_ID);return Long.MAX_VALUE;}
  channels(c);NotificationChannel statusChannel=n.getNotificationChannel(CHANNEL+"_status");if(statusChannel==null||statusChannel.getImportance()==NotificationManager.IMPORTANCE_NONE){n.cancel(STATUS_ID);return Long.MAX_VALUE;}
  String region=p.optString("region"),group=p.optString("group");AddressSchedules.Snapshot snapshot=AddressSchedules.read(c,region);JSONObject d=snapshot.data;long fetched=snapshot.checked;
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);long clock=now.toInstant().toEpochMilli();
  ScheduleWindow w=new ScheduleWindow(slots(d,now.toLocalDate(),group),slots(d,now.toLocalDate().plusDays(1),group),now.getHour()*2+now.getMinute()/30);
  String freshness=Reliability.freshness(d,region,fetched,clock);boolean offline=!Reliability.validatedInternet127(c);boolean fresh="current".equals(freshness)&&!offline&&!Reliability.suspended(d);boolean saved=!fresh&&Reliability.showSaved131(d,region,slots(d,now.toLocalDate(),group));
  String name=p.optString("name","").trim();if(name.isEmpty())name="Адреса";String title=name+" · "+group.replace("GPV","");
  String body,detail;long target=0,nextRefresh=Long.MAX_VALUE;
  if(fresh){
   target=w.target(now);
   body=StatusText183.format(w.state,target,now);
   detail="Зараз · "+StatusRows199.row(w.start,w.end,w.state);
   detail+="\n"+(w.next==Schedule.UNKNOWN?"Далі невідомо":StatusRows199.row(w.end,w.nextEnd,w.next));
   detail+="\nЗа графіком · "+Instant.ofEpochMilli(fetched).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));
   nextRefresh=Math.min(fetched+Reliability.FRESH+1000,ScheduleWindow.boundary(now.toLocalDate(),Math.min(48,now.getHour()*2+now.getMinute()/30+1)).toInstant().toEpochMilli()+1000);
   if(target>0)nextRefresh=Math.min(nextRefresh,target+1000);
  }else if(Reliability.suspended(d)){body="suspended".equals(freshness)&&!offline?"Екстрені відключення":"Екстрені відключення · не підтверджено";detail=body+"\nСтабілізаційні графіки не діють за останніми даними. Час відновлення невідомий.";nextRefresh=clock+Reliability.poll(c);
  }else if(saved){body=Reliability.suspended(d)?"Збережений план · оператор призупинив графіки":w.statusText()+" !";detail=body+"\n"+(offline?"Немає інтернету. Зміни можуть надійти із затримкою.":"Графік не оновлено. Перевірка у фоні.");nextRefresh=ScheduleWindow.boundary(now.toLocalDate(),Math.min(48,now.getHour()*2+now.getMinute()/30+1)).toInstant().toEpochMilli()+1000;}else{body="suspended".equals(freshness)?"Планові графіки не діють":"Немає актуального графіка";detail=body+"\nВідкрий застосунок, щоб перевірити оновлення.";if("suspended".equals(freshness))nextRefresh=fetched+Reliability.FRESH+1000;}
  PendingIntent open=PendingIntent.getActivity(c,STATUS_ID,new Intent(c,MainActivity.class).setAction("ua.lampa.app.PINNED_STATUS_OPEN").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification publicNote=new Notification.Builder(c,CHANNEL+"_status").setSmallIcon(R.drawable.ic_notification).setContentTitle("ЛампоСвіт").setContentText("Відкрий застосунок для перегляду графіка").setVisibility(Notification.VISIBILITY_PUBLIC).build();
  CharSequence statusTitle=body;
  if(fresh&&ScheduleWindow.definite(w.state)){android.text.SpannableString colored=new android.text.SpannableString(body);colored.setSpan(new android.text.style.ForegroundColorSpan(w.state==Schedule.ON?0xff16803c:0xffc62828),0,colored.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);statusTitle=colored;}
  Notification.Builder notification=new Notification.Builder(c,CHANNEL+"_status").setSmallIcon(R.drawable.ic_notification).setContentTitle(statusTitle).setContentText(title+(fresh?" · За графіком":"")).setStyle(new Notification.BigTextStyle().bigText(title+"\n"+detail)).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(publicNote);
  if(target>clock){notification.setWhen(target).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true);}else notification.setShowWhen(false);
  n.notify(STATUS_ID,notification.build());return nextRefresh>clock?nextRefresh:Long.MAX_VALUE;
 }
 static PendingIntent alarmIntent(Context c){return PendingIntent.getBroadcast(c,ALARM,new Intent(c,AlertReceiver.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static void cancelAlarm(Context c){AlarmManager a=c.getSystemService(AlarmManager.class);if(a!=null)a.cancel(alarmIntent(c));}
 static void nextAlarm(Context c,long when){AlarmManager a=c.getSystemService(AlarmManager.class);if(a==null)return;a.cancel(alarmIntent(c));if(when!=Long.MAX_VALUE){long at=Math.max(System.currentTimeMillis()+1000,when);try{if(Build.VERSION.SDK_INT>=31&&a.canScheduleExactAlarms())a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,alarmIntent(c));else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,alarmIntent(c));}catch(SecurityException denied){a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,alarmIntent(c));}}}
 static JSONObject read(Context c,String region){try{return new JSONObject(cache(c).getString("data_"+region,"{}"));}catch(Exception e){return new JSONObject();}}
 static String notice(JSONObject data){JSONObject a=data.optJSONObject("attention");return a==null?"":a.optString("text","").trim();}
 static String noticeEvent(String text){return hash(text);}
 static String hash(String value){try{byte[] bytes=java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte x:bytes)b.append(String.format(Locale.ROOT,"%02x",x&255));return b.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 // Only explicit operator notices. Do not classify ordinary scheduled outages as emergencies.
 static boolean emergency(String s){String t=s.toLowerCase(Locale.ROOT);return (t.contains("екстрен")||t.contains("аварійн")||t.contains("аварію")||t.contains("аварія"))&&(t.contains("відключ")||t.contains("графіки не діють")||t.contains("знеструм"));}
 static int[] slots(JSONObject data,LocalDate day,String group){
  int[] result=new int[48];if(Reliability.suspended(data))return result;JSONObject f=data==null?null:data.optJSONObject("fact"),days=f==null?null:f.optJSONObject("data");if(days==null)return result;
  for(Iterator<String> it=days.keys();it.hasNext();){String k=it.next();try{if(!Schedule.day(k).equals(day))continue;JSONObject d=days.optJSONObject(k),g=d==null?null:d.optJSONObject(group);if(g==null)continue;
   for(int h=0;h<24;h++){String value=g.optString(""+(h+1));result[h*2]=Schedule.half(value,0);result[h*2+1]=Schedule.half(value,1);}break;}catch(Exception ignored){}}
  return result;
 }
 static long publication(JSONObject d){try{JSONObject f=d.getJSONObject("fact");return LocalDateTime.parse(f.optString("update",f.optString("updateFact")),DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm")).atZone(Schedule.ZONE).toInstant().toEpochMilli();}catch(Exception e){return 0;}}
 static boolean valid(JSONObject d,String region){
  if(d==null||!ScheduleData.usable(d,region)||publication(d)<=0)return false;
  JSONObject st=d.optJSONObject("lastUpdateStatus");if(st!=null&&(!st.optBoolean("ok",true)||"error".equals(st.optString("status"))))return false;
  if(Reliability.suspended(d))return true;
  JSONObject f=d.optJSONObject("fact"),days=f==null?null:f.optJSONObject("data");if(days==null)return false;
  String today=LocalDate.now(Schedule.ZONE).toString();
  for(Iterator<String> it=days.keys();it.hasNext();){try{String key=it.next();JSONObject groups=days.optJSONObject(key);if(Schedule.day(key).toString().equals(today)&&groups!=null&&groups.length()>0){for(Iterator<String> g=groups.keys();g.hasNext();){JSONObject cells=groups.optJSONObject(g.next());if(cells!=null&&cells.length()>0)return true;}}}catch(Exception ignored){}}
  return false;
 }
 static void post(Context c,String id,String title,String body){
  if(!channelAllowed(c,id))return;NotificationManager n=c.getSystemService(NotificationManager.class);if(n==null)return;
  Intent intent=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);int separator=id.lastIndexOf("|");if(separator>0){String addressKey=id.substring(0,separator);if(addressKey.indexOf("|")>=0){intent.setAction("ua.lampa.app.ADDRESS_ALERT_OPEN").setData(android.net.Uri.parse("lampo-alert://open/"+hash(addressKey))).putExtra("addressKey",addressKey);}}
  PendingIntent open=PendingIntent.getActivity(c,0,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification note=new Notification.Builder(c,channel(id)).setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
  n.notify(id,id.hashCode(),note);NotificationLog.add(c,channel(id).substring(CHANNEL.length()+1),title,body);
 }
 static synchronized boolean once(Context c,String event){SharedPreferences p=cache(c);String k="sent_"+event;if(!allowed(c)||p.contains(k))return false;p.edit().putLong(k,System.currentTimeMillis()).apply();return true;}
 static void clean(Context c){SharedPreferences p=cache(c);SharedPreferences.Editor e=p.edit();long cutoff=System.currentTimeMillis()-4*24*60*MINUTE;for(Map.Entry<String,?> entry:p.getAll().entrySet())if(entry.getKey().startsWith("sent_")&&entry.getValue() instanceof Long&&(Long)entry.getValue()<cutoff)e.remove(entry.getKey());e.apply();}
 static String notificationLabel(JSONObject p){String name=p.optString("name","").trim();if(name.isEmpty())name=p.optString("address","").trim();if(name.isEmpty())name="Адреса";return name+" · черга "+p.optString("group").replace("GPV","");}
 static String label(JSONObject p){return (p.optString("name","").trim().isEmpty()?p.optString("address"):p.optString("name"))+" · "+p.optString("group").replace("GPV","");}
 static boolean differentFuture(JSONObject old,JSONObject next,String group){
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);for(int day=0;day<2;day++){LocalDate date=now.toLocalDate().plusDays(day);int[] a=slots(old,date,group),b=slots(next,date,group);for(int i=day==0?now.getHour()*2+now.getMinute()/30:0;i<48;i++)if(a[i]!=Schedule.UNKNOWN&&b[i]!=Schedule.UNKNOWN&&a[i]!=b[i])return true;}return false;
 }
 static synchronized void accept(Context c,String region,JSONObject d){accept(c,region,d,System.currentTimeMillis(),"");}
 static synchronized void accept(Context c,String region,JSONObject d,long verified,String etag){
  if(d==null||!ScheduleData.usable(d,region)||publication(d)<=0||publication(d)>System.currentTimeMillis()+300000)return;
  AddressSchedules.Snapshot cached=AddressSchedules.background(c,region);JSONObject old=cached.data;SharedPreferences p=cache(c);if(!RefreshPolicy132.prefer(publication(d),verified,publication(old),cached.checked))return;
  if(verified==cached.checked&&!etag.isEmpty()&&etag.equals(cached.etag)&&publication(d)==publication(old))return;
  p.edit().putString("data_"+region,d.toString()).putLong("checked_"+region,verified).putString("etag_"+region,etag).apply();
  String fresh=Reliability.freshness(d,region,verified,System.currentTimeMillis());
  if(!"current".equals(fresh)&&!"suspended".equals(fresh)){status(c);ScheduleWidget.refresh(c);return;}
  AddressSchedules.Snapshot best=AddressSchedules.read(c,region);
  if(publication(best.data)>publication(d)||publication(best.data)==publication(d)&&best.checked>verified){scan(c);return;}
  if("current".equals(fresh))HistoryStore.record(c,region,d,verified);
  for(JSONObject place:active(c)){
   if(!region.equals(place.optString("region")))continue;String group=place.optString("group"),id=key(place);
   boolean combinedChange=false;
   if(!Reliability.suspended(d)&&!Reliability.suspended(old)&&!quiet(place)&&place.optBoolean("notifyChanges",true)&&publication(old)>0){
    ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);ArrayList<ScheduleChanges150.Change> changes=new ArrayList<>();ArrayList<String> dates=new ArrayList<>();
    for(int day=0;day<2;day++){LocalDate date=now.toLocalDate().plusDays(day);int from=day==0?now.getHour()*2+now.getMinute()/30:0;ScheduleChanges150.Change change=ScheduleChanges150.compare(slots(old,date,group),slots(d,date,group),from);if(change!=null){changes.add(change);dates.add(date.format(DateTimeFormatter.ofPattern("dd.MM")));}}
    if(!changes.isEmpty()){boolean cancellation=changes.size()==1&&ScheduleChanges150.cancellationOnly(changes);String kind=cancellation?"cancel":"change";combinedChange=true;String title=changes.size()==1?changes.get(0).title:ScheduleChanges150.GENERIC;ArrayList<String> blocks=new ArrayList<>();for(int i=0;i<changes.size();i++)blocks.add(dates.get(i)+"\n"+(changes.size()==1?changes.get(i).body:changes.get(i).details));if(!cancellation||place.optBoolean("notifyCancel",true))sendOnce(c,id+"|"+kind,id+"|change|"+publication(d),title,notificationLabel(place)+"\n"+String.join("\n\n",blocks));}
   }
   if(!Reliability.suspended(d)&&!Reliability.suspended(old)&&valid(old,region)&&!quiet(place)){
    ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);LocalDate tomorrow=now.toLocalDate().plusDays(1);
    if(place.optBoolean("notifyTomorrow",true)&&!ReminderRules.published(slots(old,tomorrow,group))&&ReminderRules.published(slots(d,tomorrow,group)))sendOnce(c,id+"|tomorrow",id+"|tomorrow|"+tomorrow,"Графік на завтра опубліковано",notificationLabel(place)+"\n"+tomorrow.format(DateTimeFormatter.ofPattern("dd.MM"))+"\n"+ScheduleChanges150.daySummary(slots(d,tomorrow,group)));
    if(place.optBoolean("notifyCancel",true)&&!combinedChange)for(int day=0;day<2;day++){LocalDate date=now.toLocalDate().plusDays(day);int[] a=slots(old,date,group),b=slots(d,date,group);int first=day==0?now.getHour()*2+now.getMinute()/30+1:0;for(int i=0;i<48;){int j=i+1;while(j<48&&a[j]==a[i])j++;if(i>=first&&a[i]==Schedule.OFF&&ReminderRules.cancelled(a,b,i,j)){long at=ScheduleWindow.boundary(date,i).toInstant().toEpochMilli();sendOnce(c,id+"|cancel",id+"|cancel|"+at,"Відключення скасовано",notificationLabel(place)+"\n"+date.format(DateTimeFormatter.ofPattern("dd.MM"))+"\nСвітло за графіком: "+ScheduleChanges150.range(i,j)+"\nБільше світла на "+ScheduleChanges150.duration((j-i)*30));}i=j;}}
   }
   if("current".equals(fresh)&&Reliability.suspended(old)&&!quiet(place)&&place.optBoolean("notifyChanges",true))sendOnce(c,id+"|change",id+"|resume|"+publication(d),"Графіки відновлено",notificationLabel(place)+"\nЗнову доступний актуальний план оператора.");
   String text=notice(d);
   if(!quiet(place)&&place.optBoolean("notifyEmergency",true)&&(Reliability.suspended(d)||emergency(text)))sendOnce(c,id+"|emergency",id+"|emergency|"+noticeEvent(text),"Повідомлення оператора про аварійні відключення",text+"\nПеревір, чи стосується повідомлення твого місця.");
  }
  scan(c);
 }
 static synchronized void scan(Context c){
  long now=System.currentTimeMillis(),next=status(c);ZonedDateTime time=Instant.ofEpochMilli(now).atZone(Schedule.ZONE);
  Map<String,AddressSchedules.Snapshot> snapshots=new HashMap<>();
  for(JSONObject p:active(c)){
   String region=p.optString("region"),group=p.optString("group"),id=key(p);AddressSchedules.Snapshot snapshot=snapshots.computeIfAbsent(region,r->AddressSchedules.read(c,r));JSONObject d=snapshot.data;
   long checked=snapshot.checked;if(!"current".equals(Reliability.freshness(d,region,checked,now)))continue;
   int[] cells=new ScheduleWindow(slots(d,time.toLocalDate(),group),slots(d,time.toLocalDate().plusDays(1),group),time.getHour()*2+time.getMinute()/30).cells;
   int last=slots(d,time.toLocalDate().minusDays(1),group)[47];
   for(int i=0;i<96;i++){int state=cells[i];String kind=last==Schedule.ON&&state==Schedule.OFF?"before":last==Schedule.OFF&&state==Schedule.ON?"restore":"";last=state;if(kind.isEmpty())continue;
    long at=ScheduleWindow.boundary(time.toLocalDate(),i).toInstant().toEpochMilli();if(at<=now)continue;
    if(p.optBoolean(kind.equals("restore")?"notifyRestore":"notifyBefore",!kind.equals("restore"))){
     int[] choices=leads(p,kind.equals("restore"));int due=ReminderRules.due(choices,at-now);
     if(due>0&&!quiet(p))reminder(c,p,kind,at,due);
     for(int lead:choices){long when=at-lead*MINUTE;if(when>now)next=Math.min(next,when);}
    }
    if(kind.equals("before")&&p.optBoolean("notifyCharge",true)&&ReminderRules.charge(cells,i,Math.max(30,Math.min(720,p.optInt("chargeDuration",180))))){
     int lead=ReminderRules.clamp(p.optInt("chargeLead",60),60);long when=at-lead*MINUTE;
     if(when<=now&&!quiet(p))reminder(c,p,"charge",at,lead);else if(when>now)next=Math.min(next,when);
    }
   }
  }
  clean(c);nextAlarm(c,Math.min(next,ScheduleWidget.nextUpdate(c)));ScheduleWidget.refresh(c);
 }
 static JSONObject fetch(Context c,String region)throws Exception{
  try{return fetchOnce203(c,region);}catch(Reliability.HttpError e){if(!ApiAuth.retryGet(e.status))throw e;return fetchOnce203(c,region);}
 }
 static JSONObject fetchOnce203(Context c,String region)throws Exception{
  if(!region.matches("[a-z0-9-]{1,40}"))throw new IOException("Invalid region");
  
  HttpURLConnection h=(HttpURLConnection)new URL(API+region+".json").openConnection();h.setInstanceFollowRedirects(false);h.setConnectTimeout(7000);h.setReadTimeout(9000);ApiAuth.apply(c,h);h.setRequestProperty("Accept-Encoding","gzip");h.setRequestProperty("User-Agent","Lampo-Android/0.5");
  try{int status=ApiAuth.responseCode(c,h);if(status!=200)throw new Reliability.HttpError(status,h.getHeaderField("Retry-After"));try(InputStream raw=h.getInputStream();InputStream in="gzip".equalsIgnoreCase(h.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream b=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(b.size()+n>2*1024*1024)throw new IOException("Large response");b.write(buf,0,n);}return new JSONObject(b.toString("UTF-8"));}}finally{h.disconnect();}
 }
 private Alerts(){}
}
