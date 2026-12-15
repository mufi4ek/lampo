package ua.svitlo.app;
import static ua.svitlo.app.LampoTheme.*;
import static ua.svitlo.app.LampoViews.*;
import android.content.*;
import android.widget.*;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Lifecycle and presentation for the multi-address power planner. */
final class PlanningSheet {
 private final MainActivity activity;
 private final SharedPreferences prefs;
 PlanningSheet(MainActivity a){activity=a;prefs=Alerts.settings(a);}
 private JSONObject findAddress(String key){
  JSONArray entries=activity.calculatorAddresses();
  for(int i=0;i<entries.length();i++){JSONObject p=entries.optJSONObject(i);if(p!=null&&key.equals(Alerts.key(p)))return p;}
  return null;
 }
 private void calendarExport150(ZonedDateTime start,ZonedDateTime end){
  if(!end.isAfter(start)||!end.isAfter(ZonedDateTime.now(Schedule.ZONE)))return;
  Intent intent=new Intent(Intent.ACTION_INSERT,android.provider.CalendarContract.Events.CONTENT_URI);
  intent.putExtra(android.provider.CalendarContract.Events.TITLE,"Планове вікно зі світлом · ЛампоСвіт");
  intent.putExtra(android.provider.CalendarContract.Events.DESCRIPTION,"За опублікованим графіком. Час може змінитися; перевір актуальні дані у застосунку.");
  intent.putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME,start.toInstant().toEpochMilli());
  intent.putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME,end.toInstant().toEpochMilli());
  try{activity.startActivity(intent);}catch(ActivityNotFoundException ex){Toast.makeText(activity,"Немає застосунку календаря",Toast.LENGTH_LONG).show();}
 }
 void show(){
  if(activity.calculatorAddresses().length()==0){Toast.makeText(activity,"Спочатку додай адресу",Toast.LENGTH_SHORT).show();return;}
  final Runnable[] owned=new Runnable[1];activity.sheet("Планування зі світлом","Знайди спільний безперервний плановий проміжок сьогодні або завтра.",l->{
   ArrayList<String> keys=new ArrayList<>(),labels=new ArrayList<>();ArrayList<Toggle> checks=new ArrayList<>();for(int i:activity.placeOrder()){JSONObject p=activity.calculatorAddresses().optJSONObject(i);if(p==null)continue;Toggle t=activity.alertSwitch(activity.placeName(p)+" · "+p.optString("group").replace("GPV",""),i==activity.calculatorSelected());activity.add(l,t,6);keys.add(Alerts.key(p));labels.add(activity.placeName(p));checks.add(t);}
   activity.add(l,activity.text("Мінімальна тривалість (хв)",14,TEXT,true),12);EditText minutes=activity.numberField("15–1440",60);minutes.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});minutes.setText(String.valueOf(prefs.getInt("planMinimum125",60)));activity.add(l,minutes,6);
   LinearLayout presets=activity.column();for(int[] options:new int[][]{{15,30,60},{90,120,180}}){LinearLayout line=activity.row();for(int n:options)activity.weighted(line,activity.action(n+" хв",()->minutes.setText(String.valueOf(n))),6);activity.add(presets,line,4);}activity.add(l,presets,4);
   LinearLayout result=activity.column();Runnable search=()->{
    result.removeAllViews();int need;try{need=activity.number(minutes,15,1440);}catch(Exception e){minutes.setError("15–1440 хв");return;}minutes.setError(null);if(prefs.getInt("planMinimum125",60)!=need)prefs.edit().putInt("planMinimum125",need).apply();
    ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);ArrayList<int[]> schedules=new ArrayList<>();ArrayList<String> unavailable=new ArrayList<>();int count=0;for(int i=0;i<keys.size();i++)if(checks.get(i).isChecked()){count++;JSONObject p=findAddress(keys.get(i));if(p==null){unavailable.add(labels.get(i));continue;}String region=p.optString("region"),g=p.optString("group");AddressSchedules.Snapshot s=AddressSchedules.read(activity,region);if(!Reliability.validatedInternet127(activity)||!"current".equals(Reliability.freshness(s.data,region,s.checked,now.toInstant().toEpochMilli()))){unavailable.add(activity.placeName(p));continue;}int[] today=ScheduleData.slots(s.data,g,now.toLocalDate()),tomorrow=ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1));if(!ScheduleWindow.hasData(today)&&!ScheduleWindow.hasData(tomorrow)){unavailable.add(activity.placeName(p));continue;}int[] all=Arrays.copyOf(today,96);System.arraycopy(tomorrow,0,all,48,48);schedules.add(all);}
    if(count==0){activity.add(result,activity.text("Обери хоча б одну адресу.",14,AMBER,true),6);return;}
    if(!unavailable.isEmpty()){activity.add(result,activity.text("Немає підтверджених графіків: "+String.join(", ",unavailable)+". Спільний час не можна визначити.",14,AMBER,true),6);return;}
    List<PowerPlanner.Window> windows=PowerPlanner.find(schedules,now,need);if(windows.isEmpty())activity.add(result,activity.text("Немає підтвердженого спільного проміжку потрібної тривалості.",14,DIM,false),8);
    PowerPlanner.Window longest=PowerPlanner.longest(windows);if(longest!=null)activity.add(result,activity.text("Найдовший доступний проміжок: "+ScheduleWindow.duration(Duration.between(longest.start,longest.end).toMillis()),15,GREEN,true),8);
    for(PowerPlanner.Window window:windows){LinearLayout box=activity.panel();String start=window.start.format(DateTimeFormatter.ofPattern("dd.MM HH:mm")),end=window.end.format(DateTimeFormatter.ofPattern("dd.MM HH:mm"));activity.add(box,activity.text(start+" – "+end,15,GREEN,true),0);activity.add(box,activity.text(ScheduleWindow.duration(Duration.between(window.start,window.end).toMillis()),13,DIM,false),4);activity.add(box,activity.action("Додати до календаря",()->calendarExport150(window.start,window.end)),6);activity.add(result,box,7);}
    activity.add(result,activity.text("Лише опубліковані планові ON-інтервали. Можливі й невідомі години не враховано. Це не гарантія фактичного світла.",12,DIM,false),8);Motion.wire(result);Motion.enter(result,activity.dp(5));
   };owned[0]=search;activity.setPlannerRefresh(search);activity.add(l,activity.sheetButton("Знайти проміжки",true,search),10);activity.add(l,result,8);search.run();for(Toggle check:checks)check.setOnCheckedChangeListener((v,on)->search.run());minutes.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence q,int a,int c,int f){}public void onTextChanged(CharSequence q,int a,int b,int c){}public void afterTextChanged(android.text.Editable e){search.run();}});
  }).setOnDismissListener(d->activity.clearPlannerRefresh(owned[0]));
 }


}
