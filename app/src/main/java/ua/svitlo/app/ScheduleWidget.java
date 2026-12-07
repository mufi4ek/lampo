package ua.svitlo.app;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.Bundle;
import android.widget.RemoteViews;
import org.json.*;
import java.time.*;
import java.util.Arrays;

public final class ScheduleWidget extends AppWidgetProvider {
 static SharedPreferences config(Context c){return c.getSharedPreferences("lampo_widgets",Context.MODE_PRIVATE);}
 static java.util.Set<String> regions(Context c){java.util.Set<String> out=new java.util.LinkedHashSet<>();AppWidgetManager m=AppWidgetManager.getInstance(c);for(int id:m.getAppWidgetIds(new ComponentName(c,ScheduleWidget.class))){String r=config(c).getString(id+"_region","");if(!r.isEmpty())out.add(r);}return out;}
 static void refresh(Context c){AppWidgetManager m=AppWidgetManager.getInstance(c);for(int id:m.getAppWidgetIds(new ComponentName(c,ScheduleWidget.class)))update(c,m,id);}
 static String time(int i){return Schedule.time(i);}
 static void update(Context c,AppWidgetManager m,int id){
  SharedPreferences p=config(c),settings=Alerts.settings(c);String region=p.getString(id+"_region",""),group=p.getString(id+"_group","");
  RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.schedule_widget);
  JSONObject entry=null;JSONArray a=Alerts.places(c);for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x!=null&&region.equals(x.optString("region"))&&group.equals(x.optString("group"))){entry=x;break;}}
  String title=entry==null?"ЛампоСвіт":Alerts.label(entry);v.setTextViewText(R.id.widget_name,title);
  String state="Додай або обери адресу",next="",detail="";int ink=0xffafb0b9;
  if(entry!=null){
   JSONObject d=Alerts.read(c,region);long fetched=Alerts.cache(c).getLong("checked_"+region,0);
   try{JSONObject main=new JSONObject(settings.getString("data_"+region,"{}"));if(Alerts.publication(main)>Alerts.publication(d)||(Alerts.publication(main)==Alerts.publication(d)&&settings.getLong("fetched_"+region,0)>fetched)){d=main;fetched=settings.getLong("fetched_"+region,0);}}catch(Exception ignored){}
   ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int at=now.getHour()*2+now.getMinute()/30;int[] slots=Alerts.slots(d,now.toLocalDate(),group);int current=slots[at];int end=at+1;while(end<48&&slots[end]==current)end++;
   String freshness=Reliability.freshness(d,region,fetched,System.currentTimeMillis());boolean stale=!"current".equals(freshness);
   state="suspended".equals(freshness)?"Графіки не діють":stale?"Немає актуального графіка":Schedule.name(current);ink=stale?0xffffd45e:current==Schedule.ON?0xff70ef8e:current==Schedule.OFF?0xffff777c:0xffffd45e;
   if(!stale&&current!=Schedule.UNKNOWN&&end<48&&slots[end]!=Schedule.UNKNOWN)next="До "+time(end);
   if(p.getBoolean(id+"_expanded",false)){StringBuilder b=new StringBuilder(stale?"Збережені інтервали\n":"");for(int i=0;i<48;){int j=i+1;while(j<48&&slots[i]==slots[j])j++;if(j>at)b.append(time(i)).append("–").append(time(j)).append("  ").append(Schedule.name(slots[i])).append("\n");i=j;}detail=b.toString();}
  }
  v.setTextViewText(R.id.widget_state,state);v.setTextColor(R.id.widget_state,ink);v.setTextViewText(R.id.widget_next,next);v.setTextViewText(R.id.widget_detail,detail);v.setViewVisibility(R.id.widget_detail,detail.isEmpty()?android.view.View.GONE:android.view.View.VISIBLE);
  Intent open=new Intent(c,MainActivity.class);if(!region.isEmpty())open.setData(android.net.Uri.parse("https://lampo-svit.pp.ua/share/"+region+"/"+group));open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);v.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,id,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));m.updateAppWidget(id,v);
 }
 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)update(c,m,id);}
 @Override public void onDeleted(Context c,int[] ids){SharedPreferences.Editor e=config(c).edit();for(int id:ids)e.remove(id+"_region").remove(id+"_group").remove(id+"_expanded");e.apply();Alerts.configure(c,false);}
}
