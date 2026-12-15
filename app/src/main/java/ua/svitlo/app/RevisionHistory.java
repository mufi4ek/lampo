package ua.svitlo.app;
import android.content.*;
import org.json.*;
import java.time.*;
import java.util.*;
/** Stores observed changes by region/subgroup/date, not by private street or residence. */
final class RevisionHistory {
 private static final int MAX_BYTES=192*1024;
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("lampo_schedule_revisions143",Context.MODE_PRIVATE);}
 private static JSONObject read(Context c,String region){try{return new JSONObject(prefs(c).getString(region,"{}"));}catch(Exception e){return new JSONObject();}}
 static synchronized void record(Context c,String region,JSONObject data,long checked){
  long now=System.currentTimeMillis(),published=Alerts.publication(data);
  if(!"current".equals(Reliability.freshness(data,region,checked,now))||Reliability.suspended(data))return;
  try{
   JSONObject old=read(c,region);
   if(!ScheduleRevision143.newer(published,checked,old.optLong("publication"),old.optLong("checked")))return;
   JSONObject baseline=old.optJSONObject("baseline");if(baseline==null)baseline=new JSONObject();
   JSONArray log=old.optJSONArray("items");if(log==null)log=new JSONArray();
   JSONArray saved=Alerts.places(c);Set<String> groups=new TreeSet<>();
   for(int i=0;i<saved.length();i++){JSONObject a=saved.optJSONObject(i);if(a!=null&&region.equals(a.optString("region"))&&a.optString("group").matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))groups.add(a.optString("group"));}
   LocalDate today=LocalDate.now(Schedule.ZONE);JSONObject next=new JSONObject();
   for(String group:groups)for(int day=0;day<2;day++){
    LocalDate date=today.plusDays(day);String key=date+"|"+group;
    String after=ScheduleRevision143.encode(Alerts.slots(data,date,group)),before=baseline.optString(key,"");
    next.put(key,after);ScheduleRevision143.Change diff=ScheduleRevision143.compare(before,after);
    if(diff!=null)log.put(new JSONObject().put("date",date.toString()).put("group",group).put("observed",now).put("publication",published).put("before",diff.before).put("after",diff.after));
   }
   JSONArray retained=new JSONArray();for(int i=0;i<log.length();i++){JSONObject item=log.optJSONObject(i);if(item!=null&&!ScheduleRevision143.expired(item.optLong("observed"),now))retained.put(item);}
   while(retained.length()>ScheduleRevision143.MAX_ITEMS||retained.toString().length()>MAX_BYTES)retained.remove(0);
   JSONObject state=new JSONObject().put("publication",published).put("checked",checked).put("baseline",next).put("items",retained);
   prefs(c).edit().putString(region,state.toString()).apply();
  }catch(JSONException|RuntimeException ignored){}
 }
 static synchronized List<JSONObject> items(Context c,String region,String group,int days){
  ArrayList<JSONObject> out=new ArrayList<>();JSONArray rows=read(c,region).optJSONArray("items");if(rows==null)return out;
  long now=System.currentTimeMillis();LocalDate first=LocalDate.now(Schedule.ZONE).minusDays(Math.max(1,Math.min(30,days))-1);
  for(int i=rows.length()-1;i>=0;i--){JSONObject item=rows.optJSONObject(i);if(item==null||!group.equals(item.optString("group"))||ScheduleRevision143.expired(item.optLong("observed"),now))continue;
   try{LocalDate observed=Instant.ofEpochMilli(item.getLong("observed")).atZone(Schedule.ZONE).toLocalDate();if(!observed.isBefore(first)&&ScheduleRevision143.compare(item.optString("before"),item.optString("after"))!=null)out.add(item);}catch(Exception ignored){}
  }
  return out;
 }
 private RevisionHistory(){}
}
