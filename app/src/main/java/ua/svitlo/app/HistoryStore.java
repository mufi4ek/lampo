package ua.svitlo.app;
import android.content.*;
import org.json.*;
import java.time.*;
import java.util.*;

final class HistoryStore {
 static synchronized void record(Context c,String region,JSONObject data){
  if(!Alerts.valid(data,region)||Reliability.suspended(data))return;
  recordDiff(c,region,data);
  SharedPreferences prefs=Alerts.settings(c);
  try{
   LocalDate today=LocalDate.now(Schedule.ZONE);String date=today.toString(),key=String.valueOf(today.atStartOfDay(Schedule.ZONE).toEpochSecond());
   JSONObject day=data.getJSONObject("fact").getJSONObject("data").optJSONObject(key);if(day==null)return;
   Set<String> wanted=new HashSet<>();JSONArray addresses=Alerts.places(c);for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a!=null&&region.equals(a.optString("region")))wanted.add(a.optString("group"));}if(wanted.isEmpty())return;
   JSONObject history=new JSONObject(prefs.getString("history_"+region,"{}")),previous=history.optJSONObject(date),saved=new JSONObject();JSONArray log=new JSONArray(prefs.getString("changes_"+region,"[]"));
   for(String group:wanted){JSONObject next=day.optJSONObject(group),old=previous==null?null:previous.optJSONObject(group);if(next==null){if(old!=null)saved.put(group,old);continue;}
    saved.put(group,next);if(old==null)continue;StringBuilder diff=new StringBuilder();for(int i=0;i<48;i++){int a=Schedule.half(old.optString(String.valueOf(i/2+1)),i%2),b=Schedule.half(next.optString(String.valueOf(i/2+1)),i%2);if(a!=b){if(diff.length()>0)diff.append("\n");diff.append(Schedule.time(i)).append("–").append(Schedule.time(i+1)).append(": ").append(Schedule.name(a)).append(" → ").append(Schedule.name(b));}}
    if(diff.length()>0)log.put(new JSONObject().put("date",date).put("updated",data.getJSONObject("fact").optString("update")).put("group",group).put("diff",diff.toString()));
   }
   history.put(date,saved);ArrayList<String> keys=new ArrayList<>();for(Iterator<String> it=history.keys();it.hasNext();)keys.add(it.next());Collections.sort(keys);
   for(String d:keys){try{if(LocalDate.parse(d).isBefore(today.minusDays(29)))history.remove(d);}catch(Exception e){history.remove(d);}}
   for(String d:keys){if(history.toString().length()<=512*1024)break;if(!d.equals(date))history.remove(d);}
   while(log.length()>180||log.toString().length()>128*1024)log.remove(0);
   prefs.edit().putString("history_"+region,history.toString()).putString("changes_"+region,log.toString()).apply();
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
 static int[] previous(Context c,String region,String group,LocalDate date,int[] current){int[] previous=new int[48];try{JSONObject d=new JSONObject(Alerts.settings(c).getString("diff_"+region,"{}")).optJSONObject(date+"|"+group);if(d==null||d.optLong("expires")<=System.currentTimeMillis())return previous;String a=d.optString("before"),b=d.optString("after");if(a.length()!=48||b.length()!=48)return previous;for(int i=0;i<48;i++){int v=a.charAt(i)-'0';if(v>=1&&v<=3&&b.charAt(i)-'0'==current[i]&&v!=current[i])previous[i]=v;}}catch(Exception ignored){}return previous;}
 private HistoryStore(){}
}
