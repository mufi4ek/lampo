package ua.svitlo.app;
import android.content.*;
import org.json.*;
import java.time.*;
import java.util.*;

final class HistoryStore {
 static synchronized void record(Context c,String region,JSONObject data){
  if(!Alerts.valid(data,region)||Reliability.suspended(data))return;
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
 private HistoryStore(){}
}
