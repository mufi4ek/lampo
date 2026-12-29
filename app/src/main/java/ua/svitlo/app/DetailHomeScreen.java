package ua.svitlo.app;
import static ua.svitlo.app.RegionCatalog.*;
import static ua.svitlo.app.ScheduleData.*;
import static ua.svitlo.app.LampoTheme.*;
import static ua.svitlo.app.LampoViews.*;
import android.app.*; import android.os.*; import android.content.*; import android.net.Uri;
import android.graphics.Typeface; import android.graphics.drawable.GradientDrawable;
import android.view.*; import android.widget.*;
import org.json.*; import java.net.*; import java.io.*; import java.nio.charset.StandardCharsets;
import java.time.*; import java.time.format.DateTimeFormatter; import java.util.*; import java.util.concurrent.*; import java.util.zip.GZIPInputStream;
final class DetailHomeScreen {
 private final MainActivity host;
 private final LinearLayout root;
 private final JSONArray addresses;
 private final int selected;
 private final String region,group,message;
 private final JSONObject data;
 private final long fetched;
 private final Runnable showOverview;
 DetailHomeScreen(MainActivity host,LinearLayout root,JSONArray addresses,int selected,String region,String group,JSONObject data,long fetched,String message,Runnable showOverview){this.host=host;this.root=root;this.addresses=addresses;this.selected=selected;this.region=region;this.group=group;this.data=data;this.fetched=fetched;this.message=message;this.showOverview=showOverview;}
 void render(boolean narrowHeader125){
  JSONObject entry=addresses.optJSONObject(selected);
  {LinearLayout addr=host.row();addr.setPadding(host.dp(12),host.dp(6),host.dp(9),host.dp(6));addr.setBackground(host.shape(PANEL,16));host.fixed(addr,new Glyph(host,host.theme,entry==null?"pin":host.placeIcon(entry),entry==null?DIM:host.placeColor(entry)),25,28,0);LinearLayout at=host.column();String name=entry==null?regionName(region):host.placeName(entry);host.add(at,host.text(name,16,TEXT,true),0);host.add(at,host.text("Черга "+group.replace("GPV",""),12,DIM,false),2);host.weighted(addr,at,9);if(entry!=null)host.headerAction(addr,"bell","Сповіщення",()->host.notificationSettings(selected));TextView arrow=host.text("›",25,DIM,false);arrow.setGravity(Gravity.CENTER);host.fixed(addr,arrow,24,38,0);addr.setContentDescription(name+", змінити адресу");addr.setOnClickListener(v->{if(addresses.length()>1){showOverview.run();}else host.manageAddresses();});if(entry!=null)addr.setOnLongClickListener(v->{host.placeActions(selected);return true;});host.add(root,addr,10);}
  if(entry!=null&&!entry.optBoolean("groupOnly",false)&&entry.optLong("addressChecked",0)>0&&System.currentTimeMillis()-entry.optLong("addressChecked",0)>30L*86400000){final int n=selected;TextView recheck=host.text("Давно не перевіряли підчергу · Перевірити ›",12,AMBER,true);recheck.setPadding(0,host.dp(8),0,host.dp(8));recheck.setOnClickListener(v->host.recheckAddress(n,entry));host.add(root,recheck,6);}
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int idx=now.getHour()*2+now.getMinute()/30;int[] a=new int[96];System.arraycopy(host.slots(now.toLocalDate()),0,a,0,48);System.arraycopy(host.slots(now.toLocalDate().plusDays(1)),0,a,48,48);String freshness=Reliability.freshness(data,region,fetched,System.currentTimeMillis());host.lastVisualKey=host.visualKey();boolean offline=!Reliability.validatedInternet127(host);boolean suspended=Reliability.suspended(data);boolean cachedToday=ScheduleWindow.hasData(Arrays.copyOf(a,48));boolean cachedPlan=Reliability.unverified131(host,freshness)&&Reliability.showSaved131(data,region,Arrays.copyOf(a,48))&&!Reliability.suspended(data);int state=(("current".equals(freshness)&&!Reliability.suspended(data))||cachedPlan)?a[idx]:Schedule.UNKNOWN;
  if(offline){LinearLayout warning=host.panel();warning.setBackground(host.shape(0xff393324,14));host.add(warning,host.text("Немає інтернету. Зміни графіка можуть надійти із затримкою.",13,AMBER,true),0);if(Reliability.suspended(data))host.add(warning,host.text("За останніми даними оператор призупинив графіки.",12,DIM,false),4);host.add(root,warning,10);}
  String headline=suspended?("suspended".equals(freshness)&&!offline?"Екстрені відключення":"Екстрені відключення · не підтверджено"):!cachedPlan&&"stale".equals(freshness)?"Графік застарів":state==Schedule.ON?"Світло є":state==Schedule.OFF?"Світла немає":state==Schedule.MAYBE?"Можливе відключення":"Графік недоступний";
  LinearLayout hero=host.column();hero.setPadding(host.dp(16),host.dp(14),host.dp(16),host.dp(14));hero.setBackground(suspended?host.gradient(0xff4d3519,0xff2b2419,20):state==Schedule.ON?host.gradient(0xff1e5436,0xff133524,20):state==Schedule.OFF?host.gradient(0xff661c26,0xff370c16,20):host.shape(PANEL,20));
  LinearLayout heroHeading=host.row();host.fixed(heroHeading,new Glyph(host,host.theme,state==Schedule.OFF?"off":state==Schedule.UNKNOWN?"info":"bulb",suspended?AMBER:host.color(state)),32,32,0);host.weighted(heroHeading,host.text(headline,22,TEXT,true),10);
  if(cachedPlan){TextView mark=host.text("!",14,AMBER,true);mark.setContentDescription("Графік не оновлено");host.fixed(heroHeading,mark,20,24,4);mark.setOnClickListener(v->host.sheet("Графік не оновлено","Показано останній збережений план. Перевірка відбувається у фоні.",l->host.add(l,host.sheetButton("Оновити",true,()->host.refresh(true,false)),8)));}host.add(hero,heroHeading,0);
  ScheduleWindow window=new ScheduleWindow(Arrays.copyOf(a,48),Arrays.copyOfRange(a,48,96),idx);
  long target=("current".equals(freshness)&&!offline&&!Reliability.suspended(data)||cachedPlan)?window.target(now):0;
  if(ScheduleWindow.definite(state)&&target>0){
   TextView time=host.text(HomeStatusText.until(target,now),38,TEXT,true);time.setIncludeFontPadding(false);host.add(hero,time,6);
   host.liveCountdown=host.text(HomeStatusText.caption(target,now,cachedPlan),13,DIM,false);host.add(hero,host.liveCountdown,3);
   View divider=new View(host);divider.setBackgroundColor(host.fg(DIM)&0x44ffffff);LinearLayout.LayoutParams lineParams=new LinearLayout.LayoutParams(-1,host.dp(1));lineParams.topMargin=host.dp(11);hero.addView(divider,lineParams);
   LinearLayout next=host.row();int nextColor=state==Schedule.OFF?GREEN:RED;host.fixed(next,new Glyph(host,host.theme,state==Schedule.OFF?"bulb":"off",nextColor),21,24,0);
   host.weighted(next,host.text((state==Schedule.OFF?"Світло ":"Без світла ")+host.range(window.end,window.nextEnd),16,nextColor,true),8);host.add(hero,next,8);
  }else if(ScheduleWindow.definite(state)){
   host.add(hero,host.text(cachedPlan?"Збережений графік":"За графіком",13,DIM,false),6);
   host.add(hero,host.text(host.range(window.start,window.end),25,TEXT,true),4);
   host.add(hero,host.text("Час наступної зміни невідомий",12,DIM,false),6);
  }else if(suspended){
   host.add(hero,host.text("suspended".equals(freshness)&&!offline?"Стабілізаційні графіки не діють":"За останніми даними графіки не діють",16,AMBER,true),10);
   host.add(hero,host.text("Час увімкнення та вимкнення невідомий. Фактичну наявність світла можна перевірити за голосами спільноти.",13,DIM,false),5);
   String notice=Alerts.notice(data);if(!notice.isEmpty())host.add(hero,host.text(notice,13,TEXT,false),8);
   host.add(hero,host.sheetButton("Оновити статус",false,()->host.refresh(true,false)),10);
  }else host.add(hero,host.text("Немає підтвердженого інтервалу",12,DIM,false),5);
   host.add(root,hero,12);
   if(!suspended&&!offline&&!cachedPlan&&!"current".equals(freshness))host.add(root,host.text("suspended".equals(freshness)?"Планові інтервали нижче можуть не діяти.":"Збережений графік · перевір актуальність",13,AMBER,true),8);
   int blockStart=root.getChildCount();
  if(entry!=null&&!host.simpleHome()&&host.visibleBlock("community"))host.communityCard(entry);
  host.captureBlock("community",blockStart);blockStart=root.getChildCount();
  host.dailyCard167(now.toLocalDate(),a,freshness);host.captureBlock("today",blockStart);blockStart=root.getChildCount();
  if(!suspended&&host.visibleBlock("planner125")&&!host.simpleHome())host.planningCard125();host.captureBlock("planner125",blockStart);blockStart=root.getChildCount();
  if(host.visibleBlock("sun150")&&!host.simpleHome())host.sunCard150();host.captureBlock("sun150",blockStart);blockStart=root.getChildCount();
  if(!suspended&&host.visibleBlock("stats150")&&!host.simpleHome())host.statsCard150(now);host.captureBlock("stats150",blockStart);blockStart=root.getChildCount();
  if(host.visibleBlock("others150")&&!host.simpleHome())host.othersCard150();host.captureBlock("others150",blockStart);blockStart=root.getChildCount();
  JSONObject f=host.fact();String updated=f==null?"":f.optString("update","");host.livePublication=host.meta("cloud",("observed".equals(data==null?"":data.optString("publicationKind"))?"Зафіксовано застосунком: ":"Оператор оновив: ")+(updated.isEmpty()?"невідомо":updated),14);host.liveVerified=host.meta("phone","Остання успішна перевірка: "+(fetched==0?"ще немає даних":Instant.ofEpochMilli(fetched).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))),4);host.captureBlock("source",blockStart);
  host.applyHomeBlocks();
  JSONObject st=data==null?null:data.optJSONObject("lastUpdateStatus");if(st!=null&&"error".equalsIgnoreCase(st.optString("status")))host.add(root,host.text("Джерело повідомляє про помилку оновлення",12,AMBER,false),5);if(!message.isEmpty())host.add(root,host.text(message,12,AMBER,false),5);JSONObject notice=data==null?null:data.optJSONObject("attention");String displayNotice155=OperatorNotice155.visible(notice==null?"":notice.optString("text",""),Reliability.suspended(data));if(!suspended&&!displayNotice155.isEmpty()){TextView warn=host.text("Повідомлення оператора ›",12,AMBER,true);warn.setPadding(0,host.dp(7),0,host.dp(7));warn.setOnClickListener(v->host.sheet("Повідомлення оператора",displayNotice155,l->{}));host.add(root,warn,4);}

 }
}
