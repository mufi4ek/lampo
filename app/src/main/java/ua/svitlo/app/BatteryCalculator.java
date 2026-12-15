package ua.svitlo.app;
import static ua.svitlo.app.LampoTheme.*;
import static ua.svitlo.app.LampoViews.*;
import android.app.*;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Owns calculator screens and their short-lived address selection; no global UI state. */
final class BatteryCalculator {
 private final MainActivity activity;
 private final SharedPreferences prefs;
 private String addressKey;
 BatteryCalculator(MainActivity activity){
  this.activity=activity;this.prefs=Alerts.settings(activity);
  JSONObject p=activity.calculatorAddresses().optJSONObject(activity.calculatorSelected());
  addressKey=p==null?null:Alerts.key(p);
 }
 private JSONObject chosenAddress(){
  JSONArray a=activity.calculatorAddresses();
  if(addressKey!=null)for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p!=null&&addressKey.equals(Alerts.key(p)))return p;}
  return null;
 }
 private static final String[] BATTERY_KEYS150={"capacity","voltage","load","charge","efficiency"};
 private JSONArray batteryProfiles150(){JSONArray valid=new JSONArray();try{JSONArray raw=new JSONArray(prefs.getString("batteryProfiles150","[]"));for(int i=0;i<raw.length()&&valid.length()<20;i++){JSONObject p=raw.optJSONObject(i);if(p!=null)valid.put(p);}}catch(JSONException ignored){}return valid;}
 void show(){batterySimple124();}
 private String runtime124(double hours){
  return EnergyEstimate150.runtimeLabel(hours);
 }
 private void batteryMode124(LinearLayout l,boolean advanced,Dialog[] dialog){
  LinearLayout modes=activity.row();
  activity.weighted(modes,activity.sheetButton("Звичайний",!advanced,()->{if(advanced){dialog[0].dismiss();batterySimple124();}}),0);
  activity.weighted(modes,activity.sheetButton("Розширений",advanced,()->{if(!advanced){dialog[0].dismiss();batteryAdvanced124();}}),8);activity.add(l,modes,4);
 }
 private final class BatteryComparison133 {
  final TextView summary; final TextView address;
  double hours=Double.NaN;
  final Runnable tick=new Runnable(){public void run(){if(!summary.isAttachedToWindow())return;if(activity.calculatorForeground())render();summary.postDelayed(this,30000);}};
  BatteryComparison133(LinearLayout panel){
   activity.add(panel,activity.text("НАЙБЛИЖЧЕ ВІДКЛЮЧЕННЯ",11,DIM,true),12);
   address=activity.sheetButton("Обрати адресу",false,()->{
    List<String> choices=new ArrayList<>();List<Integer> indexes=new ArrayList<>();
    for(int i=0;i<activity.calculatorAddresses().length();i++){JSONObject p=activity.calculatorAddresses().optJSONObject(i);if(p!=null){indexes.add(i);choices.add((i+1)+". "+activity.placeName(p)+" · "+p.optString("group").replace("GPV",""));}}
    if(choices.isEmpty()){Toast.makeText(activity,"Спочатку додай адресу",Toast.LENGTH_SHORT).show();return;}
    activity.pick("Адреса для розрахунку","Графік цієї адреси буде використано для оцінки",choices,false,value->{int pos=choices.indexOf(value);if(pos>=0){JSONObject p=activity.calculatorAddresses().optJSONObject(indexes.get(pos));if(p!=null){addressKey=Alerts.key(p);render();}}});
   });
   activity.add(panel,address,5);summary=activity.text("",14,TEXT,false);activity.add(panel,summary,6);
   summary.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
    public void onViewAttachedToWindow(View v){summary.removeCallbacks(tick);tick.run();}
    public void onViewDetachedFromWindow(View v){summary.removeCallbacks(tick);}
   });
  }
  void update(double value){hours=value;render();}
  void render(){
   JSONObject p=chosenAddress();
   if(p==null){activity.setTextIfDifferent(address,"Обрати адресу");show("Додай адресу, щоб порівняти автономність із графіком.",DIM);return;}
   String r=p.optString("region"),g=p.optString("group");
   activity.setTextIfDifferent(address,activity.placeName(p)+" · "+g.replace("GPV","")+"  ▾");
   ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);AddressSchedules.Snapshot s=AddressSchedules.read(activity,r);
   if(!Reliability.validatedInternet127(activity)||!"current".equals(Reliability.freshness(s.data,r,s.checked,now.toInstant().toEpochMilli()))||Reliability.suspended(s.data)){
    show("Немає підтвердженого актуального графіка. Автономність розрахована окремо.",AMBER);return;
   }
   Autonomy133.Window w=Autonomy133.next(ScheduleData.slots(s.data,g,now.toLocalDate()),ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1)),now);
   if(w.state==Autonomy133.State.UNKNOWN){show("Найближче відключення або його початок невідомі. Недостатньо підтверджених даних.",DIM);return;}
   if(w.state==Autonomy133.State.NO_OUTAGE){show("У підтвердженому графіку до кінця завтра відключень немає.",DIM);return;}
   DateTimeFormatter fmt=DateTimeFormatter.ofPattern("dd.MM HH:mm");
   String span=(w.ongoing?"Залишок поточного відключення":"Наступне відключення")+" · "+w.start.atZone(Schedule.ZONE).format(fmt)+" – "+w.end.atZone(Schedule.ZONE).format(fmt);
   String period=span+"\n"+(w.state==Autonomy133.State.PARTIAL?"Відомо щонайменше: ":"Тривалість: ")+runtime124(w.hours());
   if(w.state==Autonomy133.State.PARTIAL){show(period+"\nЧас відновлення невідомий; повну достатність заряду визначити неможливо.",AMBER);return;}
   if(!Double.isFinite(hours)){show(period+"\nВкажи заряд, ємність та споживання.",DIM);return;}
   double margin=Autonomy133.margin(hours,w);
   String assumption=w.ongoing?"":"\nЗа умови, що заряд на початок відключення не зміниться.";
   if(margin>=0)show(period+"\nРозрахунково вистачить · запас "+runtime124(margin)+assumption,GREEN);
   else show(period+"\nРозрахунково не вистачить · бракує "+runtime124(-margin)+assumption,AMBER);
  }
  void show(String value,int color){activity.setTextIfDifferent(summary,value);summary.setTextColor(activity.fg(color));}
 }
 private void batterySimple124(){
  final Dialog[] dialog=new Dialog[1];dialog[0]=activity.sheet("Калькулятор автономності","Дізнайся, на скільки приблизно вистачить зарядної станції або батареї.",l->{
   batteryMode124(l,false,dialog);
   LinearLayout result=activity.panel();result.setBackground(activity.shape(0xff303137,20));activity.add(result,activity.text("ПРИБЛИЗНИЙ ЧАС РОБОТИ",11,DIM,true),0);TextView runtime=activity.text("—",31,GREEN,true),details=activity.text("Вкажи ємність і обери пристрої",13,DIM,false);activity.add(result,runtime,5);activity.add(result,details,4);BatteryComparison133 comparison=new BatteryComparison133(result);
   activity.add(l,activity.text("1. Яка ємність твоєї станції?",16,TEXT,true),15);activity.add(l,activity.text("Шукай число у Вт·год (Wh) на корпусі або в характеристиках. Це не потужність у ватах (W).",12,DIM,false),5);
   EditText capacity=activity.decimal150("Ємність, Вт·год (Wh)",prefs.getString("batterySimpleCapacity124",""));activity.add(l,capacity,6);
   for(int[] options:new int[][]{{256,512,1000},{1500,2000,3000}}){LinearLayout line=activity.row();for(int wh:options)activity.weighted(line,activity.action(wh+" Wh",()->capacity.setText(String.valueOf(wh))),4);activity.add(l,line,4);}
   activity.add(l,activity.text("2. Скільки заряду залишилось?",16,TEXT,true),15);EditText charge=activity.decimal150("Заряд, %",prefs.getString("batterySimpleCharge124","100"));activity.add(l,charge,5);
   LinearLayout charges=activity.row();for(int percent:new int[]{25,50,75,100})activity.weighted(charges,activity.action(percent+"%",()->charge.setText(String.valueOf(percent))),4);activity.add(l,charges,4);
   activity.add(l,activity.text("3. Що буде працювати від батареї?",16,TEXT,true),15);activity.add(l,activity.text("Потужності нижче — приблизні приклади. Заміни їх фактичними значеннями в розширеному режимі, якщо вони відомі.",12,DIM,false),5);
   String[] names={"Wi-Fi роутер","LED-лампа","Зарядка телефона","Ноутбук","Телевізор","Холодильник (середнє)"};int[] watts={10,10,15,60,80,60};
   Toggle[] devices=new Toggle[names.length];int mask=prefs.getInt("batterySimpleDevices124",0);
   int[] quantities=new int[names.length];Runnable[] recalc=new Runnable[1];
   for(int i=0;i<names.length;i++){final int index=i;quantities[i]=Math.max(1,Math.min(20,prefs.getInt("batteryQuantity126_"+i,1)));LinearLayout line=activity.row();devices[i]=activity.alertSwitch(names[i]+" · ~"+watts[i]+" Вт",(mask&(1<<i))!=0);activity.weighted(line,devices[i],0);TextView qty=activity.text(String.valueOf(quantities[i]),14,TEXT,true);qty.setGravity(Gravity.CENTER);
    activity.fixed(line,activity.action("−",()->{quantities[index]=Math.max(1,quantities[index]-1);qty.setText(String.valueOf(quantities[index]));if(recalc[0]!=null)recalc[0].run();}),40,48,2);activity.fixed(line,qty,24,48,1);activity.fixed(line,activity.action("+",()->{quantities[index]=Math.min(20,quantities[index]+1);qty.setText(String.valueOf(quantities[index]));devices[index].setChecked(true);if(recalc[0]!=null)recalc[0].run();}),40,48,1);activity.add(l,line,4);}
   activity.add(l,activity.text("Інші пристрої разом, Вт (необов’язково)",13,TEXT,true),10);EditText other=activity.decimal150("0",prefs.getString("batterySimpleOther124",""));activity.add(l,other,4);
   Runnable calc=()->{
    int bits=0;double load=0;for(int i=0;i<devices.length;i++)if(devices[i].isChecked()){bits|=1<<i;load+=watts[i]*quantities[i];}
    double extra=other.getText().toString().trim().isEmpty()?0:activity.decimalValue150(other);
    if(!Double.isFinite(extra)||extra<0)load=Double.NaN;else load+=extra;
    double wh=activity.decimalValue150(capacity),percent=activity.decimalValue150(charge),hours=EnergyEstimate150.hours(wh,load,percent,85);
    runtime.setText(runtime124(hours));comparison.update(hours);details.setText(Double.isFinite(hours)?String.format(Locale.ROOT,"Споживання ≈ %.0f Вт · ККД 85%%",load):load==0?"Обери хоча б один пристрій":"Перевір ємність, заряд та потужність");
    prefs.edit().putString("batterySimpleCapacity124",capacity.getText().toString()).putString("batterySimpleCharge124",charge.getText().toString()).putString("batterySimpleOther124",other.getText().toString()).putInt("batterySimpleDevices124",bits).apply();SharedPreferences.Editor quantityPrefs=prefs.edit();for(int i=0;i<quantities.length;i++)quantityPrefs.putInt("batteryQuantity126_"+i,quantities[i]);quantityPrefs.apply();
   };
   recalc[0]=calc;for(EditText field:new EditText[]{capacity,charge,other})activity.watchText(field,calc);for(Toggle device:devices)device.setOnCheckedChangeListener((view,on)->calc.run());calc.run();
   activity.add(l,activity.text("Розрахунок орієнтовний: фактичне споживання, стан батареї та власне споживання станції можуть змінити результат. Потужність запуску приладів не враховано.",12,DIM,false),12);activity.add(l,result,12);
  });
 }
 private void batteryAdvanced124(){
  final Dialog[] dialog=new Dialog[1];dialog[0]=activity.sheet("Калькулятор автономності","Точніші параметри та збережені профілі.",l->{
   batteryMode124(l,true,dialog);
   JSONArray profiles=batteryProfiles150();LinearLayout form=activity.column();activity.add(l,form,6);
   final int[] active={Math.max(0,Math.min(profiles.length(),prefs.getInt("batteryActive150",0)))};
   Runnable[] draw=new Runnable[1];draw[0]=()->{
    form.removeAllViews();JSONObject profile=active[0]==0?null:profiles.optJSONObject(active[0]-1);
    String name=profile==null?"Без профілю":profile.optString("name","Профіль");
    activity.add(form,activity.sheetButton(name+"  ▾",false,()->{List<String> names=new ArrayList<>();names.add("0. Без профілю");for(int i=0;i<profiles.length();i++)names.add((i+1)+". "+(profiles.optJSONObject(i)==null?"Профіль":profiles.optJSONObject(i).optString("name")));activity.pick("Профілі батарей","Обери збережені параметри",names,false,value->{active[0]=names.indexOf(value);prefs.edit().putInt("batteryActive150",active[0]).apply();draw[0].run();});}),4);
    Toggle ah=activity.alertSwitch("Ємність в А·год та напруга",profile==null?prefs.getBoolean("battery150_ah",false):profile.optBoolean("ah",false));activity.add(form,ah,8);
    String[] labels={"Ємність","Номінальна напруга батареї, В","Загальне середнє споживання, Вт","Поточний заряд, %","ККД перетворення, %"};String[] defaults={"1000","12","150","100","90"};EditText[] f=new EditText[5];TextView[] headings=new TextView[5];
    for(int i=0;i<5;i++){headings[i]=activity.text(labels[i],14,TEXT,true);activity.add(form,headings[i],8);f[i]=activity.decimal150(labels[i],profile==null?prefs.getString("battery150_"+BATTERY_KEYS150[i],defaults[i]):profile.optString(BATTERY_KEYS150[i],defaults[i]));activity.add(form,f[i],3);}
    LinearLayout estimate=activity.panel();estimate.setBackground(activity.shape(0xff303137,18));activity.add(estimate,activity.text("РОЗРАХУНКОВИЙ ЧАС РОБОТИ",11,DIM,true),0);TextView result=activity.text("",30,GREEN,true),energy=activity.text("",13,DIM,false);activity.add(estimate,result,5);activity.add(estimate,energy,4);BatteryComparison133 comparison=new BatteryComparison133(estimate);
    Runnable calc=()->{
     boolean useAh=ah.isChecked();headings[0].setText(useAh?"Ємність, А·год":"Ємність, Вт·год");headings[1].setVisibility(useAh?View.VISIBLE:View.GONE);f[1].setVisibility(useAh?View.VISIBLE:View.GONE);
     double capacity=activity.decimalValue150(f[0]);if(useAh)capacity=EnergyEstimate150.wattHours(capacity,activity.decimalValue150(f[1]));
     double hours=EnergyEstimate150.hours(capacity,activity.decimalValue150(f[2]),activity.decimalValue150(f[3]),activity.decimalValue150(f[4]));comparison.update(hours);
     if(Double.isFinite(hours)){result.setText(runtime124(hours));energy.setText(String.format(Locale.ROOT,"Доступна енергія ≈ %.0f Вт·год · Навантаження %.1f Вт",EnergyEstimate150.usable(capacity,activity.decimalValue150(f[3]),activity.decimalValue150(f[4])),activity.decimalValue150(f[2])));}else{result.setText("Перевір значення");energy.setText("Ємність і потужність > 0 · заряд 0–100% · ККД > 0–100%");}
     if(profile==null){SharedPreferences.Editor edit=prefs.edit().putBoolean("battery150_ah",useAh);for(int i=0;i<5;i++)edit.putString("battery150_"+BATTERY_KEYS150[i],f[i].getText().toString());edit.apply();}
     else try{profile.put("ah",useAh);for(int i=0;i<5;i++)profile.put(BATTERY_KEYS150[i],f[i].getText().toString());prefs.edit().putString("batteryProfiles150",profiles.toString()).apply();}catch(JSONException ignored){}
    };
    for(EditText field:f)activity.watchText(field,calc);ah.setOnCheckedChangeListener((v,on)->calc.run());calc.run();
    activity.add(form,activity.sheetButton("+ Новий профіль",false,()->{
     if(profiles.length()>=20){Toast.makeText(activity,"Максимум 20 профілів",Toast.LENGTH_SHORT).show();return;}
     final EditText label=new EditText(activity);label.setSingleLine(true);label.setHint("Назва профілю");label.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
     new AlertDialog.Builder(activity).setTitle("Новий профіль батареї").setView(label).setNegativeButton("Скасувати",null).setPositiveButton("Створити",(d,w)->{String title=label.getText().toString().trim();if(title.isEmpty())return;try{JSONObject item=new JSONObject().put("name",title).put("ah",ah.isChecked());for(int i=0;i<5;i++)item.put(BATTERY_KEYS150[i],f[i].getText().toString());profiles.put(item);active[0]=profiles.length();prefs.edit().putString("batteryProfiles150",profiles.toString()).putInt("batteryActive150",active[0]).apply();draw[0].run();}catch(JSONException ignored){}}).show();
    }),8);
    if(profile!=null)activity.add(form,activity.sheetButton("Видалити профіль",false,()->new AlertDialog.Builder(activity).setTitle("Видалити профіль?").setMessage(name).setNegativeButton("Скасувати",null).setPositiveButton("Видалити",(d,w)->{profiles.remove(active[0]-1);active[0]=0;prefs.edit().putString("batteryProfiles150",profiles.toString()).putInt("batteryActive150",0).apply();draw[0].run();}).show()),4);
    activity.add(form,activity.text("Вт·год = А·год × номінальна напруга. Доступна енергія = ємність × частка заряду × ККД. Час = доступна енергія ÷ середнє навантаження. Це оцінка, а не вимірювання; пускові навантаження не враховано.",12,DIM,false),8);activity.add(form,estimate,12);
   };draw[0].run();
  });
 }


}
