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
  {LinearLayout addr=host.row();addr.setPadding(host.dp(12),host.dp(10),host.dp(12),host.dp(10));addr.setBackground(host.shape(PANEL,16));host.fixed(addr,new Glyph(host,host.theme,entry==null?"pin":host.placeIcon(entry),entry==null?DIM:host.placeColor(entry)),28,30,0);LinearLayout at=host.column();String name=entry==null?regionName(region):host.placeName(entry);host.add(at,host.text(name,16,TEXT,true),0);host.add(at,host.text(entry==null?"Підчерга "+group.replace("GPV",""):host.placeDetail(entry),12,DIM,false),3);host.weighted(addr,at,9);if(narrowHeader125&&entry!=null)host.headerAction(addr,"bell","Сповіщення",()->host.notificationSettings(selected));Glyph sw=new Glyph(host,host.theme,"swap",DIM);host.fixed(addr,sw,34,34,6);addr.setContentDescription(name+", змінити адресу");addr.setOnClickListener(v->{if(addresses.length()>1){showOverview.run();}else host.manageAddresses();});if(entry!=null)addr.setOnLongClickListener(v->{host.placeActions(selected);return true;});host.add(root,addr,18);}
  if(entry!=null&&!entry.optBoolean("groupOnly",false)&&entry.optLong("addressChecked",0)>0&&System.currentTimeMillis()-entry.optLong("addressChecked",0)>30L*86400000){final int n=selected;TextView recheck=host.text("Давно не перевіряли підчергу · Перевірити ›",12,AMBER,true);recheck.setPadding(0,host.dp(8),0,host.dp(8));recheck.setOnClickListener(v->host.recheckAddress(n,entry));host.add(root,recheck,6);}
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int idx=now.getHour()*2+now.getMinute()/30;int[] a=new int[96];System.arraycopy(host.slots(now.toLocalDate()),0,a,0,48);System.arraycopy(host.slots(now.toLocalDate().plusDays(1)),0,a,48,48);String freshness=Reliability.freshness(data,region,fetched,System.currentTimeMillis());host.lastVisualKey=host.visualKey();boolean offline=!Reliability.validatedInternet127(host);boolean cachedToday=ScheduleWindow.hasData(Arrays.copyOf(a,48));boolean cachedPlan=Reliability.unverified131(host,freshness)&&Reliability.showSaved131(data,region,Arrays.copyOf(a,48))&&!Reliability.suspended(data);int state=(("current".equals(freshness)&&!Reliability.suspended(data))||cachedPlan)?a[idx]:Schedule.UNKNOWN;
  if(offline){LinearLayout warning=host.panel();warning.setBackground(host.shape(0xff393324,14));host.add(warning,host.text("Немає інтернету. Зміни графіка можуть надійти із затримкою.",13,AMBER,true),0);if(Reliability.suspended(data))host.add(warning,host.text("За останніми даними оператор призупинив графіки. Інтервали нижче лише планові.",12,DIM,false),4);host.add(root,warning,10);}
  int from=idx,to=idx+1;while(from>0&&a[from-1]==state)from--;while(to<96&&a[to]==state)to++;
   String headline=cachedPlan?(state==Schedule.ON?"За графіком світло є":state==Schedule.OFF?"За графіком світла немає":state==Schedule.MAYBE?"Можливе відключення":"Графік недоступний"):Reliability.suspended(data)?"Графік не діє":"stale".equals(freshness)?"Графік застарів":state==Schedule.ON?"За графіком світло є":state==Schedule.OFF?"За графіком світла немає":state==Schedule.MAYBE?"Можливе відключення":"Графік недоступний";
   LinearLayout hero=host.row();hero.setPadding(host.dp(14),host.dp(14),host.dp(14),host.dp(14));hero.setBackground(state==Schedule.ON?host.gradient(0xff244c32,0xff13241c,18):state==Schedule.OFF?host.gradient(0xff54272b,0xff28191d,18):host.shape(PANEL,18));host.fixed(hero,new Glyph(host,host.theme,state==Schedule.OFF?"off":state==Schedule.UNKNOWN?"info":"bulb",host.color(state)),42,42,0);LinearLayout heroText=host.column();host.weighted(hero,heroText,12);LinearLayout heroHeading=host.row();host.weighted(heroHeading,host.text(headline,21,TEXT,true),0);if(cachedPlan){TextView mark=host.text("!",14,AMBER,true);mark.setContentDescription("Графік не оновлено");host.fixed(heroHeading,mark,20,24,4);mark.setOnClickListener(v->host.sheet("Графік не оновлено","Показано останній збережений план. Перевірка відбувається у фоні.",l->host.add(l,host.sheetButton("Оновити",true,()->host.refresh(true,false)),8)));}host.add(heroText,heroHeading,0);
   ScheduleWindow window=new ScheduleWindow(Arrays.copyOf(a,48),Arrays.copyOfRange(a,48,96),idx);long target=("current".equals(freshness)&&!offline&&!Reliability.suspended(data)||cachedPlan)?window.target(now):0;
   if(ScheduleWindow.definite(state)){
    int start=window.start;String currentRange=host.range(start,window.end);
    if(start==0){int[] yesterday=host.slots(now.toLocalDate().minusDays(1));int p=48;while(p>0&&yesterday[p-1]==state)p--;if(p<48)currentRange=Schedule.time(p)+" (вчора)–"+(window.end<=48?Schedule.time(window.end):Schedule.time(window.end-48)+" (завтра)");}
    host.add(heroText,host.text(state==Schedule.OFF?"Період відключення":"Період зі світлом",12,DIM,false),9);
    host.add(heroText,host.text(currentRange,18,TEXT,true),2);
    if(target>0){host.liveCountdown=host.text((state==Schedule.ON?"До вимкнення: ":"До увімкнення: ")+ScheduleWindow.duration(target-System.currentTimeMillis()),15,state==Schedule.OFF?GREEN:RED,true);host.add(heroText,host.liveCountdown,9);host.add(heroText,host.text(state==Schedule.OFF?"Наступний період зі світлом":"Наступне відключення",12,DIM,false),9);host.add(heroText,host.text(host.range(window.end,window.nextEnd),16,TEXT,true),2);}
    else host.add(heroText,host.text("Час наступної зміни невідомий",12,DIM,false),8);
   }else host.add(heroText,host.text("Немає підтвердженого інтервалу",12,DIM,false),5);
   host.add(root,hero,12);
   if(!offline&&!cachedPlan&&!"current".equals(freshness))host.add(root,host.text("suspended".equals(freshness)?"Планові інтервали нижче можуть не діяти.":"Збережений графік · перевір актуальність",13,AMBER,true),8);
   int blockStart=root.getChildCount();
  if(entry!=null&&!host.simpleHome()&&host.visibleBlock("community"))host.communityCard(entry);
  host.captureBlock("community",blockStart);blockStart=root.getChildCount();
  host.dailyCard167(now.toLocalDate(),a,freshness);host.captureBlock("today",blockStart);blockStart=root.getChildCount();
  if(host.visibleBlock("planner125")&&!host.simpleHome())host.planningCard125();host.captureBlock("planner125",blockStart);blockStart=root.getChildCount();
  if(host.visibleBlock("sun150")&&!host.simpleHome())host.sunCard150();host.captureBlock("sun150",blockStart);blockStart=root.getChildCount();
  if(host.visibleBlock("stats150")&&!host.simpleHome())host.statsCard150(now);host.captureBlock("stats150",blockStart);blockStart=root.getChildCount();
  if(host.visibleBlock("others150")&&!host.simpleHome())host.othersCard150();host.captureBlock("others150",blockStart);blockStart=root.getChildCount();
  JSONObject f=host.fact();String updated=f==null?"":f.optString("update","");host.livePublication=host.meta("cloud",("observed".equals(data==null?"":data.optString("publicationKind"))?"Зафіксовано застосунком: ":"Оператор оновив: ")+(updated.isEmpty()?"невідомо":updated),14);host.liveVerified=host.meta("phone","Остання успішна перевірка: "+(fetched==0?"ще немає даних":Instant.ofEpochMilli(fetched).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))),4);host.captureBlock("source",blockStart);
  host.applyHomeBlocks();
  JSONObject st=data==null?null:data.optJSONObject("lastUpdateStatus");if(st!=null&&"error".equalsIgnoreCase(st.optString("status")))host.add(root,host.text("Джерело повідомляє про помилку оновлення",12,AMBER,false),5);if(!message.isEmpty())host.add(root,host.text(message,12,AMBER,false),5);JSONObject notice=data==null?null:data.optJSONObject("attention");String displayNotice155=OperatorNotice155.visible(notice==null?"":notice.optString("text",""),Reliability.suspended(data));if(!displayNotice155.isEmpty()){TextView warn=host.text("Повідомлення оператора ›",12,AMBER,true);warn.setPadding(0,host.dp(7),0,host.dp(7));warn.setOnClickListener(v->host.sheet("Повідомлення оператора",displayNotice155,l->{}));host.add(root,warn,4);}

 }
}
