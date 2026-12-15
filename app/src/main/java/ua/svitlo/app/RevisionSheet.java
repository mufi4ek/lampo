package ua.svitlo.app;
import static ua.svitlo.app.LampoTheme.*;
import android.widget.*;
import android.view.View;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
/** Address-filtered timeline of observed schedule revisions. */
final class RevisionSheet {
 private final MainActivity a;
 private String key;
 private int days=7,limit=10;
 RevisionSheet(MainActivity activity){a=activity;JSONObject p=a.calculatorAddresses().optJSONObject(a.calculatorSelected());key=p==null?"":Alerts.key(p);}
 private JSONObject selected(){
  JSONArray addresses=a.calculatorAddresses();for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&key.equals(Alerts.key(p)))return p;}return null;
 }
 void show(){
  a.sheet("Історія змін графіка","Локально збережені редакції · не фактичні відключення",l->{
   TextView[] selector=new TextView[1];LinearLayout controls=a.row(),result=a.column();
   TextView[] filters=new TextView[3];int[] periods={1,7,30};
   Runnable render=()->{
    result.removeAllViews();JSONObject p=selected();for(int i=0;i<periods.length;i++){filters[i].setAlpha(days==periods[i]?1f:0.65f);filters[i].setSelected(days==periods[i]);}
    if(p==null){selector[0].setText("Обрати адресу");a.add(result,a.text("Обери збережену адресу.",14,DIM,false),8);return;}
    String region=p.optString("region"),group=p.optString("group");
    selector[0].setText(a.placeName(p)+" · "+group.replace("GPV","")+"  ▾");
    List<JSONObject> items=RevisionHistory.items(a,region,group,days);
    a.add(result,a.text("Зафіксовано змін: "+items.size(),13,DIM,false),6);
    if(items.isEmpty())a.add(result,a.text("За цей період нових редакцій не зафіксовано. Перший актуальний графік є початковим знімком.",14,DIM,false),8);
    for(int i=0;i<Math.min(limit,items.size());i++){
     JSONObject item=items.get(i);ScheduleRevision143.Change change=ScheduleRevision143.compare(item.optString("before"),item.optString("after"));if(change==null)continue;
     LinearLayout box=a.panel();a.add(box,a.text(change.title,17,TEXT,true),0);
     String seen=Instant.ofEpochMilli(item.optLong("observed")).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
     String published=Instant.ofEpochMilli(item.optLong("publication")).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"));
     String date=LocalDate.parse(item.optString("date")).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
     a.add(box,a.text("Графік на "+date+" · отримано "+seen,12,DIM,false),5);
     a.add(box,a.text("Публікація оператора: "+published,12,DIM,false),3);
     a.add(box,a.text(change.body,14,TEXT,false),8);
     a.add(box,a.text("Було · 00:00 – 24:00",12,DIM,true),8);a.add(box,a.dayScale(ScheduleRevision143.decode(change.before)),4);
     a.add(box,a.text("Стало · 00:00 – 24:00",12,DIM,true),7);a.add(box,a.dayScale(ScheduleRevision143.decode(change.after)),4);
     if(change.gained>0)a.add(box,a.text("Додано часу зі світлом: "+ScheduleChanges150.duration(change.gained),12,GREEN,false),6);
     if(change.lost>0)a.add(box,a.text("Додано часу без світла: "+ScheduleChanges150.duration(change.lost),12,RED,false),4);
     a.add(result,box,9);
    }
    if(items.size()>limit)a.add(result,a.action("Показати ще",()->{limit+=10;renderAgain.run();}),8);
   };
   renderAgain=render;
   selector[0]=a.sheetButton("Обрати адресу",false,()->{
    List<String> names=new ArrayList<>(),keys=new ArrayList<>();JSONArray addresses=a.calculatorAddresses();
    for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null){names.add((i+1)+". "+a.placeName(p)+" · "+p.optString("group").replace("GPV",""));keys.add(Alerts.key(p));}}
    if(!names.isEmpty())a.pick("Адреса","Історія спільна для однакової підчерги оператора",names,false,v->{int i=names.indexOf(v);if(i>=0){key=keys.get(i);limit=10;render.run();}});
   });
   a.add(l,selector[0],5);
   for(int i=0;i<periods.length;i++){final int period=periods[i];filters[i]=a.sheetButton(period==1?"Сьогодні":period+" днів",false,()->{days=period;limit=10;render.run();});a.weighted(controls,filters[i],i==0?0:5);}
   a.add(l,controls,6);a.add(l,a.text("Зелений — є · червоний — немає · жовтий — можливо · сірий — невідомо. Однакові підчерги мають спільну історію.",11,DIM,false),7);
   a.add(l,result,5);a.add(l,a.action("Історія до версії 1.6.3",()->{JSONObject p=selected();if(p!=null)a.legacyHistory143(p.optString("region"),p.optString("group"));}),12);render.run();
  });
 }
 private Runnable renderAgain;
}
