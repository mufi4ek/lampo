package ua.svitlo.app;
import static ua.svitlo.app.LampoTheme.*;
import android.content.SharedPreferences;
import android.widget.*;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
/** Address-scoped planned statistics, rendered without color-only bars. */
final class StatisticsPage {
 private final MainActivity a;
 private final SharedPreferences prefs;
 private String key;
 private int days,limit=7;
 private final Locale uk=Locale.forLanguageTag("uk-UA");
 StatisticsPage(MainActivity activity){
  a=activity;prefs=Alerts.settings(a);
  key=prefs.getString("statisticsAddress145","");
  if(selected()==null){JSONObject p=a.calculatorAddresses().optJSONObject(a.calculatorSelected());if(p==null)p=a.calculatorAddresses().optJSONObject(0);key=p==null?"":Alerts.key(p);}
  days=prefs.getInt("statisticsDays145",7);if(days!=1&&days!=7&&days!=30)days=7;
 }
 private JSONObject selected(){
  JSONArray addresses=a.calculatorAddresses();for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&Alerts.key(p).equals(key))return p;}return null;
 }
 private static String date(LocalDate d){return d.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));}
 private static String duration(int slots){return ScheduleStatistics145.duration(slots);}
 private static final class Data {
  final Map<LocalDate,int[]> plans=new HashMap<>();
  boolean todayCurrent,todaySuspended,todaySaved;
 }
 private Data load(JSONObject p,LocalDate today){
  Data out=new Data();String region=p.optString("region"),group=p.optString("group");
  try{
   JSONObject history=new JSONObject(prefs.getString("history_"+region,"{}"));
   for(int i=0;i<30;i++){
    LocalDate day=today.minusDays(i);JSONObject row=history.optJSONObject(day.toString()),hours=row==null?null:row.optJSONObject(group);
    if(hours==null)continue;
    int[] cells=new int[48];for(int h=0;h<48;h++)cells[h]=Schedule.half(hours.optString(String.valueOf(h/2+1)),h%2);
    out.plans.put(day,cells);
   }
  }catch(JSONException ignored){}
  AddressSchedules.Snapshot snapshot=AddressSchedules.read(a,region);
  String fresh=Reliability.freshness(snapshot.data,region,snapshot.checked,System.currentTimeMillis());
  out.todaySuspended=Reliability.suspended(snapshot.data);
  if(out.todaySuspended)out.plans.remove(today);
  int[] cells=ScheduleData.slots(snapshot.data,group,today);
  if("current".equals(fresh)&&!out.todaySuspended&&ScheduleWindow.hasData(cells)){
   out.plans.put(today,cells);out.todayCurrent=Reliability.validatedInternet127(a);
  }else if(!out.plans.containsKey(today)&&!out.todaySuspended&&Reliability.showSaved131(snapshot.data,region,cells)){
   out.plans.put(today,cells);
  }
  int[] saved=out.plans.get(today);out.todaySaved=!out.todayCurrent&&saved!=null&&ScheduleWindow.hasData(saved);
  return out;
 }
 void show(LinearLayout root){
  a.add(root,a.text("Статистика",25,TEXT,true),18);
  if(a.calculatorAddresses().length()==0){a.add(root,a.text("Спочатку додай адресу.",15,DIM,false),12);return;}
  TextView[] selector=new TextView[1];TextView[] filters=new TextView[3];int[] periods={1,7,30};
  LinearLayout controls=a.row(),result=a.column();Runnable[] draw=new Runnable[1];
  draw[0]=()->{
   result.removeAllViews();JSONObject p=selected();
   for(int i=0;i<periods.length;i++){filters[i].setAlpha(days==periods[i]?1f:0.65f);filters[i].setSelected(days==periods[i]);}
   if(p==null){selector[0].setText("Обрати адресу");a.add(result,a.text("Обери збережену адресу.",14,DIM,false),8);return;}
   selector[0].setText(a.placeName(p)+" · "+p.optString("group").replace("GPV","")+"  ▾");
   LocalDate today=LocalDate.now(Schedule.ZONE);Data data=load(p,today);
   List<ScheduleStatistics145.Day> rows=ScheduleStatistics145.period(data.plans,today,days);
   ScheduleStatistics145.Total total=new ScheduleStatistics145.Total(rows);
   LinearLayout summary=a.panel();a.add(summary,a.text(days==1?"План на сьогодні":"Останні "+days+" днів",20,TEXT,true),0);
   a.add(summary,a.text(date(today.minusDays(days-1))+" – "+date(today),12,DIM,false),4);
   metric(summary,"Зі світлом за графіком",total.observedDays==0?"—":duration(total.on),GREEN);
   metric(summary,"Без світла за графіком",total.observedDays==0?"—":duration(total.off),RED);
   if(total.maybe>0)metric(summary,"Можливі відключення",duration(total.maybe),AMBER);
   if(total.unknown>0)metric(summary,"Немає даних",duration(total.unknown),DIM);
   metric(summary,"Відомі інтервали без світла",total.observedDays==0?"—":String.valueOf(total.intervals),TEXT);
   metric(summary,"Найдовший у межах доби",total.observedDays==0?"—":duration(total.longestOff),RED);
   a.add(summary,a.text("Дані за "+total.observedDays+" із "+total.days+" днів · відомо "+total.coverage()+"% інтервалів",13,TEXT,true),10);
   a.add(summary,a.text("Однозначний план: "+total.definiteCoverage()+"% · повні дні: "+total.completeDays+" із "+total.days,12,DIM,false),4);
   if(!total.complete())a.add(summary,a.text("Підсумок лише за відомими інтервалами. Невідомий час не вважається світлом або відключенням.",12,AMBER,false),7);
   if(data.todaySuspended)a.add(summary,a.text("Сьогодні: оператор призупинив планові графіки. День виключено з відомих інтервалів.",12,AMBER,false),7);
   else if(data.todaySaved)a.add(summary,a.text("Сьогодні: збережений графік, актуальність не підтверджено.",12,AMBER,false),7);
   a.add(result,summary,10);
   if(days>1){
    LinearLayout comparison=a.panel();a.add(comparison,a.text("Порівняння тижнів",18,TEXT,true),0);
    LocalDate end=today.minusDays(1);
    ScheduleStatistics145.Total recent=new ScheduleStatistics145.Total(ScheduleStatistics145.period(data.plans,end,7)),older=new ScheduleStatistics145.Total(ScheduleStatistics145.period(data.plans,end.minusDays(7),7));
    a.add(comparison,a.text("Без сьогоднішнього дня · 7 + 7 завершених календарних днів",12,DIM,false),5);
    a.add(comparison,a.text(date(end.minusDays(6))+" – "+date(end)+" · "+recent.definiteCoverage()+"% визначено",12,DIM,false),7);
    metric(comparison,"Відомий час без світла",recent.observedDays==0?"—":duration(recent.off),RED);
    a.add(comparison,a.text(date(end.minusDays(13))+" – "+date(end.minusDays(7))+" · "+older.definiteCoverage()+"% визначено",12,DIM,false),8);
    metric(comparison,"Відомий час без світла",older.observedDays==0?"—":duration(older.off),RED);
    Integer delta=ScheduleStatistics145.compareOff(recent,older);
    if(delta==null)a.add(comparison,a.text("Недостатньо однозначних даних для точного порівняння.",13,AMBER,false),8);
    else a.add(comparison,a.text(delta==0?"Плановий час без світла не змінився":"За останній тиждень "+(delta>0?"більше":"менше")+" часу без світла на "+ScheduleChanges150.duration(Math.abs(delta)),14,delta>0?RED:delta<0?GREEN:DIM,true),8);
    a.add(result,comparison,10);
   }
   a.add(result,a.text("За днями",19,TEXT,true),15);
   for(int i=0;i<Math.min(limit,rows.size());i++){
    ScheduleStatistics145.Day day=rows.get(i);LinearLayout card=a.panel();
    a.add(card,a.text(day.date.equals(today)?"Сьогодні · "+date(day.date):day.date.format(DateTimeFormatter.ofPattern("EEEE, dd.MM",uk)),16,TEXT,true),0);
    if(!day.present())a.add(card,a.text("Немає збереженого графіка",13,DIM,false),6);
    else{
     metric(card,"Зі світлом",duration(day.on),GREEN);metric(card,"Без світла",duration(day.off),RED);
     if(day.maybe>0)metric(card,"Можливо без світла",duration(day.maybe),AMBER);
     if(day.unknown>0)metric(card,"Невідомо",duration(day.unknown),DIM);
     a.add(card,a.text("Відомі окремі інтервали без світла: "+day.intervals,12,DIM,false),7);
     metric(card,"Найдовший інтервал",duration(day.longestOff),RED);
     if(day.date.equals(today)&&!data.todayCurrent)a.add(card,a.text("Збережений план · не підтверджено",12,AMBER,false),4);
    }
    a.add(result,card,8);
   }
   if(rows.size()>limit)a.add(result,a.action("Показати ще дні",()->{limit+=7;draw[0].run();}),8);
   a.add(result,a.action("Історія змін цієї адреси",()->new RevisionSheet(a,key).show()),10);
   a.add(result,a.text("Це статистика опублікованих планів, а не вимірювання фактичної наявності світла. Кожен день має 48 планових півгодинних інтервалів; під час переходу часу фактична тривалість доби може відрізнятися. Сьогодні включає весь опублікований план.",12,DIM,false),12);
  };
  selector[0]=a.sheetButton("Обрати адресу",false,()->{
   List<String> labels=new ArrayList<>(),keys=new ArrayList<>();JSONArray addresses=a.calculatorAddresses();
   for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null){labels.add((i+1)+". "+a.placeName(p)+" · "+p.optString("group").replace("GPV",""));keys.add(Alerts.key(p));}}
   if(!labels.isEmpty())a.pick("Статистика","Обери адресу",labels,true,v->{int i=labels.indexOf(v);if(i>=0){key=keys.get(i);prefs.edit().putString("statisticsAddress145",key).apply();limit=7;draw[0].run();}});
  });a.add(root,selector[0],8);
  for(int i=0;i<periods.length;i++){final int value=periods[i];filters[i]=a.sheetButton(value==1?"День":value+" днів",false,()->{days=value;limit=7;prefs.edit().putInt("statisticsDays145",days).apply();draw[0].run();});a.weighted(controls,filters[i],i==0?0:5);}
  a.add(root,controls,6);a.add(root,a.action("Перечитати збережені дані",draw[0]),5);a.add(root,result,4);draw[0].run();
 }
 private void metric(LinearLayout card,String label,String value,int color){
  LinearLayout line=a.row();a.weighted(line,a.text(label,14,DIM,false),0);
  TextView number=a.text(value,16,color,true);number.setGravity(android.view.Gravity.END);line.addView(number,new LinearLayout.LayoutParams(-2,-2));a.add(card,line,7);
 }
}
