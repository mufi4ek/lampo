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
 private String filter="all";
 RevisionSheet(MainActivity activity){this(activity,null);}
 RevisionSheet(MainActivity activity,String selectedKey){a=activity;JSONObject p=a.calculatorAddresses().optJSONObject(a.calculatorSelected());key=selectedKey!=null?selectedKey:p==null?"":Alerts.key(p);}
 private JSONObject selected(){
  JSONArray addresses=a.calculatorAddresses();for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&key.equals(Alerts.key(p)))return p;}return null;
 }
 void show(){
  a.sheet("Історія змін графіка","Локально збережені редакції · не фактичні відключення",l->{
   TextView[] selector=new TextView[1];LinearLayout controls=a.row(),result=a.column();
   TextView[] filters=new TextView[3];int[] periods={1,7,30};
   TextView[] kinds=new TextView[4];String[] keys158={"all","gained","lost","uncertain"},labels158={"Усі","Більше світла","Менше світла","Уточнення"};
   Runnable render=()->{
    result.removeAllViews();JSONObject p=selected();for(int i=0;i<periods.length;i++){filters[i].setAlpha(days==periods[i]?1f:0.65f);filters[i].setSelected(days==periods[i]);}
    for(int i=0;i<kinds.length;i++){kinds[i].setAlpha(filter.equals(keys158[i])?1f:0.65f);kinds[i].setSelected(filter.equals(keys158[i]));}
    if(p==null){selector[0].setText("Обрати адресу");a.add(result,a.text("Обери збережену адресу.",14,DIM,false),8);return;}
    String region=p.optString("region"),group=p.optString("group");
    selector[0].setText(a.placeName(p)+" · "+group.replace("GPV","")+"  ▾");
    List<JSONObject> items=new ArrayList<>();int gained=0,lost=0;
    for(JSONObject item:RevisionHistory.items(a,region,group,days)){ScheduleRevision143.Change c=ScheduleRevision143.compare(item.optString("before"),item.optString("after"));if(!ScheduleRevision143.matches(c,filter))continue;items.add(item);gained+=c.gained;lost+=c.lost;}
    LinearLayout summary=a.panel();a.add(summary,a.text("Зафіксовано змін: "+items.size(),16,TEXT,true),0);
    a.add(summary,a.text("Додано часу зі світлом: "+ScheduleChanges150.duration(gained),13,GREEN,false),6);
    a.add(summary,a.text("Додано часу без світла: "+ScheduleChanges150.duration(lost),13,RED,false),4);
    a.add(summary,a.text("Сума редакцій, не фактичний час. Один інтервал може змінитися кілька разів.",12,DIM,false),5);a.add(result,summary,6);
    if(items.isEmpty())a.add(result,a.text("За цим фільтром змін не зафіксовано. Перший актуальний графік є початковим знімком.",14,DIM,false),8);
    for(int i=0;i<Math.min(limit,items.size());i++){
     JSONObject item=items.get(i);ScheduleRevision143.Change change=ScheduleRevision143.compare(item.optString("before"),item.optString("after"));if(change==null)continue;
     LinearLayout box=a.panel();a.add(box,a.text(change.title,17,TEXT,true),0);
     String seen=Instant.ofEpochMilli(item.optLong("observed")).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
     String published=Instant.ofEpochMilli(item.optLong("publication")).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"));
     String date=LocalDate.parse(item.optString("date")).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
     a.add(box,a.text("Графік на "+date+" · отримано "+seen,12,DIM,false),5);
     a.add(box,a.text("Публікація оператора: "+published,12,DIM,false),3);
     List<ScheduleRevision143.Interval> intervals=ScheduleRevision143.intervals(change.before,change.after);
     LinearLayout changes=a.column();a.add(box,changes,8);
     for(int j=0;j<Math.min(4,intervals.size());j++)addInterval(changes,intervals.get(j));
     if(intervals.size()>4){
      LinearLayout more=a.column();more.setVisibility(View.GONE);
      for(int j=4;j<intervals.size();j++)addInterval(more,intervals.get(j));
      TextView toggle=a.action("Ще "+(intervals.size()-4)+" інтервалів",()->{});
      toggle.setOnClickListener(v->{boolean open=more.getVisibility()!=View.VISIBLE;more.setVisibility(open?View.VISIBLE:View.GONE);toggle.setText(open?"Згорнути":"Ще "+(intervals.size()-4)+" інтервалів");});
      a.add(box,more,0);a.add(box,toggle,5);
     }
     if(change.gained>0)a.add(box,a.text("Додано часу зі світлом: "+ScheduleChanges150.duration(change.gained),13,GREEN,false),8);
     if(change.lost>0)a.add(box,a.text("Додано часу без світла: "+ScheduleChanges150.duration(change.lost),13,RED,false),4);
     if(change.gained>0&&change.lost>0){int net=change.gained-change.lost;a.add(box,a.text(net==0?"Загальна тривалість відомих відключень не змінилась":(net>0?"Відомий час зі світлом збільшився на ":"Відомий час без світла збільшився на ")+ScheduleChanges150.duration(Math.abs(net)),12,DIM,false),4);}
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
   a.add(l,controls,6);
   for(int row=0;row<2;row++){LinearLayout kindRow=a.row();for(int col=0;col<2;col++){int i=row*2+col;final String chosen=keys158[i];kinds[i]=a.sheetButton(labels158[i],false,()->{filter=chosen;limit=10;render.run();});a.weighted(kindRow,kinds[i],col==0?0:5);}a.add(l,kindRow,5);}
   a.add(l,a.text("Показано лише змінені відомі інтервали. Однакові підчерги мають спільну історію.",11,DIM,false),7);
   a.add(l,result,5);a.add(l,a.action("Історія до версії 1.6.3",()->{JSONObject p=selected();if(p!=null)a.legacyHistory143(p.optString("region"),p.optString("group"));}),12);render.run();
  });
 }
 private static int stateColor(int state){return state==Schedule.ON?GREEN:state==Schedule.OFF?RED:state==Schedule.MAYBE?AMBER:DIM;}
 private void addInterval(LinearLayout root,ScheduleRevision143.Interval interval){
  LinearLayout row=a.column();row.setPadding(a.dp(10),a.dp(8),a.dp(10),a.dp(8));
  row.setBackground(a.shape(PANEL,12));
  LinearLayout head=a.row();
  a.weighted(head,a.text(interval.time(),15,TEXT,true),0);
  head.addView(a.text(ScheduleChanges150.duration(interval.minutes()),12,DIM,false));
  a.add(row,head,0);
  a.add(row,a.text("Було: "+Schedule.name(interval.before),13,DIM,false),5);
  a.add(row,a.text("Стало: "+Schedule.name(interval.after),14,stateColor(interval.after),true),3);
  a.add(root,row,5);
 }
 private Runnable renderAgain;
}
