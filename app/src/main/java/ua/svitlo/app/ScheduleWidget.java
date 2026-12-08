package ua.svitlo.app;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;
import org.json.*;
import java.time.*;
import java.util.*;

/** One renderer for the five new widget providers and the legacy provider. */
public class ScheduleWidget extends AppWidgetProvider {
 public static final class One extends ScheduleWidget {}
 public static final class Two extends ScheduleWidget {}
 public static final class Wide extends ScheduleWidget {}
 public static final class Tall extends ScheduleWidget {}
 public static final class Large extends ScheduleWidget {}
 public static final class Multi extends ScheduleWidget {}
 static final String OPEN="ua.lampa.app.WIDGET_OPEN",BELL="ua.lampa.app.WIDGET_BELL",REFRESH="ua.lampa.app.WIDGET_REFRESH";
 private static final Class<?>[] PROVIDERS={ScheduleWidget.class,One.class,Two.class,Wide.class,Tall.class,Large.class,Multi.class};
 static boolean multi(Context c,int id){AppWidgetProviderInfo info=AppWidgetManager.getInstance(c).getAppWidgetInfo(id);return info!=null&&new ComponentName(c,Multi.class).equals(info.provider);}
 static SharedPreferences config(Context c){return c.getSharedPreferences("lampo_widgets",Context.MODE_PRIVATE);}
 static boolean valid(AppWidgetProviderInfo info,Context c){if(info==null)return false;for(Class<?> cls:PROVIDERS)if(new ComponentName(c,cls).equals(info.provider))return true;return false;}
 static List<Integer> ids(Context c){AppWidgetManager m=AppWidgetManager.getInstance(c);List<Integer> out=new ArrayList<>();for(Class<?> cls:PROVIDERS)for(int id:m.getAppWidgetIds(new ComponentName(c,cls)))out.add(id);return out;}
 static int index(Context c,int id,JSONArray addresses){
  if(!valid(AppWidgetManager.getInstance(c).getAppWidgetInfo(id),c))return -1;
  SharedPreferences p=config(c);String key=p.getString(id+"_key","");String region=p.getString(id+"_region",""),group=p.getString(id+"_group","");int result=-1;
  for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a==null)continue;boolean match=!key.isEmpty()?key.equals(Alerts.key(a)):region.equals(a.optString("region"))&&group.equals(a.optString("group"));if(match){if(result!=-1)return -1;result=i;}}
  if(result>=0&&key.isEmpty())p.edit().putString(id+"_key",Alerts.key(addresses.optJSONObject(result))).apply();
  return result;
 }
 static void bind(Context c,int id,JSONObject place,boolean showAddress){config(c).edit().putString(id+"_key",Alerts.key(place)).putString(id+"_region",place.optString("region")).putString(id+"_group",place.optString("group")).putBoolean(id+"_showAddress",showAddress).apply();}
 static void rebind(Context c,String old,JSONObject place){for(int id:ids(c)){if(old.equals(config(c).getString(id+"_key","")))bind(c,id,place,config(c).getBoolean(id+"_showAddress",false));try{JSONArray keys=new JSONArray(config(c).getString(id+"_multi","[]"));boolean change=false;for(int k=0;k<keys.length();k++)if(old.equals(keys.optString(k))){keys.put(k,Alerts.key(place));change=true;}if(change)config(c).edit().putString(id+"_multi",keys.toString()).apply();}catch(Exception ignored){}}}
 static Set<String> regions(Context c){Set<String> out=new LinkedHashSet<>();JSONArray a=Alerts.places(c);for(int id:ids(c)){if(multi(c,id)){for(int i:multiIndices(c,id,a))out.add(a.optJSONObject(i).optString("region"));continue;}int i=index(c,id,a);if(i>=0)out.add(a.optJSONObject(i).optString("region"));}out.remove("");return out;}
 static void refresh(Context c){AppWidgetManager m=AppWidgetManager.getInstance(c);for(int id:ids(c))update(c,m,id);}
 static long nextUpdate(Context c){long now=System.currentTimeMillis(),next=Long.MAX_VALUE;Set<String> regions=regions(c);if(regions.isEmpty())return next;ZonedDateTime z=Instant.ofEpochMilli(now).atZone(Schedule.ZONE);for(String region:regions){AddressSchedules.Snapshot s=AddressSchedules.read(c,region);if("current".equals(Reliability.freshness(s.data,region,s.checked,now))){long expiry=s.checked+Reliability.FRESH+1000;long boundary=ScheduleWindow.boundary(z.toLocalDate(),z.getHour()*2+z.getMinute()/30+1).toInstant().toEpochMilli()+1000;if(boundary>now)next=Math.min(next,boundary);if(expiry>now)next=Math.min(next,expiry);}}return next;}
 static android.graphics.Bitmap addressIcon(Context c,JSONObject entry){String kind=entry.optString("icon","pin");if("man".equals(kind)||"woman".equals(kind))kind="person";if("hamster".equals(kind))kind="shop";if(!Arrays.asList("home","work","village","person","hospital","dog","cat","shop","heart","family","school","car","star","bookmark","pin").contains(kind))kind="pin";LampoViews.Glyph v=new LampoViews.Glyph(c,new LampoTheme(c,null),kind,entry.optInt("iconColor",LampoTheme.AMBER)|0xff000000);int size=64;v.layout(0,0,size,size);android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(size,size,android.graphics.Bitmap.Config.ARGB_8888);v.draw(new android.graphics.Canvas(b));return b;}
 static int icon(int state){return state==Schedule.ON?R.drawable.widget_zap:state==Schedule.OFF?R.drawable.widget_zap_off:R.drawable.widget_zap_unknown;}
 static int ink(int state){return state==Schedule.ON?0xff70ef8e:state==Schedule.OFF?0xffff777c:0xffffd45e;}
 static String label(int state){return state==Schedule.ON?"Є":state==Schedule.OFF?"Немає":state==Schedule.MAYBE?"Можливо":"Невідомо";}
 static String duration(int halves){return (halves/2)+" год"+(halves%2==0?"":" 30 хв");}
 static void show(RemoteViews v,int id,boolean visible){v.setViewVisibility(id,visible?View.VISIBLE:View.GONE);}
 static PendingIntent launch(Context c,int id,String action){Intent i=new Intent(c,MainActivity.class).setAction(action).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);return PendingIntent.getActivity(c,id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static PendingIntent configure(Context c,int id){Intent i=new Intent(c,WidgetConfig.class).setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);return PendingIntent.getActivity(c,id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static PendingIntent refreshIntent(Context c,int id){Intent i=new Intent(c,ScheduleWidget.class).setAction(REFRESH).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);return PendingIntent.getBroadcast(c,id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static void update(Context c,AppWidgetManager m,int id){
  AppWidgetProviderInfo info=m.getAppWidgetInfo(id);if(!valid(info,c))return;if(multi(c,id)){updateMulti(c,m,id);return;}
  Bundle opts=m.getAppWidgetOptions(id);int w=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,info.minWidth),h=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,info.minHeight);
  // Provider dimensions are pixels; host options are dp. Use a density conversion only for missing options.
  if(!opts.containsKey(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH))w=(int)(info.minWidth/c.getResources().getDisplayMetrics().density);
  if(!opts.containsKey(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT))h=(int)(info.minHeight/c.getResources().getDisplayMetrics().density);
  boolean tiny=w<95||h<90,wide=!tiny&&w>=175&&h<165,tall=!tiny&&h>=165,large=tall&&w>=175;
  WidgetLayoutBudget budget=new WidgetLayoutBudget(w,h,c.getResources().getConfiguration().fontScale,wide);
  RemoteViews v=new RemoteViews(c.getPackageName(),wide?R.layout.schedule_widget_wide:R.layout.schedule_widget);
  boolean glass=config(c).getBoolean(id+"_glass",false),trans=glass&&config(c).getBoolean(id+"_transparent",true);v.setInt(R.id.widget_root,"setBackgroundResource",trans?R.drawable.widget_trans_root:glass?R.drawable.widget_glass:R.drawable.widget_flat);v.removeAllViews(R.id.widget_rows);
  JSONArray addresses=Alerts.places(c);int index=index(c,id,addresses);JSONObject entry=addresses.optJSONObject(index);
  v.setOnClickPendingIntent(R.id.widget_root,entry==null?configure(c,id):launch(c,id,OPEN));v.setOnClickPendingIntent(R.id.widget_bell,entry==null?configure(c,id):launch(c,id,BELL));v.setOnClickPendingIntent(R.id.widget_refresh,refreshIntent(c,id));v.setOnClickPendingIntent(R.id.widget_config,configure(c,id));
  show(v,R.id.widget_header,budget.header);show(v,R.id.widget_name,true);show(v,R.id.widget_group,w>=68);show(v,R.id.widget_logo,w>=68);show(v,R.id.widget_status_icon,w>=54);show(v,R.id.widget_future,false);show(v,R.id.widget_actions,budget.actions);show(v,R.id.widget_rows,budget.rows>0);show(v,R.id.widget_totals,budget.totals);show(v,R.id.widget_freshness,budget.freshness);
  v.setTextViewTextSize(R.id.widget_state,android.util.TypedValue.COMPLEX_UNIT_SP,tiny?11:17);v.setTextViewTextSize(R.id.widget_next,android.util.TypedValue.COMPLEX_UNIT_SP,tiny?10:12);v.setTextViewTextSize(R.id.widget_name,android.util.TypedValue.COMPLEX_UNIT_SP,tiny?9:13);v.setTextViewTextSize(R.id.widget_group,android.util.TypedValue.COMPLEX_UNIT_SP,tiny?9:11);
  v.setTextViewText(R.id.widget_name,"Адреса");v.setTextViewText(R.id.widget_group,"");v.setTextViewText(R.id.widget_next,"");v.setTextViewText(R.id.widget_future,"");v.setTextViewText(R.id.widget_totals,"");v.setTextViewText(R.id.widget_freshness,"");
  int state=Schedule.UNKNOWN;String status="Обрати",next="адресу";
  if(entry!=null){
   String region=entry.optString("region"),group=entry.optString("group");String title=entry.optString("name","").trim();if(config(c).getBoolean(id+"_showAddress",false))title=entry.optString("address",title);if(title.isEmpty())title="Адреса";
   v.setTextViewText(R.id.widget_name,title);v.setTextViewText(R.id.widget_group,group.replace("GPV",""));v.setImageViewBitmap(R.id.widget_logo,addressIcon(c,entry));v.setContentDescription(R.id.widget_header,title+", підчерга "+group.replace("GPV",""));
   AddressSchedules.Snapshot snap=AddressSchedules.read(c,region);ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);String fresh=Reliability.freshness(snap.data,region,snap.checked,now.toInstant().toEpochMilli());
   int[] today=ScheduleData.slots(snap.data,group,now.toLocalDate()),tomorrow=ScheduleData.slots(snap.data,group,now.toLocalDate().plusDays(1));int at=now.getHour()*2+now.getMinute()/30;ScheduleWindow win=new ScheduleWindow(today,tomorrow,at);
   if("current".equals(fresh)){
    state=win.state;status=label(state);next=win.state!=Schedule.UNKNOWN&&win.next!=Schedule.UNKNOWN&&win.end<96?"до "+ScheduleWindow.time(win.end):"Далі невідомо";
    if(win.state==Schedule.UNKNOWN)next="Немає даних";
    v.setTextViewText(R.id.widget_future,win.next!=Schedule.UNKNOWN&&win.end<96?"Потім: "+label(win.next).toLowerCase(Locale.ROOT)+" · "+ScheduleWindow.range(win.end,win.nextEnd):"Наступний стан невідомий");
    int cap=budget.rows;
    List<WidgetIntervals.Row> rows=cap==0?Collections.emptyList():WidgetIntervals.rows(today,tomorrow,at,cap,large&&h>=230);
    for(WidgetIntervals.Row r:rows){RemoteViews line=new RemoteViews(c.getPackageName(),R.layout.widget_interval_row);line.setImageViewResource(R.id.widget_row_icon,icon(r.state));line.setTextViewText(R.id.widget_row_time,ScheduleWindow.range(r.start,r.end));line.setInt(R.id.widget_row,"setBackgroundResource",r.active?(glass?R.drawable.widget_glass_active:R.drawable.widget_active):(glass?R.drawable.widget_glass_interval:R.drawable.widget_interval));line.setContentDescription(R.id.widget_row,Schedule.name(r.state)+" "+ScheduleWindow.range(r.start,r.end));v.addView(R.id.widget_rows,line);}
    int on=ScheduleWindow.count(today,Schedule.ON),off=ScheduleWindow.count(today,Schedule.OFF),unknown=48-on-off;
    v.setTextViewText(R.id.widget_totals,"Зі світлом "+duration(on)+" · Без "+duration(off)+(unknown>0?" · Інше "+duration(unknown):""));
    v.setTextViewText(R.id.widget_freshness,"За графіком · "+Instant.ofEpochMilli(snap.checked).atZone(Schedule.ZONE).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
   }else{status="suspended".equals(fresh)?"Не діє":"stale".equals(fresh)?"Застарів":"Невідомо";next="Оновити";v.setTextViewText(R.id.widget_freshness,"Не підтверджено");show(v,R.id.widget_rows,false);show(v,R.id.widget_totals,false);show(v,R.id.widget_future,false);}
  }else{show(v,R.id.widget_rows,false);show(v,R.id.widget_logo,false);show(v,R.id.widget_group,false);show(v,R.id.widget_totals,false);show(v,R.id.widget_future,false);show(v,R.id.widget_freshness,false);}
  v.setInt(R.id.widget_status_panel,"setBackgroundResource",glass?(state==Schedule.ON?R.drawable.widget_glass_on:state==Schedule.OFF?R.drawable.widget_glass_off:R.drawable.widget_glass_interval):(state==Schedule.ON?R.drawable.widget_on:state==Schedule.OFF?R.drawable.widget_off:R.drawable.widget_interval));v.setTextViewText(R.id.widget_state,status);v.setTextColor(R.id.widget_state,ink(state));v.setImageViewResource(R.id.widget_status_icon,icon(state));v.setTextViewText(R.id.widget_next,next);v.setContentDescription(R.id.widget_status_panel,status+" "+next);m.updateAppWidget(id,v);
 }
 @Override public void onReceive(Context c,Intent i){if(REFRESH.equals(i.getAction())){int id=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);if(!valid(AppWidgetManager.getInstance(c).getAppWidgetInfo(id),c))return;long now=System.currentTimeMillis();SharedPreferences p=config(c);if(now-p.getLong("manualRefresh",0)>15000){p.edit().putLong("manualRefresh",now).apply();Alerts.configure(c,true);Reliability.syncSoon(c);}update(c,AppWidgetManager.getInstance(c),id);return;}super.onReceive(c,i);}
 @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids)update(c,m,id);Alerts.configure(c,false);}
 @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){update(c,m,id);}
 @Override public void onDeleted(Context c,int[] ids){SharedPreferences.Editor e=config(c).edit();for(int id:ids)for(String key:new String[]{"_key","_region","_group","_expanded","_showAddress","_glass","_transparent","_multi"})e.remove(id+key);e.apply();Alerts.configure(c,false);}
 @Override public void onRestored(Context c,int[] oldIds,int[] newIds){SharedPreferences p=config(c);SharedPreferences.Editor e=p.edit();for(int i=0;i<Math.min(oldIds.length,newIds.length);i++){for(String k:new String[]{"_key","_region","_group"})e.putString(newIds[i]+k,p.getString(oldIds[i]+k,""));e.putBoolean(newIds[i]+"_showAddress",p.getBoolean(oldIds[i]+"_showAddress",false));e.putBoolean(newIds[i]+"_glass",p.getBoolean(oldIds[i]+"_glass",false));e.putBoolean(newIds[i]+"_transparent",p.getBoolean(oldIds[i]+"_transparent",true));e.putString(newIds[i]+"_multi",p.getString(oldIds[i]+"_multi","[]"));}e.apply();refresh(c);}

 static List<Integer> multiIndices(Context c,int id,JSONArray addresses){List<Integer> out=new ArrayList<>();try{JSONArray keys=new JSONArray(config(c).getString(id+"_multi","[]"));for(int k=0;k<Math.min(keys.length(),12);k++)for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&keys.optString(k).equals(Alerts.key(p))&&!out.contains(i)){out.add(i);break;}}}catch(Exception ignored){}return out;}
 static PendingIntent openMulti(Context c,int id,int position){Intent i=new Intent(c,MainActivity.class).setAction("ua.lampa.app.WIDGET_MULTI_OPEN").setData(android.net.Uri.parse("lampo-widget://multi/"+id+"/"+position)).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("position",position).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);return PendingIntent.getActivity(c,id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static void updateMulti(Context c,AppWidgetManager m,int id){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_multi);boolean glass=config(c).getBoolean(id+"_glass",false),trans=glass&&config(c).getBoolean(id+"_transparent",true);v.setInt(R.id.widget_multi_root,"setBackgroundResource",trans?R.drawable.widget_trans_root:glass?R.drawable.widget_glass:R.drawable.widget_flat);v.setOnClickPendingIntent(R.id.widget_multi_config,configure(c,id));v.setOnClickPendingIntent(R.id.widget_multi_refresh,refreshIntent(c,id));v.removeAllViews(R.id.widget_multi_rows);JSONArray a=Alerts.places(c);List<Integer> indices=multiIndices(c,id,a);Bundle opts=m.getAppWidgetOptions(id);int h=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,180);int limit=Math.max(1,Math.min(12,(h-52)/40));ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);for(int k=0;k<Math.min(limit,indices.size());k++){JSONObject p=a.optJSONObject(indices.get(k));String r=p.optString("region"),g=p.optString("group"),title=p.optString("name").trim();if(config(c).getBoolean(id+"_showAddress",false))title=p.optString("address",title);if(title.isEmpty())title="Адреса";AddressSchedules.Snapshot s=AddressSchedules.read(c,r);int state=Schedule.UNKNOWN;String until="Не підтверджено";if("current".equals(Reliability.freshness(s.data,r,s.checked,System.currentTimeMillis()))){ScheduleWindow win=new ScheduleWindow(ScheduleData.slots(s.data,g,now.toLocalDate()),ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1)),now.getHour()*2+now.getMinute()/30);state=win.state;until=state!=Schedule.UNKNOWN&&win.next!=Schedule.UNKNOWN&&win.end<96?"до "+ScheduleWindow.time(win.end):"Далі невідомо";}RemoteViews line=new RemoteViews(c.getPackageName(),R.layout.widget_multi_row);line.setImageViewBitmap(R.id.multi_place,addressIcon(c,p));line.setTextViewText(R.id.multi_name,title+" · "+g.replace("GPV",""));line.setTextViewText(R.id.multi_status,label(state)+" · "+until);line.setTextColor(R.id.multi_status,ink(state));line.setImageViewResource(R.id.multi_zap,icon(state));line.setInt(R.id.multi_row,"setBackgroundResource",trans?R.drawable.widget_trans_root:glass?R.drawable.widget_glass_interval:R.drawable.widget_interval);line.setOnClickPendingIntent(R.id.multi_row,openMulti(c,id,k));v.addView(R.id.widget_multi_rows,line);}v.setTextViewText(R.id.widget_multi_hint,indices.isEmpty()?"Обери адреси":indices.size()>limit?"Ще "+(indices.size()-limit)+" · збільш віджет":"");v.setViewVisibility(R.id.widget_multi_hint,indices.isEmpty()||indices.size()>limit?View.VISIBLE:View.GONE);m.updateAppWidget(id,v);}
}
