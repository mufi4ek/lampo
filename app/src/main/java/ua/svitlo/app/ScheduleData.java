package ua.svitlo.app;

import org.json.*;
import java.io.IOException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Shared parsing and validation of operator schedule payloads. */
final class ScheduleData {
 static List<String> keys(JSONObject obj){List<String> out=new ArrayList<>();if(obj!=null){Iterator<String> it=obj.keys();while(it.hasNext())out.add(it.next());}out.sort(java.text.Collator.getInstance(Locale.forLanguageTag("uk")));return out;}
 static List<String> arrayStrings(JSONArray a){List<String> out=new ArrayList<>();if(a!=null)for(int i=0;i<a.length();i++){String x=a.optString(i,"");if(!x.isEmpty())out.add(x);}out.sort(java.text.Collator.getInstance(Locale.forLanguageTag("uk")));return out;}
 static int[] slots(JSONObject data,String group,LocalDate day){int[] a=new int[48];JSONObject f=data==null?null:data.optJSONObject("fact"),days=f==null?null:f.optJSONObject("data");if(days==null)return a;Iterator<String> keys=days.keys();while(keys.hasNext()){String k=keys.next();try{if(!Schedule.day(k).equals(day))continue;JSONObject d=days.optJSONObject(k),g=d==null?null:d.optJSONObject(group);if(g==null)continue;for(int i=0;i<24;i++){String s=g.optString(""+(i+1),"");a[i*2]=Schedule.half(s,0);a[i*2+1]=Schedule.half(s,1);}break;}catch(Exception ignored){}}return a;}
 static boolean hasSlots(int[] a){for(int v:a)if(v!=Schedule.UNKNOWN)return true;return false;}
 static boolean providerOld(String s){try{return Duration.between(LocalDateTime.parse(s,DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm")).atZone(Schedule.ZONE),ZonedDateTime.now(Schedule.ZONE)).toHours()>24;}catch(Exception e){return true;}}
 static JSONObject chernivtsiData(JSONObject raw)throws JSONException{
  if(!"chernivtsi".equals(raw.optString("region")))throw new JSONException("Wrong region");
  JSONObject days=new JSONObject(),published=raw.getJSONObject("days");
  for(String date:keys(published)){LocalDate day=LocalDate.parse(date);JSONObject groups=published.getJSONObject(date),out=new JSONObject();
   for(String groupId:keys(groups)){if(!groupId.matches("(?:[1-9]|1[012])"))continue;String slots=groups.getString(groupId);if(!slots.matches("[013]{48}"))continue;JSONObject hours=new JSONObject();
    for(int h=0;h<24;h++){String pair="s"+chernivtsiHalf(slots.charAt(h*2))+chernivtsiHalf(slots.charAt(h*2+1));hours.put(String.valueOf(h+1),pair);}out.put("GPV"+groupId,hours);
   }if(out.length()>0)days.put(String.valueOf(day.atStartOfDay(Schedule.ZONE).toEpochSecond()),out);
  }
  String stamp=OffsetDateTime.parse(raw.getString("updated")).atZoneSameInstant(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm"));
  return new JSONObject().put("regionId","chernivtsi").put("fact",new JSONObject().put("data",days).put("update",stamp));
 }
 static int chernivtsiHalf(char c){return c=='1'?Schedule.ON:c=='0'?Schedule.OFF:c=='3'?Schedule.MAYBE:Schedule.UNKNOWN;}
 static boolean usable(JSONObject j,String id){if(j==null)return false;JSONObject f=j.optJSONObject("fact");return id.equals(j.optString("regionId"))&&f!=null&&f.optJSONObject("data")!=null&&(f.optJSONObject("data").length()>0||("official".equals(j.optString("sourceOrigin"))&&("notice".equals(j.optString("publicationKind"))||Reliability.suspended(j))));}
 static long stamp(JSONObject j){return Alerts.publication(j);}
 static boolean today(JSONObject j){try{JSONObject days=j.getJSONObject("fact").getJSONObject("data");for(String k:keys(days))if(Schedule.day(k).equals(LocalDate.now(Schedule.ZONE)))return true;}catch(Exception ignored){}return false;}
 static JSONObject compact(JSONObject j)throws JSONException{JSONObject f=j.getJSONObject("fact");return new JSONObject().put("regionId",j.getString("regionId")).put("fact",new JSONObject().put("update",f.optString("update",f.optString("updateFact"))).put("data",f.getJSONObject("data"))).put("attention",j.opt("attention")).put("lastUpdateStatus",j.opt("lastUpdateStatus")).put("source",j.optString("source")).put("sourceKind",j.optString("sourceKind")).put("sourceOrigin",j.optString("sourceOrigin")).put("dataStatus",j.opt("dataStatus")).put("operationalNotice",j.opt("operationalNotice")).put("operationalEvent",j.opt("operationalEvent")).put("publicationKind",j.optString("publicationKind")).put("scheduleSuspended",Reliability.suspended(j)).put("revision",j.optString("revision"));}
 static void validateMirror(JSONObject j,String id)throws JSONException{
  JSONObject days=j.getJSONObject("fact").getJSONObject("data");for(String date:keys(days)){try{LocalDate d=Schedule.day(date);if(d.isBefore(LocalDate.now(Schedule.ZONE).minusDays(1))||d.isAfter(LocalDate.now(Schedule.ZONE).plusDays(1))){days.remove(date);continue;}}catch(Exception e){days.remove(date);continue;}JSONObject groups=days.optJSONObject(date);if(groups==null){days.remove(date);continue;}for(String g:keys(groups)){if(!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?")||("kyiv".equals(id)&&!g.matches("GPV(?:[1-9]|[1-5][0-9]|60)\\.1"))||("dnipro".equals(id)&&!g.matches("GPV(?:[1-9]|1[0-8])\\.1"))){groups.remove(g);continue;}JSONObject hrs=groups.optJSONObject(g);if(hrs==null){groups.remove(g);continue;}JSONObject normalized=new JSONObject();boolean known=false;for(int h=1;h<=24;h++){String k=String.valueOf(h),v=hrs.optString(k);int a=Schedule.half(v,0),b=Schedule.half(v,1);if(a!=Schedule.UNKNOWN||b!=Schedule.UNKNOWN)known=true;normalized.put(k,"s"+a+b);}if(known)groups.put(g,normalized);else groups.remove(g);}if(groups.length()==0)days.remove(date);}if(!today(j))throw new JSONException("Missing validated schedule");
 }
 static JSONObject directData(String html)throws Exception{java.util.regex.Matcher m=java.util.regex.Pattern.compile("DisconSchedule\\.fact\\s*=\\s*").matcher(html);while(m.find()){int start=m.end();if(start<html.length()&&html.charAt(start)=='{'){try{JSONObject f=(JSONObject)new JSONTokener(html.substring(start)).nextValue();return new JSONObject().put("regionId","kyiv-region").put("fact",f);}catch(Exception ignored){}}}throw new IOException("Графік відсутній у HTML");}
 private ScheduleData() {}
}
