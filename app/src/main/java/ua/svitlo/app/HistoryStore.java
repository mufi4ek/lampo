package ua.svitlo.app;
import android.content.*;
import org.json.*;
import java.time.*;
import java.util.*;

final class HistoryStore {
 static synchronized void record(Context c,String region,JSONObject data,long checked){
  if(!Alerts.valid(data,region)||Reliability.suspended(data))return;
  RevisionHistory.record(c,region,data,checked);
  SharedPreferences prefs=Alerts.settings(c);
  try{
   long published=Alerts.publication(data);String orderKey="historyOrder143_"+region;
   long oldPublished=prefs.getLong(orderKey+"_publication",0),oldChecked=prefs.getLong(orderKey+"_checked",0);
   if(!ScheduleRevision143.newer(published,checked,oldPublished,oldChecked))return;
   recordDiff(c,region,data);
   LocalDate today=LocalDate.now(Schedule.ZONE);String date=today.toString(),key=String.valueOf(today.atStartOfDay(Schedule.ZONE).toEpochSecond());
   JSONObject day=data.getJSONObject("fact").getJSONObject("data").optJSONObject(key);if(day==null)return;
   Set<String> wanted=new HashSet<>();JSONArray addresses=Alerts.places(c);for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a!=null&&region.equals(a.optString("region")))wanted.add(a.optString("group"));}if(wanted.isEmpty())return;
   JSONObject history=new JSONObject(prefs.getString("history_"+region,"{}")),previous=history.optJSONObject(date),saved=new JSONObject();
   for(String group:wanted){JSONObject next=day.optJSONObject(group),old=previous==null?null:previous.optJSONObject(group);if(next==null){if(old!=null)saved.put(group,old);continue;}
    saved.put(group,next);
   }
   history.put(date,saved);ArrayList<String> keys=new ArrayList<>();for(Iterator<String> it=history.keys();it.hasNext();)keys.add(it.next());Collections.sort(keys);
   for(String d:keys){try{if(LocalDate.parse(d).isBefore(today.minusDays(29)))history.remove(d);}catch(Exception e){history.remove(d);}}
   String serialized=history.toString();
   for(String d:keys){if(serialized.length()<=512*1024)break;if(!d.equals(date)&&history.remove(d)!=null)serialized=history.toString();}
   prefs.edit().putString("history_"+region,serialized).putLong(orderKey+"_publication",published).putLong(orderKey+"_checked",checked).apply();
  }catch(Exception ignored){}
 }
 private static void recordDiff(Context c,String region,JSONObject data){
  SharedPreferences p=Alerts.settings(c);
  try{JSONObject old=new JSONObject(p.getString("diffSnapshot_"+region,"{}"));if(Alerts.publication(old)>Alerts.publication(data))return;
   if(Alerts.publication(old)>0&&Alerts.valid(old,region)&&!Reliability.suspended(old)){
    JSONObject diff=new JSONObject(p.getString("diff_"+region,"{}"));LocalDate today=LocalDate.now(Schedule.ZONE);JSONArray addresses=Alerts.places(c);Set<String> groups=new HashSet<>();for(int k=0;k<addresses.length();k++){JSONObject a=addresses.optJSONObject(k);if(a!=null&&region.equals(a.optString("region")))groups.add(a.optString("group"));}
    long now=System.currentTimeMillis();
    for(String group:groups)for(int day=0;day<2;day++){LocalDate date=today.plusDays(day);int[] a=Alerts.slots(old,date,group),b=Alerts.slots(data,date,group);String key=date+"|"+group;JSONObject previous=diff.optJSONObject(key);String before=previous==null?"":previous.optString("before"),after=previous==null?"":previous.optString("after");long expires=previous==null?0:previous.optLong("expires");StringBuilder x=new StringBuilder(),y=new StringBuilder();boolean changed=false;
     for(int i=0;i<48;i++){int first=a[i],last=b[i];if(first!=Schedule.UNKNOWN&&last!=Schedule.UNKNOWN&&first!=last){changed=true;x.append(first);y.append(last);}else if(first==last&&expires>now&&before.length()==48&&after.length()==48&&after.charAt(i)-'0'==last){x.append(before.charAt(i));y.append(after.charAt(i));}else{x.append('0');y.append('0');}}
     if(changed)diff.put(key,new JSONObject().put("before",x.toString()).put("after",y.toString()).put("expires",now+1800000));
    }
    ArrayList<String> expired=new ArrayList<>();for(Iterator<String> it=diff.keys();it.hasNext();){String k=it.next();JSONObject v=diff.optJSONObject(k);if(v==null||v.optLong("expires")<=now)expired.add(k);}for(String k:expired)diff.remove(k);p.edit().putString("diff_"+region,diff.toString()).apply();
   }
   p.edit().putString("diffSnapshot_"+region,data.toString()).apply();
  }catch(Exception ignored){}
 }
 private static final DiffMemo159 diffMemo159=new DiffMemo159();
 static int[] previous(Context c,String region,String group,LocalDate date,int[] current){
  String raw=Alerts.settings(c).getString("diff_"+region,"{}");
  return diffMemo159.previous(region,raw,date+"|"+group,current,System.currentTimeMillis(),value->{
   Map<String,DiffMemo159.Row> out=new HashMap<>();try{JSONObject rows=new JSONObject(value);for(Iterator<String> i=rows.keys();i.hasNext();){String k=i.next();JSONObject r=rows.optJSONObject(k);if(r!=null)out.put(k,new DiffMemo159.Row(r.optString("before"),r.optString("after"),r.optLong("expires")));}}catch(Exception ignored){}return out;
  });
 }
 static void clearMemo159(){diffMemo159.clear();}

 private HistoryStore(){}
}
