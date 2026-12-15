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

public class MainActivity extends Activity {
 private static final String LAMPO_API="https://api.lampo.pp.ua";
 private static final String SITE="https://www.dtek-krem.com.ua/ua/shutdowns";
 private String region="kyiv-region",lookupRegion="kyiv-region",streetRegion="";
 private void regionPicker(java.util.function.Consumer<String> done){List<String> names=RegionCatalog.pickerNames();pick("Область","Обери область та оператора",names,true,name->done.accept(REGION_IDS[Arrays.asList(REGION_NAMES).indexOf(name)]));}
 private void loadCache(String id){AddressSchedules.Snapshot s=AddressSchedules.read(this,id);data=s.data;fetched=s.checked;source=data==null?"":data.optString("source",prefs.getString("source_"+id,""));}
 private void storeCache(String id,JSONObject j,String origin,long at){AddressSchedules.Snapshot best=AddressSchedules.read(this,id);if(!RefreshPolicy132.prefer(Alerts.publication(j),at,Alerts.publication(best.data),best.checked)){if(region.equals(id))loadCache(id);return;}prefs.edit().putString("data_"+id,j.toString()).putString("source_"+id,origin).putLong("fetched_"+id,at).apply();if(region.equals(id)){data=j;source=origin;fetched=at;}}
 private boolean snowEnabled(){return prefs.getBoolean("snow",true)&&LocalDate.now(Schedule.ZONE).getMonthValue()==12;}
 private final long snowEpoch=SystemClock.uptimeMillis();
 private boolean foreground=false;private long lastLocalStatus=0;
 private void decorateHero(LinearLayout hero){add(root,hero,14);}
 private LampoTheme theme;
 private final ExecutorService executor=Executors.newSingleThreadExecutor();
 private final ExecutorService scheduleExecutor=Executors.newSingleThreadExecutor();
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable ticker=new Runnable(){public void run(){if(!isFinishing()&&foreground){applyAddressRules150();if(RefreshPolicy132.due(lastAttempt,System.currentTimeMillis(),Reliability.poll(MainActivity.this)))refresh(false,false);if(tab==0){refreshOverview(false);updateLive();}if(plannerRefresh150!=null)plannerRefresh150.run();refreshCommunityCounts();if(SystemClock.elapsedRealtime()-lastLocalStatus>=60000){lastLocalStatus=SystemClock.elapsedRealtime();ScheduleWidget.refresh(MainActivity.this);Alerts.status(MainActivity.this);}if(SystemClock.elapsedRealtime()-lastUsage>=240000){lastUsage=SystemClock.elapsedRealtime();sendUsage();}handler.postDelayed(this,30000);}}};
 private SharedPreferences prefs; private JSONArray addresses=new JSONArray(); private int selected=-1,offset=0; private JSONObject data;
 private String group="",message="",source=""; private boolean busy=false;private boolean showRefreshProgress=false;private long refreshStarted=0;
 private final Runnable progressTimeout=()->{showRefreshProgress=false;updateMetadata();};
 private long lastAttempt=0,fetched=0; private ScrollView scroll; private LinearLayout root; private HorizontalScrollView placesScroll; private int placesOffset=0; private boolean revealPlace=false; private Snow snowOverlay;
 @Override public void onCreate(Bundle state){prefs=getSharedPreferences("lampa",MODE_PRIVATE);theme=new LampoTheme(this,prefs);if(light())setTheme(android.R.style.Theme_Material_Light_NoActionBar);super.onCreate(state);if(getResources().getConfiguration().smallestScreenWidthDp<600)setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);if(state!=null){tab=state.getInt("tab",0);addressDetail=state.getBoolean("addressDetail",false);}group=prefs.getString("group","");source=prefs.getString("source","");try{addresses=new JSONArray(prefs.getString("addresses","[]"));}catch(Exception ignored){} selected=prefs.getInt("selectedAddress",-1);for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&p.optBoolean("pinned",false)){selected=i;break;}}JSONObject initial=addresses.optJSONObject(selected);if(initial!=null)group=initial.optString("group","");else if(addresses.length()>0){selected=0;initial=addresses.optJSONObject(0);if(initial!=null)group=initial.optString("group","");}fetched=prefs.getLong("fetched",0);try{data=new JSONObject(prefs.getString("data","{}"));}catch(Exception ignored){}JSONObject e=addresses.optJSONObject(selected);region=e==null?"kyiv-region":e.optString("region","kyiv-region");if(!prefs.contains("data_kyiv-region")&&data!=null&&"kyiv-region".equals(data.optString("regionId"))){storeCache("kyiv-region",data,source,fetched);}loadCache(region);render();if(state==null)launchBulb();handler.post(()->{if(!isDestroyed()){Alerts.configure(this,true);refresh(false,false);refreshOverview(false);if(!handleWidget(getIntent()))handleShared(getIntent());}});}
 @Override public void onResume(){super.onResume();foreground=true;startLocation150();applyAddressRules150();updateMetadata();if(snowOverlay!=null)snowOverlay.invalidate();watchNetwork();handler.removeCallbacks(ticker);handler.postDelayed(ticker,30000);if(prefs!=null){loadCache(region);refreshHome();Alerts.configure(this,false);ScheduleWidget.refresh(this);Alerts.status(this);Alerts.scan(this);explainUsage();sendUsage();long now=System.currentTimeMillis();if(!Updates.resume(this,executor)&&Reliability.validatedInternet127(this)&&prefs.getBoolean("autoUpdates",true)&&now-prefs.getLong("lastUpdateCheck",0)>21600000){Updates.check(this,executor,false);}}if(prefs!=null&&RefreshPolicy132.due(lastAttempt,System.currentTimeMillis(),Reliability.poll(this)))refresh(false,false);}
 @Override public void onPause(){clearSlide111();flushAddressPreferences();foreground=false;stopLocation150();showRefreshProgress=false;handler.removeCallbacks(progressTimeout);updateMetadata();handler.removeCallbacks(ticker);stopNetwork();super.onPause();}
 @Override public void onDestroy(){clearSlide111();handler.removeCallbacks(applyAddressPreferences);handler.removeCallbacks(apiPreferenceRefresh);handler.removeCallbacks(ticker);stopNetwork();if(locationDialog!=null)locationDialog.dismiss();geocodeExecutor.shutdownNow();executor.shutdownNow();scheduleExecutor.shutdownNow();handler.removeCallbacks(progressTimeout);addressExecutor.shutdownNow();weatherWorker150.shutdownNow();reportsWorker.shutdownNow();addressSchedules.close();super.onDestroy();}
 private boolean light(){return theme.light();}
 private int accent(){return theme.accent();}
 private int fg(int c){return theme.fg(c);}
 private int surface(int c){return theme.surface(c);}
 @Override protected void onSaveInstanceState(Bundle out){out.putInt("tab",tab);out.putBoolean("addressDetail",addressDetail);super.onSaveInstanceState(out);}
 private int dp(float v){return theme.dp(v);}
 private GradientDrawable shape(int c,int r){return theme.shape(c,r);}
 private TextView text(String s,int z,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(z+(simpleHome()?2:0));t.setTextColor(fg(c));if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
 private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private void add(LinearLayout l,View v,int m){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(m);l.addView(v,p);}
 private LinearLayout panel(){LinearLayout l=column();l.setPadding(dp(16),dp(15),dp(16),dp(15));l.setBackground(shape(PANEL,20));return l;}
 private TextView action(String s,Runnable click){TextView b=text(s,14,AMBER,true);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(simpleHome()?56:48));b.setPadding(dp(8),dp(14),dp(8),dp(14));b.setBackground(shape(PANEL,14));b.setOnClickListener(v->click.run());return b;}
 private void openOfficial(){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(site(region))));}catch(Exception e){message="Не вдалося відкрити браузер";render();}}
 private String[] groups(){String[] a=new String[12];for(int i=0;i<12;i++)a[i]=(i/2+1)+"."+(i%2+1);return a;}
 private final ExecutorService addressExecutor=Executors.newSingleThreadExecutor();
 private final java.net.CookieManager addressCookies=new java.net.CookieManager(null,java.net.CookiePolicy.ACCEPT_ORIGINAL_SERVER);
 private JSONObject streetIndex;
 private String csrf="";
 private static final String AJAX="https://www.dtek-krem.com.ua/ua/ajax";
 private void addSheetHandle113(LinearLayout body,Dialog dialog){
  FrameLayout target=new FrameLayout(this);View bar=new View(this);bar.setBackground(shape(0xff55565f,4));
  target.addView(bar,new FrameLayout.LayoutParams(dp(36),dp(4),Gravity.CENTER));body.addView(target,new LinearLayout.LayoutParams(-1,dp(24)));
  Motion.sheetDrag(target,dialog);
 }
 private Dialog sheet(String title,String subtitle,java.util.function.Consumer<LinearLayout> content){
  Dialog d=new Dialog(this);LinearLayout body=column();body.setPadding(dp(18),dp(10),dp(18),dp(20));body.setBackground(shape(0xff202126,26));
  addSheetHandle113(body,d);
  LinearLayout head=row();weighted(head,text(title,24,TEXT,true),0);TextView close=text("×",27,DIM,true);close.setGravity(Gravity.CENTER);close.setBackground(shape(0xff34353b,12));close.setContentDescription("Закрити");close.setOnClickListener(v->d.dismiss());fixed(head,close,48,48,6);add(body,head,2);
  if(!subtitle.isEmpty())add(body,text(subtitle,14,DIM,false),6);
  content.accept(body);ScrollView wrap=new ScrollView(this){@Override protected void onMeasure(int w,int h){int max=(int)(getResources().getDisplayMetrics().heightPixels*.87f);super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(Math.min(max,View.MeasureSpec.getSize(h)>0?View.MeasureSpec.getSize(h):max),View.MeasureSpec.AT_MOST));}};wrap.setFillViewport(false);wrap.addView(body,new FrameLayout.LayoutParams(-1,-2));d.setContentView(wrap);Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
  Motion.wire(body);if(w!=null){w.setWindowAnimations(Motion.enabled(this)?R.style.LampoSheetAnimation:0);}d.show();if(w!=null){w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels,dp(560)),-2);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams a=w.getAttributes();a.dimAmount=.62f;w.setAttributes(a);}return d;
 }
 private TextView sheetButton(String title,boolean primary,Runnable click){TextView t=action(title,click);t.setTextSize(16);t.setBackground(shape(primary?AMBER:0xff303137,15));t.setTextColor(fg(primary?BG:TEXT));t.setMinHeight(dp(48));return t;}
 private void pick(String title,String subtitle,List<String> items,boolean search,java.util.function.Consumer<String> chosen){
  final Dialog[] ref=new Dialog[1];ref[0]=sheet(title,subtitle,body->{
   EditText query=new EditText(this);query.setSingleLine(true);query.setTextColor(fg(TEXT));query.setHintTextColor(DIM);query.setTextSize(16);query.setHint("Пошук");query.setPadding(dp(14),dp(10),dp(14),dp(10));query.setBackground(shape(0xff303137,13));if(search)add(body,query,12);
   List<String> visible=new ArrayList<>(items);ListView list=new ListView(this);list.setDividerHeight(1);list.setDivider(new android.graphics.drawable.ColorDrawable(0xff303137));list.setCacheColorHint(0);
   ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,visible){@Override public View getView(int pos,View convert,android.view.ViewGroup parent){TextView t=convert instanceof TextView?(TextView)convert:text("",16,TEXT,false);t.setText(getItem(pos));t.setTextColor(fg(TEXT));t.setTextSize(16);t.setMinHeight(dp(48));t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dp(12),dp(8),dp(12),dp(8));return t;}};
   list.setAdapter(adapter);int height=Math.min(dp(search?330:270),Math.max(dp(52),items.size()*dp(49)));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height);lp.topMargin=dp(12);body.addView(list,lp);
   TextView empty=text("Нічого не знайдено",14,DIM,false);empty.setGravity(Gravity.CENTER);empty.setVisibility(items.isEmpty()?View.VISIBLE:View.GONE);add(body,empty,4);
   if(search)query.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence q,int a,int c,int f){}public void onTextChanged(CharSequence q,int a,int before,int count){String k=q.toString().toLowerCase(Locale.ROOT).trim();visible.clear();for(String x:items)if(AddressSearch.matches(x,k))visible.add(x);adapter.notifyDataSetChanged();empty.setVisibility(visible.isEmpty()?View.VISIBLE:View.GONE);}public void afterTextChanged(android.text.Editable e){}});
   list.setOnItemClickListener((parent,v,pos,id)->{String value=adapter.getItem(pos);if(value!=null){ref[0].dismiss();chosen.accept(value);}});
  });
 }
 private List<String> knownGroups(String id){
  Set<String> published=new HashSet<>();
  try{JSONObject cached=new JSONObject(prefs.getString("data_"+id,"{}"));JSONObject fact=cached.optJSONObject("fact"),days=fact==null?null:fact.optJSONObject("data");if(days!=null)for(String day:keys(days)){JSONObject obj=days.optJSONObject(day);if(obj!=null)published.addAll(keys(obj));}}catch(Exception ignored){}
  return RegionCatalog.selectableGroups(id,published);
 }
 private void choose(){String id=lookupRegion;pick("Обрати підчергу",regionName(id),knownGroups(id),true,g->{lookupRegion=id;saveLocation("Підчерга "+g,"GPV"+g,true,"","","",null);});}
 private LinearLayout placeOption(String glyph,String title,String hint,boolean primary,Runnable click){
  LinearLayout v=row();v.setPadding(dp(13),dp(12),dp(13),dp(12));v.setMinimumHeight(dp(68));v.setBackground(shape(primary?0xff3a3322:0xff303137,15));
  fixed(v,new Glyph(this,theme,glyph,primary?AMBER:DIM),32,32,0);LinearLayout labels=column();add(labels,text(title,16,TEXT,true),0);add(labels,text(hint,12,DIM,false),3);weighted(v,labels,12);v.setOnClickListener(w->click.run());return v;
 }
 private void addLocation(){recheckIndex=-1;pendingLookupPath=null;final Dialog[] d=new Dialog[1];d[0]=sheet("Додати адресу","Обери спосіб визначення підчерги",l->{
  add(l,placeOption("pin","Знайти за геолокацією","Визначити адресу та перевірити її",true,()->{d[0].dismiss();askLocation();}),14);
  add(l,placeOption("home","Ввести адресу вручну","Місто, вулиця та номер будинку",false,()->{d[0].dismiss();regionPicker(id->addressForm(id,"","",""));}),9);
  add(l,placeOption("zap","Обрати підчергу вручну","Якщо вже знаєш свою підчергу",false,()->{d[0].dismiss();regionPicker(id->{lookupRegion=id;choose();});}),9);
 });}
 private EditText addressField(LinearLayout l,String label,String value){
  add(l,text(label,13,DIM,true),10);EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(16);e.setTextColor(fg(TEXT));e.setHintTextColor(DIM);e.setHint(label);e.setText(value);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(120)});e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setBackground(shape(0xff303137,12));add(l,e,5);return e;
 }
 private void addressForm(String id,String city,String street,String house){
  final Dialog[] d=new Dialog[1];d[0]=sheet("Перевір адресу","Область, населений пункт, вулиця і будинок",l->{
   add(l,placeOption("pin",regionName(id),"Змінити область або оператора",false,()->{d[0].dismiss();regionPicker(next->addressForm(next,city,street,house));}),10);
   EditText c=addressField(l,"Населений пункт",city),st=addressField(l,"Вулиця",street),h=addressField(l,"Номер будинку",house);
   add(l,sheetButton("Знайти підчергу",true,()->{String cv=c.getText().toString().trim(),sv=st.getText().toString().trim(),hv=h.getText().toString().trim();if(cv.isEmpty()){c.setError("Вкажи населений пункт");return;}if(sv.isEmpty()){st.setError("Вкажи вулицю");return;}if(hv.isEmpty()){h.setError("Вкажи номер будинку");return;}d[0].dismiss();resolveEnteredAddress(id,cv,sv,hv);}),14);
   add(l,text("Адресу буде передано джерелу графіків лише після натискання кнопки пошуку.",12,DIM,false),8);
  });
 }
 private void resolveEnteredAddress(String id,String city,String street,String house){resolveEnteredAddress117(id,city,street,house,"");}
 private void resolveEnteredAddress117(String id,String city,String street,String house,String district){
  lookupRegion=id;pendingLookupPath=null;
  loadAddress("Пошук підчерги",()->{try{return new JSONObject(HttpTransport.resolveAddress(this,new JSONObject().put("region",id).put("city",city).put("street",street).put("house",house).put("district",district).toString()));}catch(Exception e){return new JSONObject().put("error","Довідник оператора не відповідає. Можна обрати підчергу вручну або перевірити дані спільноти.");}},res->{
   if(res.has("error")){addressFallback(id,city,street,house,res.optString("error"));return;}
   JSONArray districts=res.optJSONArray("districts");if(districts!=null){LinkedHashMap<String,String> choices=new LinkedHashMap<>();for(int i=0;i<districts.length();i++){JSONObject item=districts.optJSONObject(i);if(item!=null)choices.put(item.optString("label")+" · "+(i+1),item.optString("id"));}
    if(choices.isEmpty()){addressFallback(id,city,street,house,"Дільниці недоступні");return;}
    pick(res.optString("prompt","Обери дільницю"),regionName(id),new ArrayList<>(choices.keySet()),true,label->resolveEnteredAddress117(id,city,street,house,choices.get(label)));return;
   }
   List<String> found=new ArrayList<>();for(String raw:arrayStrings(res.optJSONArray("groups"))){String value=raw.startsWith("GPV")?raw:"GPV"+raw;if(value.matches("GPV[0-9]+(?:\\.[0-9]+)?")&&!found.contains(value))found.add(value);}
   if(found.isEmpty()||res.optJSONArray("path")==null){addressFallback(id,city,street,house,"Підчергу не підтверджено");return;}
   lookupRegion=id;pendingLookupPath=res.optJSONArray("path");String label=city+", "+street+", "+house;
   if(found.size()==1)confirmLocation(label,found.get(0),city,street,house,null);else pick("Обери свою підчергу",label,found,false,x->confirmLocation(label,x,city,street,house,null));
  },()->resolveEnteredAddress117(id,city,street,house,district));
 }

 private JSONObject addressVote119(String id,String city,String street,String house,String action,String vote)throws Exception{
  return apiPost("/address/vote",new JSONObject().put("region",id).put("city",city).put("street",street).put("house",house).put("action",action).put("group",vote));
 }
 private void addressCommunity119(int index,JSONObject place){
  String id=place.optString("region"),city=place.optString("city"),street=place.optString("street"),house=place.optString("house");
  if(city.isEmpty()||street.isEmpty()||house.isEmpty()){Toast.makeText(this,"Потрібна точна адреса будинку. Додай адресу через форму пошуку.",Toast.LENGTH_LONG).show();return;}
  addressCommunity119(id,city,street,house,place.optString("group"),index,place);
 }
 private void addressCommunity119(String id,String city,String street,String house,String current,int index,JSONObject place){
  final Dialog[] dialog=new Dialog[1];
  dialog[0]=sheet("Підчерга спільноти (Beta)",city+", "+street+", "+house,l->{
   add(l,text("Підтверджуй лише відому тобі підчергу будинку. Ім'я, квартиру та геолокацію не передаємо. Голос діє 90 днів; його можна відкликати.",13,DIM,false),6);
   if(!current.isEmpty())add(l,text("Обрана підчерга: "+current.replace("GPV",""),16,TEXT,true),5);
   LinearLayout results=column();add(l,results,8);final boolean[] busy={false};final Runnable[] refresh=new Runnable[1];final java.util.function.BiConsumer<String,String> submit=(action,vote)->{
    if(busy[0])return;busy[0]=true;results.removeAllViews();add(results,text("Завантаження…",14,DIM,false),8);
    addressExecutor.execute(()->{JSONObject response=null;try{response=addressVote119(id,city,street,house,action,vote);}catch(Exception ignored){}final JSONObject value=response;runOnUiThread(()->{
     busy[0]=false;if(isDestroyed()||dialog[0]==null||!dialog[0].isShowing())return;results.removeAllViews();
     if(value==null){add(results,text("Не вдалося отримати дані спільноти. Перевір підключення та спробуй ще раз.",13,DIM,false),5);add(results,sheetButton("Повторити",false,refresh[0]),6);return;}
     String recommendation=value.optString("recommended","");if(recommendation.equals("null"))recommendation="";
     JSONObject counts=value.optJSONObject("counts");
     if(counts!=null&&counts.length()>0){List<String> keys=new ArrayList<>();Iterator<String> it=counts.keys();while(it.hasNext())keys.add(it.next());Collections.sort(keys);for(String key:keys)add(results,text(key.replace("GPV","")+" · "+counts.optInt(key)+" підтверджень",15,TEXT,false),5);}
     else add(results,text("Недостатньо підтверджень для спільної рекомендації.",14,DIM,false),5);
     if(!recommendation.isEmpty()){
      final String chosen=recommendation;add(results,text("Рекомендація спільноти: "+chosen.replace("GPV",""),19,GREEN,true),8);
      if(!current.isEmpty()&&!chosen.equals(current))add(results,text("Відрізняється від обраної підчерги. Перевір дані оператора перед зміною.",13,AMBER,false),4);
      if(index<0)add(results,sheetButton("Використати цей графік",true,()->{dialog[0].dismiss();lookupRegion=id;pendingLookupPath=null;saveLocation(city+", "+street+", "+house,chosen,false,city,street,house,null);}),8);
      else if(!chosen.equals(current))add(results,sheetButton("Змінити обрану підчергу",false,()->{new AlertDialog.Builder(this).setTitle("Змінити підчергу?").setMessage("Рекомендація спільноти, не підтвердження оператора.").setNegativeButton("Скасувати",null).setPositiveButton("Змінити",(d,w)->{if(addresses.optJSONObject(index)!=place)return;try{String old=Alerts.key(place);place.put("group",chosen);place.remove("lookupPath");place.remove("addressChecked");ScheduleWidget.rebind(this,old,place);if(index==selected)group=chosen;persist();PushSync.schedule(this,true);dialog[0].dismiss();render();}catch(Exception ignored){}}).show();}),8);
     }
     String own=value.optString("myGroup","");if(!own.isEmpty()&&!own.equals("null"))add(results,text("Твій голос: "+own.replace("GPV",""),13,DIM,false),4);
     if(value.optBoolean("canVote")){
      add(results,sheetButton("Підтвердити або виправити підчергу",true,()->pick("Підчерга","Обери відому тобі підчергу",knownGroups(id),true,selected->{String v=selected.startsWith("GPV")?selected:"GPV"+selected;submitAddressVote119(id,city,street,house,v,dialog[0],refresh[0]);})),8);
      if(!own.isEmpty()&&!own.equals("null"))add(results,sheetButton("Відкликати голос",false,()->submitAddressVote119(id,city,street,house,"",dialog[0],refresh[0])),4);
     }else add(results,text("Голосування поки доступне лише пристроям з індивідуальним токеном.",12,DIM,false),5);
     Motion.wire(results);Motion.enter(results,dp(4));
    });});
   };
   if(index<0)add(l,sheetButton("Вказати підчергу вручну",false,()->{dialog[0].dismiss();lookupRegion=id;pendingLookupPath=null;chooseForAddress(city,street,house);}),8);
   refresh[0]=()->submit.accept("read","");handler.post(refresh[0]);
  });
 }
 private void submitAddressVote119(String id,String city,String street,String house,String vote,Dialog owner,Runnable refresh){
  new AlertDialog.Builder(this).setTitle(vote.isEmpty()?"Відкликати голос?":"Надіслати підтвердження?").setMessage("До API буде передано адресу будинку та підчергу. Індивідуальні голоси не публікуються.").setNegativeButton("Скасувати",null).setPositiveButton("Підтвердити",(d,w)->{addressExecutor.execute(()->{boolean ok=false;try{addressVote119(id,city,street,house,vote.isEmpty()?"clear":"vote",vote);ok=true;}catch(Exception ignored){}final boolean saved=ok;runOnUiThread(()->{if(isDestroyed()||!owner.isShowing())return;Toast.makeText(this,saved?"Голос оновлено":"Не вдалося надіслати голос",Toast.LENGTH_SHORT).show();refresh.run();});});}).show();
 }
 private void addressFallback(String id,String city,String street,String house,String detail){
  pendingLookupPath=null;lookupRegion=id;
  final Dialog[] d=new Dialog[1];d[0]=sheet("Підчергу не підтверджено","",l->{
   LinearLayout address=row();address.setGravity(Gravity.CENTER_VERTICAL);address.setPadding(dp(12),dp(6),dp(4),dp(6));address.setBackground(shape(surface(0xff303137),15));
   LinearLayout labels=column();add(labels,text(regionName(id),12,DIM,false),0);add(labels,text(city+", "+street+", "+house,16,TEXT,true),3);weighted(address,labels,0);
   headerAction(address,"edit","Виправити адресу",()->{d[0].dismiss();addressForm(id,city,street,house);});add(l,address,8);
   LinearLayout warning=row();warning.setGravity(Gravity.CENTER_VERTICAL);warning.setPadding(dp(12),dp(10),dp(12),dp(10));GradientDrawable warn=shape(surface(0xff3a3322),14);warn.setStroke(dp(1),AMBER);warning.setBackground(warn);
   fixed(warning,new Glyph(this,theme,"info",AMBER),24,24,0);weighted(warning,text(detail==null||detail.trim().isEmpty()?"Оператор не підтвердив підчергу цієї адреси.":detail,13,AMBER,false),10);add(l,warning,8);
   add(l,sheetButton("Вказати підчергу вручну",true,()->{d[0].dismiss();lookupRegion=id;pendingLookupPath=null;chooseForAddress(city,street,house);}),14);
   add(l,sheetButton("Перевірити підчергу спільноти (Beta)",false,()->{d[0].dismiss();addressCommunity119(id,city,street,house,"",-1,null);}),8);
   add(l,text("ДОВІДНИК ОПЕРАТОРА",11,DIM,true),18);
   LinearLayout operator=column();operator.setPadding(dp(6),dp(2),dp(6),dp(2));operator.setBackground(shape(surface(0xff292b32),15));
   menuAction108(operator,"refresh","Повторити пошук підчерги",TEXT,()->{d[0].dismiss();resolveEnteredAddress(id,city,street,house);});
   menuAction108(operator,"pin","Відкрити довідник оператора",TEXT,()->{d[0].dismiss();lookupRegion=id;addAddress();});
   menuAction108(operator,"globe","Перевірити на сайті оператора ↗",TEXT,()->openLink(site(id)));add(l,operator,6);
  });
 }
 private void chooseForAddress(String city,String street,String house){
  String id=lookupRegion;pendingLookupPath=null;pick("Обери підчергу",city+", "+street+", "+house,knownGroups(id),true,g->{lookupRegion=id;final Dialog[] d=new Dialog[1];d[0]=sheet("Підтвердити адресу",city+", "+street+", "+house,l->{add(l,text("Підчерга "+g,22,AMBER,true),14);add(l,text("Обрано вручну, оператором не підтверджено.",13,DIM,false),8);add(l,sheetButton("Зберегти адресу",true,()->{d[0].dismiss();saveLocation(city+", "+street+", "+house,"GPV"+g,false,city,street,house,null);}),12);});});
 }
 private JSONArray addressRules150(){try{return new JSONArray(prefs.getString("addressRules150","[]"));}catch(JSONException e){return new JSONArray();}}
 private String timeRule150(int minute){return String.format(Locale.ROOT,"%02d:%02d",minute/60,minute%60);}
 private void applyAddressRules150(){
  if(prefs==null||!foreground||prefs.getBoolean("autoLocation150",false)||!prefs.getBoolean("autoSchedule150",false))return;
  List<AddressRules150.Rule> rules=new ArrayList<>();JSONArray raw=addressRules150();
  for(int i=0;i<raw.length();i++){JSONObject o=raw.optJSONObject(i);if(o==null)continue;String address=o.optString("address");boolean exists=false;for(int j=0;j<addresses.length();j++){JSONObject a=addresses.optJSONObject(j);if(a!=null&&address.equals(Alerts.key(a)))exists=true;}if(exists)rules.add(new AddressRules150.Rule(o.optString("id"),address,o.optInt("minute",-1),o.optInt("days",0)));}
  AddressRules150.Event event=AddressRules150.latest(rules,LocalDateTime.now(Schedule.ZONE));if(event==null||event.key().equals(prefs.getString("autoScheduleEvent150","")))return;
  prefs.edit().putString("autoScheduleEvent150",event.key()).apply();
  for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a==null||!event.rule.address.equals(Alerts.key(a)))continue;if(i!=selected||overview()){autoSelecting150=true;try{addressDetail=true;selectAddress(i);}finally{autoSelecting150=false;}}break;}
 }
 private void scheduleAddressSettings150(){
  sheet("Автовибір за розкладом","Експериментальна функція · лише коли застосунок відкритий",l->{
   add(l,text("Після ручного вибору адреса залишиться активною до наступного запланованого перемикання. Розклад та геолокація не працюють одночасно.",13,DIM,false),6);
   Toggle enable=alertSwitch("Автоматичне перемикання",prefs.getBoolean("autoSchedule150",false));
   enable.setOnCheckedChangeListener((v,on)->{SharedPreferences.Editor e=prefs.edit().putBoolean("autoSchedule150",on).remove("autoScheduleEvent150");if(on)e.putBoolean("autoLocation150",false);e.apply();if(on){stopLocation150();applyAddressRules150();}});add(l,enable,8);
   LinearLayout list=column();add(l,list,8);Runnable[] draw=new Runnable[1];draw[0]=()->{list.removeAllViews();JSONArray rules=addressRules150();
    for(int i=0;i<rules.length();i++){JSONObject o=rules.optJSONObject(i);if(o==null)continue;String target=o.optString("address"),name="Адресу видалено";for(int j=0;j<addresses.length();j++){JSONObject a=addresses.optJSONObject(j);if(a!=null&&target.equals(Alerts.key(a)))name=placeName(a);}
     String dayNames="";String[] days={"Пн","Вт","Ср","Чт","Пт","Сб","Нд"};for(int j=0;j<7;j++)if((o.optInt("days")&(1<<j))!=0)dayNames+=(dayNames.isEmpty()?"":" ")+days[j];LinearLayout card=panel();add(card,text(timeRule150(o.optInt("minute"))+" · "+name,16,TEXT,true),0);add(card,text(dayNames,12,DIM,false),4);
     final int index=i;add(card,action("Видалити правило",()->{JSONArray current=addressRules150();current.remove(index);prefs.edit().putString("addressRules150",current.toString()).remove("autoScheduleEvent150").apply();draw[0].run();applyAddressRules150();}),5);add(list,card,6);
    }if(rules.length()==0)add(list,text("Немає правил",14,DIM,false),5);};draw[0].run();
   add(l,sheetButton("+ Додати правило",true,()->{
    if(addresses.length()==0){Toast.makeText(this,"Спочатку додай адресу",Toast.LENGTH_SHORT).show();return;}
    if(addressRules150().length()>=30){Toast.makeText(this,"Максимум 30 правил",Toast.LENGTH_SHORT).show();return;}
    List<String> labels=new ArrayList<>();List<String> keys=new ArrayList<>();for(int j=0;j<addresses.length();j++){JSONObject a=addresses.optJSONObject(j);if(a!=null){labels.add((j+1)+". "+placeName(a));keys.add(Alerts.key(a));}}
    pick("Адреса","Обери адресу для автоматичного перемикання",labels,false,label->{String key=keys.get(labels.indexOf(label));new TimePickerDialog(this,(picker,hour,minute)->{boolean[] picked={true,true,true,true,true,false,false};String[] days={"Понеділок","Вівторок","Середа","Четвер","П’ятниця","Субота","Неділя"};
     new AlertDialog.Builder(this).setTitle("Дні тижня").setMultiChoiceItems(days,picked,(dialog,index,checked)->picked[index]=checked).setNegativeButton("Скасувати",null).setPositiveButton("Додати",(dialog,w)->{int mask=0;for(int j=0;j<7;j++)if(picked[j])mask|=1<<j;if(mask==0)return;try{JSONArray current=addressRules150();current.put(new JSONObject().put("id",UUID.randomUUID().toString()).put("address",key).put("minute",hour*60+minute).put("days",mask));prefs.edit().putString("addressRules150",current.toString()).remove("autoScheduleEvent150").apply();draw[0].run();applyAddressRules150();}catch(JSONException ignored){}}).show();
    },8,0,true).show();});
   }),10);
  }).setOnDismissListener(d->render());
 }
 private static final int LOCATION_AUTO150=704;
 private android.location.LocationListener autoListener150;
 private android.location.LocationManager autoManager150;
 private long locationEpoch150,lastGeoAttempt150;
 private boolean geoBusy150,autoSelecting150,manualLocationOverride150;
 private String locationStatus150="Геолокація (Beta) · очікуємо точне місце",lastGeoKey150="";
 private TextView locationLabel150;
 private android.location.Location lastGeoFix150;
 private boolean locationPermission150(){return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED;}
 private void locationMessage150(String s){locationStatus150="Геолокація (Beta) · "+s;if(locationLabel150!=null)setTextIfDifferent(locationLabel150,locationStatus150);}
 private void locationSettings150(){
  sheet("Автовибір за геолокацією","Експериментальна функція",l->{
   add(l,text("Лише коли застосунок відкритий. Системний геокодер визначає адресу, а ЛампоСвіт порівнює її зі збереженими адресами на телефоні. Координати не зберігаються та не передаються до API ЛампоСвіт. Системний геокодер може використовувати інтернет.",14,DIM,false),8);
   Toggle toggle=alertSwitch("Автоматично обирати графік",prefs.getBoolean("autoLocation150",false));
   toggle.setOnCheckedChangeListener((v,on)->{SharedPreferences.Editor edit=prefs.edit().putBoolean("autoLocation150",on);if(on)edit.putBoolean("autoSchedule150",false).remove("autoScheduleEvent150");edit.apply();manualLocationOverride150=false;lastGeoKey150="";if(!on){stopLocation150();return;}if(locationPermission150())startLocation150();else requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_AUTO150);});add(l,toggle,10);
   add(l,text("Потрібен точний збіг населеного пункту, вулиці, будинку та області. Якщо адреса невідома або є кілька підчерг, поточний графік не зміниться. Ручний вибір діє до зміни визначеної адреси.",13,DIM,false),8);
   add(l,sheetButton("Знайти нову адресу",false,this::askLocation),8);
  }).setOnDismissListener(d->render());
 }
 private void stopLocation150(){
  locationEpoch150++;geoBusy150=false;lastGeoFix150=null;lastGeoAttempt150=0;
  if(autoManager150!=null&&autoListener150!=null)try{autoManager150.removeUpdates(autoListener150);}catch(Exception ignored){}
  autoListener150=null;autoManager150=null;
 }
 private void startLocation150(){
  if(prefs==null||!foreground||!prefs.getBoolean("autoLocation150",false)||!locationPermission150()||autoListener150!=null)return;
  autoManager150=(android.location.LocationManager)getSystemService(LOCATION_SERVICE);if(autoManager150==null)return;
  autoListener150=new android.location.LocationListener(){
   @Override public void onLocationChanged(android.location.Location fix){autoGeocode150(fix);}
   @Override public void onProviderEnabled(String provider){}
   @Override public void onProviderDisabled(String provider){}
   @Override public void onStatusChanged(String provider,int status,Bundle extras){}
  };
  boolean started=false;
  for(String provider:new String[]{android.location.LocationManager.GPS_PROVIDER,android.location.LocationManager.NETWORK_PROVIDER})try{
   if(!autoManager150.isProviderEnabled(provider))continue;
   autoManager150.requestLocationUpdates(provider,30000L,25f,autoListener150,Looper.getMainLooper());started=true;
   android.location.Location cached=autoManager150.getLastKnownLocation(provider);if(cached!=null)autoGeocode150(cached);
  }catch(Exception ignored){}
  if(!started){stopLocation150();locationMessage150("служба геолокації недоступна");}
 }
 private void autoGeocode150(android.location.Location fix){
  if(!foreground||!locationPermission150()||!prefs.getBoolean("autoLocation150",false)||geoBusy150||fix==null||!fix.hasAccuracy()||fix.getAccuracy()>35)return;
  long age=SystemClock.elapsedRealtimeNanos()-fix.getElapsedRealtimeNanos();
  if(age<0||age>90000000000L)return;
  long now=SystemClock.elapsedRealtime();
  if(lastGeoAttempt150>0&&now-lastGeoAttempt150<30000)return;
  if(lastGeoFix150!=null&&lastGeoFix150.distanceTo(fix)<25&&now-lastGeoAttempt150<180000)return;
  if(!android.location.Geocoder.isPresent()){locationMessage150("геокодер недоступний");return;}
  lastGeoAttempt150=now;lastGeoFix150=new android.location.Location(fix);geoBusy150=true;long epoch=locationEpoch150;
  android.location.Geocoder geocoder=new android.location.Geocoder(this,Locale.forLanguageTag("uk"));
  java.util.function.Consumer<List<android.location.Address>> done=list->runOnUiThread(()->{
   if(epoch!=locationEpoch150||isDestroyed()||!foreground)return;geoBusy150=false;
   if(!prefs.getBoolean("autoLocation150",false)||!locationPermission150())return;
   if(list==null||list.isEmpty()){locationMessage150("адресу не визначено");return;}
   android.location.Address a=list.get(0);
   String city=a.getLocality(),street=a.getThoroughfare(),house=a.getSubThoroughfare(),admin=a.getAdminArea();
   if(!"UA".equalsIgnoreCase(a.getCountryCode())||!LocationMatch150.complete(admin,city,street,house)){locationMessage150("адресу будинку не підтверджено");return;}
   String key=LocationMatch150.key(admin,city,street,house);
   if(!lastGeoKey150.isEmpty()&&!lastGeoKey150.equals(key))manualLocationOverride150=false;
   lastGeoKey150=key;
   if(manualLocationOverride150){locationMessage150("обрано вручну");return;}
   int match=-1;String identity="";
   for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p==null||p.optBoolean("groupOnly",false))continue;
    if(!LocationMatch150.matches(admin,city,street,house,p.optString("region"),p.optString("city"),p.optString("street"),p.optString("house")))continue;
    String candidate=p.optString("region")+"|"+p.optString("group");
    if(match>=0&&!identity.equals(candidate)){locationMessage150("кілька підчерг · обери вручну");return;}
    match=i;identity=candidate;
   }
   if(match<0){locationMessage150("невідома адреса · додай її");return;}
   locationMessage150("обрано "+placeName(addresses.optJSONObject(match)));
   if(match!=selected||overview()){autoSelecting150=true;try{addressDetail=true;selectAddress(match);}finally{autoSelecting150=false;}}
  });
  handler.postDelayed(()->{if(epoch==locationEpoch150&&geoBusy150){locationEpoch150++;geoBusy150=false;locationMessage150("не вдалося визначити адресу");}},20000);
  try{
   if(Build.VERSION.SDK_INT>=33)geocoder.getFromLocation(fix.getLatitude(),fix.getLongitude(),1,new android.location.Geocoder.GeocodeListener(){
    @Override public void onGeocode(List<android.location.Address> list){done.accept(list);}
    @Override public void onError(String error){done.accept(Collections.emptyList());}
   });else geocodeExecutor.execute(()->{try{done.accept(geocoder.getFromLocation(fix.getLatitude(),fix.getLongitude(),1));}catch(Exception e){done.accept(Collections.emptyList());}});
  }catch(Exception e){done.accept(Collections.emptyList());}
 }
 private static final int LOCATION_REQUEST=702;
 private void askLocation(){
  final Dialog[] d=new Dialog[1];d[0]=sheet("Визначити адресу","Лампо одноразово використовує місцезнаходження для підказки адреси. Системний геокодер може обробити координати. Лампо не зберігає координати.",l->{
   add(l,sheetButton("Дозволити та визначити",true,()->{d[0].dismiss();if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED||checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED)locateAddress();else requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_REQUEST);}),14);
   add(l,sheetButton("Ввести вручну",false,()->{d[0].dismiss();regionPicker(id->addressForm(id,"","",""));}),8);
  });
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
  super.onRequestPermissionsResult(request,permissions,results);if(request==703){Alerts.configure(this,true);Alerts.scan(this);render();return;}if(request==LOCATION_AUTO150){if(locationPermission150()&&foreground)startLocation150();else if(!locationPermission150()){prefs.edit().putBoolean("autoLocation150",false).apply();Toast.makeText(this,"Для автовибору потрібна точна геолокація",Toast.LENGTH_SHORT).show();}return;}if(request!=LOCATION_REQUEST)return;
  if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED||checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED)locateAddress();else regionPicker(id->addressForm(id,"","",""));
 }
 private Dialog locationDialog;
 private final ExecutorService geocodeExecutor=Executors.newSingleThreadExecutor();
 private void locateAddress(){
  final android.location.LocationManager lm=(android.location.LocationManager)getSystemService(LOCATION_SERVICE);
  final boolean fine=checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
  final boolean coarse=checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
  if(lm==null||(!fine&&!coarse)){regionPicker(id->addressForm(id,"","",""));return;}
  if(locationDialog!=null&&locationDialog.isShowing())locationDialog.dismiss();
  final Dialog[] ref=new Dialog[1];final TextView[] status=new TextView[1];
  final android.location.Location[] best=new android.location.Location[1];final boolean[] geocoding={false};
  final android.location.LocationListener[] listener=new android.location.LocationListener[1];
  final Runnable[] deadline=new Runnable[1],fixDeadline=new Runnable[1];
  Runnable manual=()->{if(ref[0]!=null&&ref[0].isShowing()){ref[0].dismiss();regionPicker(id->addressForm(id,"","",""));}};
  ref[0]=sheet("Визначаємо адресу","Шукаємо місцезнаходження. Якщо не вдасться, можна ввести адресу вручну.",l->{
   ProgressBar p=new ProgressBar(this);p.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(AMBER));centerAdd(l,p,38,38,16);
   status[0]=text("Очікуємо GPS або мережу…",14,DIM,false);add(l,status[0],12);
   add(l,sheetButton("Ввести адресу вручну",true,manual),14);
  });locationDialog=ref[0];
  Runnable stop=()->{if(listener[0]!=null)try{lm.removeUpdates(listener[0]);}catch(Exception ignored){}if(fixDeadline[0]!=null)handler.removeCallbacks(fixDeadline[0]);};
  ref[0].setOnDismissListener(v->{stop.run();if(deadline[0]!=null)handler.removeCallbacks(deadline[0]);if(locationDialog==ref[0])locationDialog=null;});
  java.util.function.Consumer<List<android.location.Address>> received=list->runOnUiThread(()->{
   if(isDestroyed()||!ref[0].isShowing())return;
   String city="",street="",admin="",house="";
   if(list!=null&&!list.isEmpty()){android.location.Address addr=list.get(0);if(addr.getCountryCode()==null||"UA".equalsIgnoreCase(addr.getCountryCode())){city=addr.getLocality();if(city==null)city=addr.getSubAdminArea();street=addr.getThoroughfare();admin=addr.getAdminArea();house=addr.getSubThoroughfare();}}
   final String c=city==null?"":city,st=street==null?"":street,area=admin==null?"":admin,h=house==null?"":house;
   ref[0].dismiss();String match=null;
   for(int i=0;i<REGION_NAMES.length;i++)if(REGION_NAMES[i].equalsIgnoreCase(area)){match=REGION_IDS[i];break;}
   if(match!=null)addressForm(match,c,st,h);else regionPicker(id->addressForm(id,c,st,h));
  });
  java.util.function.Consumer<android.location.Location> resolve=loc->{
   if(loc==null||geocoding[0]||!ref[0].isShowing())return;
   geocoding[0]=true;stop.run();status[0].setText("Перетворюємо координати на адресу…");
   if(!android.location.Geocoder.isPresent()){received.accept(Collections.emptyList());return;}
   android.location.Geocoder geo=new android.location.Geocoder(this,Locale.forLanguageTag("uk"));
   try{
    if(android.os.Build.VERSION.SDK_INT>=33){geo.getFromLocation(loc.getLatitude(),loc.getLongitude(),1,new android.location.Geocoder.GeocodeListener(){
     @Override public void onGeocode(List<android.location.Address> list){received.accept(list);}
     @Override public void onError(String error){received.accept(Collections.emptyList());}
    });}
    else geocodeExecutor.execute(()->{try{received.accept(geo.getFromLocation(loc.getLatitude(),loc.getLongitude(),1));}catch(Exception e){received.accept(Collections.emptyList());}});
   }catch(Exception e){received.accept(Collections.emptyList());}
  };
  deadline[0]=()->{if(!isDestroyed()&&ref[0].isShowing()){ref[0].dismiss();Toast.makeText(this,"Не вдалося визначити адресу. Введи її вручну.",Toast.LENGTH_LONG).show();regionPicker(id->addressForm(id,"","",""));}};
  handler.postDelayed(deadline[0],15000);
  fixDeadline[0]=()->{if(!ref[0].isShowing()||geocoding[0])return;if(best[0]!=null)resolve.accept(best[0]);else deadline[0].run();};
  handler.postDelayed(fixDeadline[0],8000);
  listener[0]=new android.location.LocationListener(){
   @Override public void onLocationChanged(android.location.Location loc){
    if(!ref[0].isShowing()||geocoding[0]||loc==null)return;
    if(best[0]==null||loc.getAccuracy()<best[0].getAccuracy())best[0]=loc;
    if(loc.hasAccuracy()&&loc.getAccuracy()<=100)resolve.accept(loc);
   }
   @Override public void onProviderEnabled(String provider){}
   @Override public void onProviderDisabled(String provider){}
   @Override public void onStatusChanged(String provider,int status,Bundle extras){}
  };
  boolean started=false;String[] providers=fine?new String[]{android.location.LocationManager.NETWORK_PROVIDER,android.location.LocationManager.GPS_PROVIDER}:new String[]{android.location.LocationManager.NETWORK_PROVIDER};
  for(String provider:providers){
   try{if(!lm.isProviderEnabled(provider))continue;
    android.location.Location cached=lm.getLastKnownLocation(provider);
    if(cached!=null&&SystemClock.elapsedRealtimeNanos()-cached.getElapsedRealtimeNanos()<=120000000000L&&cached.hasAccuracy()&&cached.getAccuracy()<=100){resolve.accept(cached);return;}
    lm.requestLocationUpdates(provider,0L,0f,listener[0],Looper.getMainLooper());started=true;
   }catch(Exception ignored){}
  }
  if(!started)deadline[0].run();
 }
 private void persist(){prefs.edit().putString("addresses",addresses.toString()).putInt("selectedAddress",selected).putString("group",group).apply();Alerts.configure(this,false);Alerts.scan(this);ScheduleWidget.refresh(this);Alerts.status(this);}
 private void selectAddress(int i){JSONObject a=addresses.optJSONObject(i);if(a==null)return;if(!autoSelecting150)manualLocationOverride150=true;selected=i;group=a.optString("group","");String next=a.optString("region","kyiv-region");boolean changed=!next.equals(region);if(changed){region=next;loadCache(region);lastAttempt=0;message="";}
  prefs.edit().putString("addresses",addresses.toString()).putInt("selectedAddress",selected).putString("group",group).apply();render();
  addressPreferencesDirty=true;handler.removeCallbacks(applyAddressPreferences);handler.postDelayed(applyAddressPreferences,outgoing111!=null?390:0);
  if(changed||fetched==0)refresh(false,false);
 }
 private class LeadPicker extends LinearLayout {
  Runnable changed=()->{};final TreeSet<Integer> chosen=new TreeSet<>();final ArrayList<TextView> chips=new ArrayList<>();final LinearLayout extra;
  LeadPicker(int[] initial){super(MainActivity.this);setOrientation(VERTICAL);for(int n:initial)chosen.add(n);
   LinearLayout line=row();for(int n:new int[]{5,10,15,30,60}){TextView chip=text(n+" хв",13,TEXT,true);chip.setTag(n);chip.setGravity(Gravity.CENTER);chip.setMinHeight(dp(48));chip.setOnClickListener(v->{if(chosen.contains(n)){if(chosen.size()==1){Toast.makeText(MainActivity.this,"Залиши одне нагадування або вимкни цю подію",Toast.LENGTH_SHORT).show();return;}chosen.remove(n);}else if(chosen.size()<ReminderRules.MAX_LEADS)chosen.add(n);else {Toast.makeText(MainActivity.this,"До 5 нагадувань",Toast.LENGTH_SHORT).show();return;}update();});chips.add(chip);weighted(line,chip,chips.size()==1?0:4);}add(this,line,5);
   LinearLayout custom=row();EditText value=numberField("1–180",0);weighted(custom,value,0);TextView plus=sheetButton("+ Додати",false,()->{try{int n=Integer.parseInt(value.getText().toString());if(n<1||n>180||(!chosen.contains(n)&&chosen.size()>=5))throw new Exception();chosen.add(n);value.setText("");update();}catch(Exception e){value.setError("1–180 хв, до 5 значень");}});LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-2,-2);ap.leftMargin=dp(8);custom.addView(plus,ap);add(this,custom,5);extra=column();add(this,extra,2);update();
  }
  void update(){for(TextView v:chips){boolean yes=chosen.contains((Integer)v.getTag());v.setSelected(yes);v.setBackground(shape(yes?AMBER:0xff303137,12));v.setTextColor(fg(yes?BG:TEXT));v.setContentDescription(v.getText()+ (yes?", обрано":", не обрано"));}extra.removeAllViews();for(int n:chosen)if(n!=5&&n!=10&&n!=15&&n!=30&&n!=60){TextView chip=sheetButton(n+" хв  ×",false,()->{if(chosen.size()==1){Toast.makeText(MainActivity.this,"Залиши одне нагадування",Toast.LENGTH_SHORT).show();return;}chosen.remove(n);update();});add(extra,chip,4);}Motion.wire(extra);changed.run();}
  int[] values(){if(chosen.isEmpty())throw new IllegalArgumentException("Обери час нагадування");return ReminderRules.normalize(chosen,15);}
  void enabled(boolean value){enableTree(this,value);}
 }
 private void enableTree(View v,boolean enabled){v.setEnabled(enabled);v.setAlpha(enabled?1f:.55f);if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)enableTree(g.getChildAt(i),enabled);}}
 private EditText numberField(String hint,int value){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setHintTextColor(fg(DIM));e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setTextColor(fg(TEXT));e.setTextSize(15);e.setPadding(dp(10),dp(7),dp(10),dp(7));e.setBackground(shape(0xff303137,12));e.setMinHeight(dp(48));e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(3)});if(value>0)e.setText(String.valueOf(value));return e;}
 private int number(EditText e,int min,int max){int n=Integer.parseInt(e.getText().toString());if(n<min||n>max)throw new IllegalArgumentException();return n;}
 private void notificationSettings(int index){
  JSONObject entry=addresses.optJSONObject(index);if(entry==null)return;
  final Dialog[] d=new Dialog[1];d[0]=sheet("Сповіщення",placeName(entry)+" · Підчерга "+entry.optString("group").replace("GPV",""),l->{
   Toggle master=alertSwitch("Увімкнути сповіщення",entry.optBoolean("notify",false)),before=alertSwitch("До відключення",entry.optBoolean("notifyBefore",true)),restore=alertSwitch("До увімкнення",entry.optBoolean("notifyRestore",false));
   Toggle changes=alertSwitch("Зміни графіка",entry.optBoolean("notifyChanges",true)),emergency=alertSwitch("Аварійні відключення",entry.optBoolean("notifyEmergency",true)),cancel=alertSwitch("Скасування відключення",entry.optBoolean("notifyCancel",true)),tomorrow=alertSwitch("Графік на завтра",entry.optBoolean("notifyTomorrow",true)),charge=alertSwitch("Нагадати зарядити пристрої",entry.optBoolean("notifyCharge",true)),quiet=alertSwitch("Тихі години",entry.optBoolean("quiet",false));
   LeadPicker offTimes=new LeadPicker(Alerts.leads(entry,false)),onTimes=new LeadPicker(Alerts.leads(entry,true));
   add(l,master,10);if(!Alerts.allowed(this))add(l,text("Android блокує сповіщення. Налаштування збережуться, але потрібен системний дозвіл.",12,AMBER,true),5);add(l,text("НАГАДУВАННЯ · ДО 5 ЗНАЧЕНЬ",11,DIM,true),16);add(l,before,6);add(l,offTimes,4);add(l,restore,12);add(l,onTimes,4);add(l,text("ПОДІЇ",11,DIM,true),16);for(Toggle t:new Toggle[]{changes,emergency,cancel,tomorrow,charge})add(l,t,6);
   LinearLayout charging=column();EditText threshold=numberField("30–720 хв",entry.optInt("chargeDuration",180)),chargeLead=numberField("1–180 хв",entry.optInt("chargeLead",60));
   add(charging,text("Якщо відключення триває від (хв)",12,DIM,false),4);add(charging,threshold,4);add(charging,text("Нагадати за (хв)",12,DIM,false),6);add(charging,chargeLead,4);add(l,charging,4);
   add(l,quiet,12);LinearLayout quietRow=row();EditText startHour=numberField("0–23",entry.optInt("quietStart",22)),endHour=numberField("0–23",entry.optInt("quietEnd",7));startHour.setText(String.valueOf(entry.optInt("quietStart",22)));endHour.setText(String.valueOf(entry.optInt("quietEnd",7)));weighted(quietRow,text("З",14,DIM,false),0);weighted(quietRow,startHour,0);weighted(quietRow,text("До",14,DIM,false),8);weighted(quietRow,endHour,0);add(l,quietRow,4);
   Runnable update=()->{boolean on=master.isChecked();for(Toggle t:new Toggle[]{before,restore,changes,emergency,cancel,tomorrow,charge,quiet})t.setEnabled(on);offTimes.enabled(on&&before.isChecked());onTimes.enabled(on&&restore.isChecked());enableTree(charging,on&&charge.isChecked());enableTree(quietRow,on&&quiet.isChecked());};
   TextView saved=text("Натисни «Зберегти», щоб застосувати зміни.",12,DIM,false);
   Runnable save=()->{try{int qs=number(startHour,0,23),qe=number(endHour,0,23),ct=number(threshold,30,720),cl=number(chargeLead,1,180);int[] off=offTimes.values(),on=onTimes.values();entry.put("notify",master.isChecked()).put("notifyBefore",before.isChecked()).put("notifyRestore",restore.isChecked()).put("notifyMinutes",off[0]).put("notifyLeads",Alerts.jsonLeads(off)).put("restoreMinutes",on[0]).put("restoreLeads",Alerts.jsonLeads(on)).put("notifyChanges",changes.isChecked()).put("notifyEmergency",emergency.isChecked()).put("notifyCancel",cancel.isChecked()).put("notifyTomorrow",tomorrow.isChecked()).put("notifyCharge",charge.isChecked()).put("quiet",quiet.isChecked());
    entry.put("quietStart",qs).put("quietEnd",qe).put("chargeDuration",ct).put("chargeLead",cl);saveAddressPreference();flushAddressPreferences();d[0].dismiss();if(master.isChecked()&&Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this))requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);}catch(Exception ignored){saved.setText("Перевір числа: години 0–23, тривалість 30–720 хв, нагадування 1–180 хв.");}};
   offTimes.changed=()->{};onTimes.changed=()->{};
   for(Toggle t:new Toggle[]{master,before,restore,changes,emergency,cancel,tomorrow,charge,quiet})t.setOnCheckedChangeListener((v,on)->{update.run();});
   update.run();
   add(l,saved,10);add(l,sheetButton("Зберегти",true,save),8);add(l,text("Сповіщення за графіком оператора. Android може затримувати доставку.",12,DIM,false),5);
   add(l,sheetButton("Перевірити сповіщення",false,this::notificationTest),8);add(l,sheetButton("Звуки й канали Android",false,()->{Alerts.channels(this);startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}),8);
  });d[0].setOnDismissListener(dialog->{flushAddressPreferences();render();});
 }
 private String notificationSummary(JSONObject p){List<String> parts=new ArrayList<>();if(p.optBoolean("notifyBefore",true))parts.add("вимкнення "+leadText(Alerts.leads(p,false)));if(p.optBoolean("notifyRestore",false))parts.add("увімкнення "+leadText(Alerts.leads(p,true)));return parts.isEmpty()?"Увімкнено":"Увімкнено · "+String.join(" · ",parts);}
 private String leadText(int[] values){StringBuilder b=new StringBuilder();for(int v:values){if(b.length()>0)b.append(", ");b.append(v);}return b+" хв";}
 private void notificationTest(){
  sheet("Перевірка сповіщень","Локальний тест і доставка через Firebase — окремі перевірки.",l->{
   Alerts.channels(this);TextView permit=text(Alerts.allowed(this)?"Дозвіл Android надано":"Сповіщення вимкнені в Android",14,Alerts.allowed(this)?GREEN:AMBER,true);add(l,permit,10);
   add(l,sheetButton("Налаштування Android",false,()->startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()))),6);
   add(l,sheetButton("Надіслати локальний тест",true,()->{if(!Alerts.channelAllowed(this,"diagnostic|test")){permit.setText("Немає дозволу або канал тесту вимкнено");if(Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this))requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);return;}Alerts.post(this,"diagnostic|test","Локальний тест","Сповіщення створено на цьому пристрої.");permit.setText("Локальне сповіщення передано Android");}),8);
   TextView status=text("Firebase: ще не перевірено",13,DIM,false);add(l,status,12);
   TextView send=sheetButton("Надіслати тест Firebase",true,()->{});send.setOnClickListener(v->{if(!Alerts.channelAllowed(this,"diagnostic|test")){status.setText("Увімкни дозвіл та канал тестових сповіщень");return;}send.setEnabled(false);String nonce=UUID.randomUUID().toString().replace("-","");long start=System.currentTimeMillis();PushSync.prefs(this).edit().putString("testNonce",nonce).putLong("testAt",start).remove("testReceived").apply();status.setText("Реєстрація та запит до сервера…");executor.execute(()->{boolean ok;try{ok=PushSync.test(this,nonce);}catch(Exception e){ok=false;}final boolean accepted=ok;runOnUiThread(()->{if(isDestroyed())return;if(!accepted){status.setText("Сервер не прийняв тест. Перевір реєстрацію FCM, підключення та версію API.");send.setEnabled(true);return;}status.setText("Firebase прийняв повідомлення. Очікуємо підтвердження пристрою.");handler.post(new Runnable(){public void run(){if(isDestroyed()||!status.isAttachedToWindow())return;if(PushSync.prefs(MainActivity.this).getLong("testReceived",0)>=start){status.setText("Firebase: доставлено до застосунку");send.setEnabled(true);}else if(System.currentTimeMillis()-start>=120000){status.setText("Firebase прийняв тест, але доставка не підтверджена.");send.setEnabled(true);}else handler.postDelayed(this,1000);}});});});});add(l,send,8);
  });
 }
 private void notificationHistory(){final Dialog[] ref=new Dialog[1];ref[0]=sheet("Історія сповіщень","Локальні повідомлення, передані Android; прочитання не відстежується.",l->{
  JSONArray history=NotificationLog.read(this);if(history.length()==0)add(l,text("Сповіщень ще немає.",14,DIM,false),12);
  for(int k=history.length()-1;k>=Math.max(0,history.length()-60);k--){JSONObject e=history.optJSONObject(k);if(e==null)continue;LinearLayout card=panel();add(card,text(e.optString("title"),15,TEXT,true),0);add(card,text(e.optString("body"),13,DIM,false),5);add(card,text(Instant.ofEpochMilli(e.optLong("time")).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM · HH:mm")),11,DIM,false),7);add(l,card,7);}
  if(history.length()>0)add(l,sheetButton("Очистити історію",false,()->new AlertDialog.Builder(this).setTitle("Очистити історію?").setNegativeButton("Скасувати",null).setPositiveButton("Очистити",(d,w)->{NotificationLog.clear(this);ref[0].dismiss();notificationHistory();}).show()),10);
 });}
 private Toggle alertSwitch(String label,boolean value){return new Toggle(this,theme,label,value);}

 private static final String[] PLACE_ICONS={"home","work","village","person","dog","cat","shop","heart","family","school","car","hospital","star","pin"};
 private static final String[] PLACE_LABELS={"Дім","Робота","Село","Людина","Песик","Котик","Магазин","Серце","Родина","Навчання","Авто","Лікарня","Зірка","Місце"};
 private static final int[] PLACE_COLORS={AMBER,0xffffa26d,0xffff777c,0xffef9fce,0xffb5a1ff,0xff83b9ff,0xff74d9ee,0xff70ef8e,0xffa5d77f,0xffe5e6eb};
 private static final String[] COLOR_LABELS={"Жовтий","Помаранчевий","Червоний","Рожевий","Фіолетовий","Синій","Блакитний","Зелений","Салатовий","Білий"};
 private int placeColor(JSONObject a){int value=a.optInt("iconColor",AMBER);for(int c:PLACE_COLORS)if(c==value)return c;return AMBER;}
 private String placeIcon(JSONObject a){String icon=a.optString("icon","pin");if(icon.equals("man")||icon.equals("woman"))return "person";if(icon.equals("hamster"))return "shop";return Arrays.asList(PLACE_ICONS).contains(icon)?icon:"pin";}
 private String placeName(JSONObject a){String title=a.optString("name","").trim();return title.isEmpty()?a.optString("address",regionName(a.optString("region","kyiv-region"))):title;}
 private String placeDetail(JSONObject a){return a.optString("address")+" · "+a.optString("group").replace("GPV","");}
 private void pinPlace(int index){JSONObject a=addresses.optJSONObject(index);if(a==null)return;boolean enable=!a.optBoolean("pinned",false);try{for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null)p.put("pinned",enable&&i==index);}}catch(JSONException ignored){}placesOffset=0;placesScroll=null;persist();render();Toast.makeText(this,enable?"Закріплено як основну адресу":"Адресу відкріплено",Toast.LENGTH_SHORT).show();}
 private void menuAction108(LinearLayout menu,String glyph,String label,int color,Runnable click){
  if(menu.getChildCount()>0){View line=new View(this);line.setBackgroundColor(surface(0xff34363b));menu.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));}
  LinearLayout item=row();item.setPadding(dp(9),dp(5),dp(8),dp(5));item.setMinimumHeight(dp(48));item.setGravity(Gravity.CENTER_VERTICAL);
  fixed(item,new Glyph(this,theme,glyph,color),23,23,0);weighted(item,text(label,14,color,false),12);fixed(item,text("›",20,DIM,false),16,28,4);item.setContentDescription(label);item.setFocusable(true);item.setOnClickListener(v->click.run());add(menu,item,0);
 }
 private void placeActions(int index){JSONObject a=addresses.optJSONObject(index);if(a==null)return;final Dialog[] d=new Dialog[1];d[0]=sheet(placeName(a),placeDetail(a),l->{
  LinearLayout quick=row();quick.setGravity(Gravity.CENTER_VERTICAL);
  weighted(quick,action(a.optBoolean("pinned",false)?"Відкріпити":"Основна",()->{d[0].dismiss();pinPlace(index);}),0);
  headerAction(quick,"settings","Редагувати назву та іконку",()->{d[0].dismiss();editPlace(index);});
  headerAction(quick,"bell","Сповіщення",()->{d[0].dismiss();notificationSettings(index);});
  headerAction(quick,"share","Поділитися графіком",()->{d[0].dismiss();shareAddress(a);});add(l,quick,8);
  LinearLayout menu=column();menu.setPadding(dp(6),dp(2),dp(6),dp(2));menu.setBackground(shape(0xff292b32,16));add(l,menu,10);
  if(!a.optBoolean("groupOnly",false)){menuAction108(menu,"refresh","Перевірити підчергу",TEXT,()->{d[0].dismiss();recheckAddress(index,a);});menuAction108(menu,"zap","Підчерга спільноти (Beta)",TEXT,()->{d[0].dismiss();addressCommunity119(index,a);});}
  menuAction108(menu,"home","Статус будинку",TEXT,()->{d[0].dismiss();houseStatus(a);});
  menuAction108(menu,"clock","Знайти час зі світлом",TEXT,()->{d[0].dismiss();planning();});
  menuAction108(menu,"zap","Фактична наявність світла",TEXT,()->{d[0].dismiss();community(a);});
  menuAction108(menu,"trash","Видалити адресу",RED,()->{d[0].dismiss();removeAddress(index);});
 });}
 private void recheckAddress(int index,JSONObject existing){String id=existing.optString("region");JSONArray path=existing.optJSONArray("lookupPath");
  if(path==null){new AlertDialog.Builder(this).setTitle("Повторна перевірка адреси").setMessage("Для адреси зі старої версії потрібно один раз обрати точну адресу в довіднику оператора. Поточну підчергу не буде змінено без підтвердження.").setNegativeButton("Скасувати",null).setPositiveButton("Перевірити",(d,w)->{recheckIndex=index;lookupRegion=id;addAddress();}).show();return;}
  new AlertDialog.Builder(this).setTitle("Перевірити підчергу?").setMessage("Надішлемо ідентифікатори збереженої адреси довіднику цього оператора.").setNegativeButton("Скасувати",null).setPositiveButton("Перевірити",(d,w)->{
    String endpoint=LAMPO_API+"/address?region="+id+"&path="+encodeSafe(path.toString());
    loadAddress("Перевірка підчерги",()->new JSONObject(download(endpoint,256*1024)),res->{List<String> gs=arrayStrings(res.optJSONArray("groups"));if(gs.isEmpty()){sheet("Не вдалося перевірити",res.optString("error","Оператор не підтвердив підчергу. Попередні дані збережено."),l->{});return;}if(gs.size()==1)confirmRecheck(index,existing,existing.optString("address"),"GPV"+gs.get(0).replaceFirst("^GPV",""),path);else pick("Підчерги оператора","Обери підтверджену підчергу",gs,false,g->confirmRecheck(index,existing,existing.optString("address"),"GPV"+g.replaceFirst("^GPV",""),path));},()->recheckAddress(index,existing));}).show();
 }
 private void confirmRecheck(int index,JSONObject existing,String label,String proposed,JSONArray path){if(addresses.optJSONObject(index)!=existing||!proposed.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))return;String old=existing.optString("group");new AlertDialog.Builder(this).setTitle("Результат перевірки").setMessage(label+"\nПоточна: "+old.replace("GPV","")+"\nПідтверджена оператором: "+proposed.replace("GPV","")).setNegativeButton("Залишити без змін",null).setPositiveButton("Підтвердити",(d,w)->{if(addresses.optJSONObject(index)!=existing)return;try{String oldWidgetKey=Alerts.key(existing);existing.put("address",label).put("group",proposed).put("lookupPath",path).put("addressChecked",System.currentTimeMillis());ScheduleWidget.rebind(this,oldWidgetKey,existing);if(index==selected){group=proposed;loadCache(region);}persist();PushSync.schedule(this,true);render();}catch(Exception ignored){}}).show();}
 private void editPlace(int index){
  JSONObject a=addresses.optJSONObject(index);if(a==null)return;
  Dialog d=new Dialog(this);
  final String[] picked={placeIcon(a)};final int[] selectedColor={placeColor(a)};
  Runnable saveIcon=()->{try{a.put("icon",picked[0]).put("iconColor",selectedColor[0]);saveAddressPreference();}catch(JSONException ignored){}};
  LinearLayout body=new LinearLayout(this){
   @Override protected void onMeasure(int w,int h){
    int limit=(int)(getResources().getDisplayMetrics().heightPixels*.86f);
    if(View.MeasureSpec.getMode(h)!=View.MeasureSpec.UNSPECIFIED)limit=Math.min(limit,View.MeasureSpec.getSize(h));
    super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(limit,View.MeasureSpec.AT_MOST));
   }
  };
  body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(18),dp(10),dp(18),dp(16));body.setBackground(shape(0xff202126,26));
  body.setFocusableInTouchMode(true);
  addSheetHandle113(body,d);
  LinearLayout head=row();weighted(head,text("Редагувати адресу",24,TEXT,true),0);
  TextView close=text("×",27,DIM,true);close.setGravity(Gravity.CENTER);close.setBackground(shape(0xff34353b,12));close.setContentDescription("Закрити");close.setOnClickListener(v->d.dismiss());fixed(head,close,42,42,6);add(body,head,2);
  ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.setVerticalScrollBarEnabled(false);
  LinearLayout l=column();l.setPadding(0,0,0,dp(8));sc.addView(l,new FrameLayout.LayoutParams(-1,-2));
  LinearLayout.LayoutParams scrollParams=new LinearLayout.LayoutParams(-1,-2,1);scrollParams.topMargin=dp(6);body.addView(sc,scrollParams);
  add(l,text(placeDetail(a),14,DIM,false),0);
  add(l,text("Назва",14,DIM,true),12);
  EditText name=new EditText(this);name.setSingleLine(true);name.setTextColor(fg(TEXT));name.setHintTextColor(DIM);name.setHint("Наприклад, Дім");name.setText(a.optString("name",""));name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});name.setBackground(shape(0xff303137,13));name.setPadding(dp(12),dp(10),dp(12),dp(10));add(l,name,6);watchText(name,()->{try{a.put("name",name.getText().toString().trim());saveAddressPreference();}catch(JSONException ignored){}});
  add(l,text("Іконка",14,DIM,true),12);
  final View[] cells=new View[PLACE_ICONS.length];final Glyph[] previews=new Glyph[PLACE_ICONS.length];
  for(int r=0;r<(PLACE_ICONS.length+4)/5;r++){
   LinearLayout line=row();line.setBaselineAligned(false);
   for(int col=0;col<5;col++){
    final int k=r*5+col;
    FrameLayout cell=new FrameLayout(this);
    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(49),1);cp.leftMargin=col==0?0:dp(6);line.addView(cell,cp);
    if(k>=PLACE_ICONS.length)continue;
    cell.setBackground(placeBackground(PLACE_ICONS[k].equals(picked[0])));
    previews[k]=new Glyph(this,theme,PLACE_ICONS[k],selectedColor[0]);cell.addView(previews[k],new FrameLayout.LayoutParams(dp(30),dp(30),Gravity.CENTER));
    cells[k]=cell;cell.setContentDescription(PLACE_LABELS[k]);cell.setOnClickListener(v->{picked[0]=PLACE_ICONS[k];saveIcon.run();for(int j=0;j<cells.length;j++)if(cells[j]!=null)cells[j].setBackground(placeBackground(PLACE_ICONS[j].equals(picked[0])));});
   }
   add(l,line,6);
  }
  add(l,text("Колір іконки",14,DIM,true),12);
  final View[] swatches=new View[PLACE_COLORS.length];
  for(int r=0;r<(PLACE_COLORS.length+4)/5;r++){
   LinearLayout line=row();line.setBaselineAligned(false);
   for(int col=0;col<5;col++){
    final int k=r*5+col;FrameLayout swatch=new FrameLayout(this);
    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(40),1);cp.leftMargin=col==0?0:dp(6);line.addView(swatch,cp);
    if(k>=PLACE_COLORS.length)continue;
    swatch.setBackground(placeBackground(PLACE_COLORS[k]==selectedColor[0]));View dot=new View(this);dot.setBackground(shape(PLACE_COLORS[k],30));swatch.addView(dot,new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));swatches[k]=swatch;
    swatch.setContentDescription(COLOR_LABELS[k]);swatch.setOnClickListener(v->{selectedColor[0]=PLACE_COLORS[k];saveIcon.run();for(int j=0;j<swatches.length;j++)if(swatches[j]!=null)swatches[j].setBackground(placeBackground(PLACE_COLORS[j]==selectedColor[0]));for(Glyph g:previews)if(g!=null){g.ink=selectedColor[0];g.invalidate();}});
   }
   add(l,line,6);
  }
  add(body,text("Зміни зберігаються автоматично",12,DIM,false),10);
  d.setContentView(body);Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
  Motion.wire(body);if(w!=null)w.setWindowAnimations(Motion.enabled(this)?R.style.LampoSheetAnimation:0);boolean hint=pendingOnboarding==index;if(hint)pendingOnboarding=-1;d.setOnDismissListener(dialog->{flushAddressPreferences();render();if(hint)notificationHint(index);});body.requestFocus();d.show();if(w!=null){w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels,dp(560)),-2);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams attrs=w.getAttributes();attrs.dimAmount=.62f;w.setAttributes(attrs);}
 }
 private GradientDrawable placeBackground(boolean chosen){GradientDrawable b=shape(chosen?0xff393324:0xff25262c,16);b.setStroke(dp(chosen?2:1),chosen?fg(AMBER):surface(0xff393a42));return b;}
 private void manageAddresses(){final Dialog[] d=new Dialog[1];d[0]=sheet("Збережені адреси","Натисни, щоб обрати · затисни для налаштувань",l->{
  ScrollView sc=new ScrollView(this){@Override protected void onMeasure(int w,int h){int cap=Math.min(dp(460),(int)(getResources().getDisplayMetrics().heightPixels*.48f));super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(cap,View.MeasureSpec.AT_MOST));}};sc.setFillViewport(false);sc.setVerticalScrollBarEnabled(false);LinearLayout items=column();sc.addView(items);
  for(int i=0;i<addresses.length();i++){final int n=i;JSONObject a=addresses.optJSONObject(i);if(a==null)continue;LinearLayout item=row();item.setPadding(dp(12),dp(12),dp(8),dp(12));item.setMinimumHeight(dp(86));item.setBackground(placeBackground(i==selected));fixed(item,new Glyph(this,theme,placeIcon(a),placeColor(a)),30,34,0);LinearLayout labels=column();add(labels,text(placeName(a)+(a.optBoolean("pinned",false)?" · Основне":""),16,TEXT,true),0);add(labels,text(placeDetail(a),13,DIM,false),4);weighted(item,labels,10);TextView more=text("⋯",24,AMBER,true);more.setGravity(Gravity.CENTER);more.setContentDescription("Налаштування місця");fixed(item,more,44,44,4);more.setOnClickListener(v->{d[0].dismiss();placeActions(n);});item.setOnClickListener(v->{d[0].dismiss();selectAddress(n);});item.setOnLongClickListener(v->{d[0].dismiss();placeActions(n);return true;});add(items,item,8);}
  if(addresses.length()>0)add(l,sc,6);else add(l,text("Немає збережених місць",14,DIM,false),14);
  add(l,sheetButton("Сортувати адреси",false,()->{d[0].dismiss();sortAddresses();}),8);add(l,sheetButton("+  Додати адресу",true,()->{d[0].dismiss();addLocation();}),14);
 });}
 private String shortAddress(JSONObject a){
  if(a.optBoolean("groupOnly",false))return "";
  String street=a.optString("street","").trim(),house=a.optString("house","").trim();
  String address=a.optString("address","").trim();
  if(street.isEmpty()){
   String[] parts=address.split(",\\s*");
   if(parts.length>=3){street=parts[parts.length-2].trim();house=parts[parts.length-1].trim();}
   else if(parts.length==2){street=parts[0].trim();house=parts[1].trim();}
   else street=address;
  }
  street=street.replaceFirst("(?iu)^(вулиця|вул\\.?|провулок|пров\\.?|проспект|просп\\.?)\\s+","");
  return (street+(house.isEmpty()?"":", "+house)).trim();
 }
 private String compactPlaceName(JSONObject a){
  String name=a.optString("name","").trim();if(!name.isEmpty())return name;
  String address=shortAddress(a);return address.isEmpty()?placeName(a):address;
 }
 private String compactPlaceDetail(JSONObject a){
  String address=shortAddress(a),g=a.optString("group").replace("GPV","");
  return address.isEmpty()?"Підчерга "+g:address+" · "+g;
 }
 private List<Integer> placeOrder(){List<Integer> order=new ArrayList<>();for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a!=null&&a.optBoolean("pinned",false))order.add(i);}for(int i=0;i<addresses.length();i++){JSONObject a=addresses.optJSONObject(i);if(a!=null&&!a.optBoolean("pinned",false))order.add(i);}return order;}
 private void placeCarousel(){
  LinearLayout heading=row();weighted(heading,text("Мої адреси",15,TEXT,true),0);
  TextView manage=text("Усі ›",13,AMBER,true);manage.setPadding(dp(12),dp(5),0,dp(5));manage.setOnClickListener(v->manageAddresses());heading.addView(manage,new LinearLayout.LayoutParams(-2,-2));add(root,heading,6);
  HorizontalScrollView sc=new HorizontalScrollView(this);placesScroll=sc;sc.setHorizontalScrollBarEnabled(false);sc.setClipToPadding(false);LinearLayout cards=row();sc.addView(cards,new FrameLayout.LayoutParams(-2,-2));final View[] active={null};
  for(int i:placeOrder()){
   final int n=i;JSONObject a=addresses.optJSONObject(i);if(a==null)continue;boolean chosen=i==selected;
   FrameLayout card=new FrameLayout(this);card.setBackground(placeBackground(chosen));
   LinearLayout content=row();content.setPadding(dp(9),dp(8),dp(a.optBoolean("pinned",false)?21:9),dp(8));
   fixed(content,new Glyph(this,theme,placeIcon(a),placeColor(a)),25,25,0);
   LinearLayout labels=column();
   TextView title=text(compactPlaceName(a),14,TEXT,true);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);add(labels,title,0);
   TextView sub=text(compactPlaceDetail(a),11,DIM,false);sub.setMaxLines(2);sub.setEllipsize(android.text.TextUtils.TruncateAt.END);add(labels,sub,2);
   weighted(content,labels,7);card.addView(content,new FrameLayout.LayoutParams(-1,-1));
   if(a.optBoolean("pinned",false)){
    Glyph pin=new Glyph(this,theme,"pushpin",AMBER);FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(dp(15),dp(15),Gravity.TOP|Gravity.RIGHT);pp.topMargin=dp(6);pp.rightMargin=dp(6);card.addView(pin,pp);
   }
   card.setContentDescription(placeName(a)+", "+placeDetail(a)+(a.optBoolean("pinned",false)?", основне":"")+(chosen?", обрано":""));
   card.setOnClickListener(v->{if(n!=selected)selectAddress(n);});card.setOnLongClickListener(v->{placeActions(n);return true;});
   fixed(cards,card,getResources().getConfiguration().screenWidthDp>=600?180:156,66,cards.getChildCount()==0?0:7);if(chosen)active[0]=card;
  }
  LinearLayout plus=column();plus.setGravity(Gravity.CENTER);plus.setBackground(placeBackground(false));centerAdd(plus,new Glyph(this,theme,"plus",AMBER),23,23,0);TextView label=text("Додати",11,AMBER,true);label.setGravity(Gravity.CENTER);centerAdd(plus,label,-1,-2,2);plus.setOnClickListener(v->addLocation());fixed(cards,plus,62,66,7);
  add(root,sc,4);final int offset=placesOffset;final boolean reveal=revealPlace;revealPlace=false;sc.post(()->{if(placesScroll!=sc)return;int x=offset;if(reveal&&active[0]!=null){if(active[0].getLeft()<x)x=active[0].getLeft();else if(active[0].getRight()>x+sc.getWidth())x=active[0].getRight()-sc.getWidth();}sc.scrollTo(Math.max(0,x),0);});
 }
 private void removeAddress(int i){JSONObject a=addresses.optJSONObject(i);if(a==null)return;final Dialog[] d=new Dialog[1];d[0]=sheet("Видалити адресу?",a.optString("address"),l->{add(l,sheetButton("Видалити",false,()->{d[0].dismiss();addresses.remove(i);if(addresses.length()==0){selected=-1;group="";persist();render();}else selectAddress(i==selected?Math.min(i,addresses.length()-1):Math.max(0,selected-(i<selected?1:0)));}),14);add(l,sheetButton("Скасувати",false,()->d[0].dismiss()),8);});}
 private void saveLocation(String label,String g,boolean groupOnly,String city,String street,String house,JSONObject response){
  try{JSONArray lookupPath=pendingLookupPath;pendingLookupPath=null;if(recheckIndex>=0){int target=recheckIndex;recheckIndex=-1;JSONObject existing=addresses.optJSONObject(target);if(existing!=null&&lookupRegion.equals(existing.optString("region"))&&!groupOnly&&lookupPath!=null){confirmRecheck(target,existing,label,g,lookupPath);return;}}for(int i=0;i<addresses.length();i++){JSONObject old=addresses.optJSONObject(i);if(old!=null&&label.equals(old.optString("address"))&&g.equals(old.optString("group"))&&lookupRegion.equals(old.optString("region","kyiv-region"))){selectAddress(i);return;}}
   JSONObject added=new JSONObject().put("address",label).put("group",g).put("groupOnly",groupOnly).put("region",lookupRegion).put("city",city).put("street",street).put("house",house);if(!groupOnly&&lookupPath!=null)added.put("lookupPath",lookupPath).put("addressChecked",System.currentTimeMillis());applyNewAddressDefaults(added);if(addresses.length()==0)added.put("pinned",true);addresses.put(added);
   revealPlace=true;selectAddress(addresses.length()-1);pendingOnboarding=addresses.length()-1;editPlace(addresses.length()-1);refreshOverview(false);if(fetched==0)refresh(false,false);
  }catch(JSONException ignored){}
 }
 private void lookupError(String detail,Runnable retry){final Dialog[] d=new Dialog[1];d[0]=sheet("Не вдалося знайти адресу",detail,l->{add(l,sheetButton("Спробувати ще раз",true,()->{d[0].dismiss();retry.run();}),14);add(l,sheetButton("Перевірити на сайті ДТЕК",false,()->openLink(site(lookupRegion))),8);add(l,sheetButton("Обрати підчергу вручну",false,()->{d[0].dismiss();choose();}),8);});}
 private interface Lookup{JSONObject run()throws Exception;}
 private void loadAddress(String title,Lookup task,java.util.function.Consumer<JSONObject> done,Runnable retry){
  Dialog d=sheet(title,"Отримуємо дані з джерела",l->{ProgressBar progress=new ProgressBar(this);progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(AMBER));centerAdd(l,progress,38,38,20);add(l,text("Потрібне підключення до інтернету",13,DIM,false),12);});
  addressExecutor.execute(()->{try{JSONObject value=task.run();runOnUiThread(()->{if(!isDestroyed()&&d.isShowing()){d.dismiss();done.accept(value);}});}catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&d.isShowing()){d.dismiss();lookupError("Джерело не відповідає або не підтримує цей запит. Перевір інтернет і спробуй ще раз.",retry);}});}});
 }
 private void addAddress(){pendingLookupPath=null;String base=LAMPO_API;if(!base.isEmpty()){serverAddress(new JSONArray(),new ArrayList<>());return;}if(lookupRegion.equals("kyiv-region")){sheet("Пошук за адресою","Довідник ДТЕК Київської області зараз закритий для автоматичних запитів. Обери свою підчергу або перевір адресу на офіційному сайті.",l->{add(l,sheetButton("Обрати підчергу",true,this::choose),12);add(l,sheetButton("Сайт оператора ↗",false,()->openLink(site(lookupRegion))),8);});return;}if(regionIndex(lookupRegion)>=4){sheet("Пошук за адресою","Для цього оператора потрібен сервер адресного пошуку. Можна обрати підчергу вручну.",l->{add(l,sheetButton("Обрати підчергу",true,this::choose),12);add(l,sheetButton("Сервер кешу",false,this::cacheSettings),8);});return;}legacyAddress();}
 private int recheckIndex=-1;
 private JSONArray pendingLookupPath;
 private void serverAddress(JSONArray path,List<String> labels){String id=lookupRegion,base=LAMPO_API;String url=base+"/address?region="+id+"&path="+encodeSafe(path.toString());loadAddress("Пошук адреси",()->new JSONObject(download(url,256*1024)),res->{if(res.has("error")){lookupError(res.optString("error"),()->serverAddress(path,labels));return;}if(res.has("groups")){List<String> groups=arrayStrings(res.optJSONArray("groups"));if(groups.isEmpty()){lookupError("Підчергу для цієї адреси не знайдено.",()->serverAddress(path,labels));return;}String label=String.join(", ",labels);pendingLookupPath=path;if(groups.size()==1)confirmLocation(label,"GPV"+groups.get(0),"","","",null);else pick("Обери підчергу",label,groups,false,g->confirmLocation(label,"GPV"+g,"","","",null));return;}String prompt=res.optString("prompt","Пошук");final Dialog[] dialog=new Dialog[1];dialog[0]=sheet(prompt,regionName(id),l->{EditText field=new EditText(this);field.setSingleLine(true);field.setHint(res.optString("example","Пошук"));field.setTextColor(fg(TEXT));field.setHintTextColor(DIM);field.setBackground(shape(0xff303137,13));field.setPadding(dp(12),dp(12),dp(12),dp(12));add(l,field,12);add(l,sheetButton("Знайти",true,()->{String q=field.getText().toString().trim();if(q.isEmpty()&&!res.optBoolean("browse")){field.setError("Введи назву або номер");return;}dialog[0].dismiss();serverOptions(path,labels,q,prompt);}),10);if(res.optBoolean("browse"))add(l,sheetButton("Показати список",false,()->{dialog[0].dismiss();serverOptions(path,labels,"",prompt);}),8);});},()->serverAddress(path,labels));}
 private String encodeSafe(String s){try{return URLEncoder.encode(s,"UTF-8");}catch(Exception e){throw new IllegalArgumentException(e);}}
 private void serverOptions(JSONArray path,List<String> labels,String query,String prompt){String url=LAMPO_API+"/address?region="+lookupRegion+"&path="+encodeSafe(path.toString())+"&q="+encodeSafe(query);loadAddress(prompt,()->new JSONObject(download(url,256*1024)),res->{if(res.has("error")){lookupError(res.optString("error"),()->serverOptions(path,labels,query,prompt));return;}JSONArray options=res.optJSONArray("options");if(options==null||options.length()==0){lookupError("Нічого не знайдено. Спробуй інший запит.",()->serverAddress(path,labels));return;}LinkedHashMap<String,String> map=new LinkedHashMap<>();for(int k=0;k<options.length();k++){JSONObject item=options.optJSONObject(k);if(item==null)continue;String title=item.optString("label"),key=item.optString("id");if(!title.isEmpty()&&!key.isEmpty())map.put(title,key);}pick(prompt,query,new ArrayList<>(map.keySet()),true,title->{try{JSONArray next=new JSONArray(path.toString());next.put(map.get(title));List<String> nextLabels=new ArrayList<>(labels);if(res.optBoolean("inLabel",true))nextLabels.add(title);serverAddress(next,nextLabels);}catch(Exception ignored){};});},()->serverAddress(path,labels));}
 private void legacyAddress(){loadAddress("Пошук адреси",()->{if(streetIndex==null||!lookupRegion.equals(streetRegion)){JSONObject result=addressPost("method=getStreets");JSONObject streets=result.optJSONObject("streets");if(streets==null||streets.length()==0)throw new IOException("No streets");streetIndex=streets;streetRegion=lookupRegion;}return streetIndex;},index->pick("Населений пункт","Оберіть населений пункт зі списку ДТЕК",keys(index),true,city->{Object v=index.opt(city);List<String> streets=v instanceof JSONArray?arrayStrings((JSONArray)v):v instanceof JSONObject?keys((JSONObject)v):Collections.emptyList();pick("Вулиця",city,streets,true,street->loadHouses(city,street));}),this::addAddress);}
 private void loadHouses(String city,String street){loadAddress("Пошук будинків",()->addressPost("method=getHomeNum&data%5B0%5D%5Bname%5D=city&data%5B0%5D%5Bvalue%5D="+enc(city)+"&data%5B1%5D%5Bname%5D=street&data%5B1%5D%5Bvalue%5D="+enc(street)+"&data%5B2%5D%5Bname%5D=updateFact&data%5B2%5D%5Bvalue%5D="+enc("01.01.2000 00:00")),result->{JSONObject houses=result.optJSONObject("data");if(houses==null||houses.length()==0){lookupError("ДТЕК не повернув список будинків для цієї вулиці.",()->loadHouses(city,street));return;}pick("Номер будинку",city+", "+street,keys(houses),true,house->confirmHouse(city,street,house,houses.optJSONObject(house),result));},()->loadHouses(city,street));}
 private void confirmHouse(String city,String street,String house,JSONObject entry,JSONObject result){LinkedHashSet<String> found=new LinkedHashSet<>();if(entry!=null){Object reasons=entry.opt("sub_type_reason");if(reasons!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("GPV[0-9]+\\.[0-9]+").matcher(reasons.toString());while(m.find())found.add(m.group());}}
  if(found.isEmpty()){lookupError("Для цього будинку ДТЕК не вказав підчергу. Перевір адресу на офіційному сайті.",()->loadHouses(city,street));return;}
  String label=city+", "+street+", "+house;if(found.size()>1){pick("Кілька підчерг","ДТЕК вказав кілька підчерг для будинку. Обери свою.",new ArrayList<>(found),false,g->confirmLocation(label,g,city,street,house,result));}else confirmLocation(label,found.iterator().next(),city,street,house,result);
 }
 private void confirmLocation(String label,String g,String city,String street,String house,JSONObject result){final Dialog[] d=new Dialog[1];d[0]=sheet("Підтвердити адресу",label,l->{LinearLayout card=row();card.setBackground(shape(0xff22362e,15));card.setPadding(dp(14),dp(14),dp(14),dp(14));fixed(card,new Glyph(this,theme,"zap",GREEN),34,34,0);LinearLayout labels=column();add(labels,text("Підчерга "+g.replace("GPV",""),22,GREEN,true),0);add(labels,text("Знайдено у довіднику оператора",13,DIM,false),4);weighted(card,labels,12);add(l,card,16);add(l,sheetButton("Зберегти адресу",true,()->{d[0].dismiss();saveLocation(label,g,false,city,street,house,result);}),14);});}
 private String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
 private String pageToken(String html){java.util.regex.Matcher tags=java.util.regex.Pattern.compile("<meta\\b[^>]*>",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(html);while(tags.find()){String tag=tags.group();if(!java.util.regex.Pattern.compile("name\\s*=\\s*['\"]csrf-token['\"]",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(tag).find())continue;java.util.regex.Matcher value=java.util.regex.Pattern.compile("content\\s*=\\s*['\"]([^'\"]+)['\"]",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(tag);if(value.find())return value.group(1);}return "";}
 private String addressHttp(String url,String form,int cap)throws Exception{URI uri=URI.create(url);HttpURLConnection c=(HttpURLConnection)uri.toURL().openConnection();c.setConnectTimeout(8000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","Lampa-Android/0.3");c.setRequestProperty("Accept-Language","uk");c.setRequestProperty("Accept-Encoding","gzip");for(Map.Entry<String,List<String>> h:addressCookies.get(uri,Collections.emptyMap()).entrySet())for(String v:h.getValue())c.addRequestProperty(h.getKey(),v);try{if(form!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");c.setRequestProperty("Accept","application/json");c.setRequestProperty("X-Requested-With","XMLHttpRequest");c.setRequestProperty("Origin",URI.create(site(lookupRegion)).getScheme()+"://"+URI.create(site(lookupRegion)).getHost());c.setRequestProperty("Referer",site(lookupRegion));if(!csrf.isEmpty())c.setRequestProperty("X-CSRF-Token",csrf);byte[] b=form.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);try(OutputStream out=c.getOutputStream()){out.write(b);}}int code=c.getResponseCode();addressCookies.put(uri,c.getHeaderFields());if(code!=200)throw new IOException("HTTP "+code);try(InputStream raw=c.getInputStream();InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>cap)throw new IOException("Response too large");out.write(b,0,n);}return out.toString("UTF-8");}}finally{c.disconnect();}}
 private String csrfRegion="";
 private JSONObject addressPost(String form)throws Exception{if(csrf.isEmpty()||!lookupRegion.equals(csrfRegion)){csrf=pageToken(addressHttp(site(lookupRegion),null,3*1024*1024));csrfRegion=lookupRegion;}try{JSONObject r=new JSONObject(addressHttp(ajax(lookupRegion),form,8*1024*1024));if(!r.optBoolean("result",false))throw new IOException("DTEK returned no result");return r;}catch(Exception e){csrf="";throw e;}}
 private JSONObject fact(){return data==null?null:data.optJSONObject("fact");}
 private int[] slots(LocalDate day){return ScheduleData.slots(data,group,day);}
 private int color(int s){return s==Schedule.ON?GREEN:s==Schedule.OFF?RED:s==Schedule.MAYBE?AMBER:DIM;}
 private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 private void weighted(LinearLayout l,View v,int gap){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.leftMargin=dp(gap);l.addView(v,p);}
 private void fixed(LinearLayout l,View v,int w,int h,int gap){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(w),dp(h));p.leftMargin=dp(gap);l.addView(v,p);}
 private void centerAdd(LinearLayout l,View v,int w,int h,int gap){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.topMargin=dp(gap);p.gravity=Gravity.CENTER_HORIZONTAL;l.addView(v,p);}
 private GradientDrawable gradient(int a,int b,int radius){if(theme.glass())return theme.gloss(a,b,radius);GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{surface(a),surface(b)});d.setCornerRadius(dp(radius));return d;}
 private int tint(int s){return s==Schedule.ON?0xff1b3629:s==Schedule.OFF?0xff42252b:s==Schedule.MAYBE?0xff3c3322:0xff292b32;}
 private String shortState(int s){return s==Schedule.ON?"Є":s==Schedule.OFF?"Немає":s==Schedule.MAYBE?"Можливо":"Невідомо";}
 private String range(int start,int end){if(start>=48)return Schedule.time(start-48)+"–"+Schedule.time(end-48)+" (завтра)";return Schedule.time(start)+"–"+(end<=48?Schedule.time(end):Schedule.time(end-48)+" (завтра)");}
 private String until(int end){return end==48?"00:00":Schedule.time(end%48)+(end>48?" завтра":"");}
 private void openLink(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception ignored){}}
 private void about(){sheet("Про застосунок","ЛампоСвіт · "+versionDisplay125(),l->{add(l,text("Розробник: mufi4ek",16,TEXT,true),12);add(l,text("Неофіційні графіки операторів. Фактична наявність світла може відрізнятися. Адреси зберігаються локально; пошукові запити передаються джерелу або налаштованому серверу.",14,DIM,false),8);add(l,text("Джерело: "+(source.isEmpty()?"ще не завантажено":source),13,DIM,false),8);Toggle snow=alertSwitch("Зимове оформлення",prefs.getBoolean("snow",true));snow.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("snow",on).apply();renderAfterToggle();});add(l,snow,12);add(l,sheetButton("GitHub ↗",false,()->openLink("https://github.com/mufi4ek/lampo")),12);add(l,sheetButton("ДТЕК · outage-data-ua ↗",false,()->openLink("https://github.com/uapowerguardkit/outage-data-ua")),8);add(l,sheetButton("Обленерго · OE_OUTAGE_DATA ↗",false,()->openLink("https://github.com/yaroslav2901/OE_OUTAGE_DATA")),8);add(l,sheetButton("Повідомити про помилку ↗",false,()->openLink("https://t.me/lamposvit?direct")),8);add(l,sheetButton("Вінницяобленерго · джерело ↗",false,()->openLink("https://github.com/vn-progr/gpv-voe-vinnytsia")),8);add(l,sheetButton("ЦЕК · джерело ↗",false,()->openLink("https://github.com/szheliab/DNIPRO_CEK_PARSER")),8);add(l,sheetButton("Чернівці · svitlyachok-data ↗",false,()->openLink("https://github.com/ABovsh/svitlyachok-data")),8);add(l,sheetButton("Офіційний сайт ДТЕК ↗",false,this::openOfficial),8);add(l,sheetButton("Ukraine Energy Monitor ↗",false,()->openLink("https://github.com/fastiuk/ukraine-energy-monitor")),8);add(l,sheetButton("Сервер кешу",false,this::cacheSettings),8);});}
 private String versionName(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "";}}
 private String versionDisplay125(){try{android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);long build=Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;return info.versionName+" (build "+build+")";}catch(Exception e){return versionName();}}
 private void cacheSettings(){final Dialog[] d=new Dialog[1];d[0]=sheet("Доступ до Lampo API","Ключ тестового доступу видає розробник. Він передається лише на api.lampo.pp.ua через HTTPS.",l->{
  EditText token=new EditText(this);token.setSingleLine(true);token.setTextColor(fg(TEXT));token.setHintTextColor(DIM);token.setHint("Ключ доступу");token.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);token.setText(prefs.getString("apiToken",""));add(l,token,12);
  TextView status=text("Зміни зберігаються автоматично після перевірки формату",12,DIM,false);add(l,status,8);watchText(token,()->{String value=token.getText().toString().trim();if(!value.isEmpty()&&!value.matches("[A-Za-z0-9_-]{32,128}")){status.setText("Некоректний ключ · попередній збережено");return;}prefs.edit().putString("apiToken",value).putString("cacheBase",LAMPO_API).apply();status.setText("Збережено");handler.removeCallbacks(apiPreferenceRefresh);handler.postDelayed(apiPreferenceRefresh,600);});
 });}
 private boolean tomorrowExpanded=false,todayExpanded=true;
 private String tomorrowKey="",todayKey="";
 private TextView liveCountdown,liveIntervalClock,livePublication,liveVerified,liveReload;
 private String lastVisualKey="";
 private int[] tabOffsets=new int[4];
 private void todaySchedule(LocalDate day,int[] values,int current){dailyCard(day,values,true,Reliability.freshness(data,region,fetched,System.currentTimeMillis()));}
 private void tomorrowSchedule(LocalDate day,int[] values,String freshness){if(ScheduleWindow.hasData(values))dailyCard(day,values,false,freshness);}
 private void dailyCard(LocalDate date,int[] values,boolean today,String freshness){
  String key=region+"|"+group+"|"+date;
  if(today&&!key.equals(todayKey)){todayKey=key;todayExpanded=true;}else if(!today&&!key.equals(tomorrowKey)){tomorrowKey=key;tomorrowExpanded="detail".equals(homeMode());}
  boolean expanded=today||tomorrowExpanded;
  LinearLayout card=panel();card.setPadding(dp(14),dp(12),dp(14),dp(12));
  LinearLayout heading=row();LinearLayout titles=column();add(titles,text(today?"Графік на сьогодні":"Завтра",19,TEXT,true),0);add(titles,text(date.format(DateTimeFormatter.ofPattern("d MMMM",new Locale("uk","UA"))),12,DIM,false),2);weighted(heading,titles,0);
  if(today){liveReload=text(busy&&showRefreshProgress?"Оновлення…":"Оновити ↻",13,AMBER,true);liveReload.setGravity(Gravity.CENTER);liveReload.setMinHeight(dp(48));liveReload.setMinWidth(dp(100));liveReload.setPadding(dp(6),0,0,0);liveReload.setOnClickListener(v->refresh(true,false));heading.addView(liveReload,new LinearLayout.LayoutParams(-2,-2));}
  else if(!"current".equals(freshness))heading.addView(text("Збережений",11,AMBER,false));
  add(card,heading,0);
  if(Reliability.suspended(data))add(card,text("Оператор призупинив графіки · лише планові дані",12,AMBER,true),5);else if(Reliability.unverified131(this,freshness)&&ScheduleWindow.hasData(values)){TextView mark=text("! Не оновлено",11,AMBER,false);add(card,mark,4);}
  if(!ScheduleWindow.hasData(values)){add(card,text("Графік недоступний",14,DIM,false),9);add(root,card,12);return;}
  int on=ScheduleWindow.count(values,Schedule.ON),off=ScheduleWindow.count(values,Schedule.OFF),maybe=ScheduleWindow.count(values,Schedule.MAYBE),unknown=ScheduleWindow.count(values,Schedule.UNKNOWN);
  LinearLayout totals=row();weighted(totals,scheduleTotal("Зі світлом",on,Schedule.ON),0);weighted(totals,scheduleTotal("Без світла",off,Schedule.OFF),8);
  if(maybe+unknown>0){} // summary below timeline
  TextView extraSummary=text((maybe>0?"Можливе: "+hoursLabel(maybe):"")+(maybe>0&&unknown>0?" · ":"")+(unknown>0?"Невідомо: "+hoursLabel(unknown):""),12,DIM,false);
  int[] previous=HistoryStore.previous(this,region,group,date,values);boolean hasChange=false;for(int p:previous)if(p!=Schedule.UNKNOWN){hasChange=true;break;}
  if(hasChange)add(card,text("Змінені інтервали позначено рамкою",12,AMBER,true),8);
  IntervalTimeline timeline=new IntervalTimeline(this,theme);
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int at=now.getHour()*2+now.getMinute()/30;
  for(int k=0;k<48;){int end=k+1;while(end<48&&values[end]==values[k]&&previous[end]==previous[k])end++;int state=values[k];boolean changed=previous[k]!=Schedule.UNKNOWN,active=today&&"current".equals(freshness)&&at>=k&&at<end;
   LinearLayout item=column();item.setPadding(dp(10),dp(9),dp(10),dp(9));item.setMinimumHeight(dp(48));GradientDrawable bg=shape(tint(state),11);if(changed)bg.setStroke(dp(1),accent());if(active)bg.setStroke(dp(2),accent());item.setBackground(bg);item.setTag(state);
   LinearLayout band=row();fixed(band,new Glyph(this,theme,state==Schedule.ON?"zap":state==Schedule.OFF?"zap-off":"info",color(state)),20,24,0);TextView title=text(state==Schedule.ON?"Є":state==Schedule.OFF?"Немає":shortState(state),14,TEXT,true);weighted(band,title,6);TextView times=text(Schedule.time(k)+"–"+Schedule.time(end),14,DIM,false);times.setGravity(Gravity.END);band.addView(times,new LinearLayout.LayoutParams(-2,-2));add(item,band,0);
   if(changed)add(item,text("Було: "+shortState(previous[k])+" → "+shortState(state),12,AMBER,false),4);
   timeline.addInterval(item);k=end;
  }
  // Keep the old interval list as the main view. Only the detail button changes visibility.
  if(!today){
   LinearLayout detail=row();detail.setMinimumHeight(dp(48));detail.setPadding(dp(8),dp(4),dp(8),dp(4));weighted(detail,text(expanded?"Згорнути інтервали":"Показати інтервали",13,DIM,true),0);
   TextView label=(TextView)detail.getChildAt(0);TextView arrow=text(expanded?"⌃":"⌄",20,AMBER,true);arrow.setGravity(Gravity.CENTER);fixed(detail,arrow,26,30,4);detail.setFocusable(true);detail.setContentDescription(expanded?"Згорнути інтервали":"Показати інтервали");
   detail.setOnClickListener(v->{boolean show=timeline.getVisibility()!=View.VISIBLE;Motion.expand(root);if(today)todayExpanded=show;else tomorrowExpanded=show;timeline.setVisibility(show?View.VISIBLE:View.GONE);label.setText(show?"Згорнути інтервали":"Показати інтервали");detail.setContentDescription(label.getText());if(Motion.enabled(this)){arrow.animate().cancel();arrow.animate().rotation(show?180:0).setDuration(170).start();}else arrow.setRotation(0);arrow.setText("⌄");});
   arrow.setText("⌄");arrow.setRotation(expanded?180:0);add(card,detail,6);
  }else expanded=true;
  timeline.setVisibility(expanded?View.VISIBLE:View.GONE);add(card,timeline,6);add(card,totals,10);if(maybe+unknown>0)add(card,extraSummary,6);add(root,card,12);
 }
 private int scheduleInk(int state){return theme.scheduleInk(state);}
 private LinearLayout scheduleTotal(String label,int halves,int state){LinearLayout tile=column();tile.setPadding(dp(10),dp(8),dp(10),dp(8));tile.setBackground(shape(tint(state),12));add(tile,text(label,11,DIM,false),0);add(tile,text(hoursLabel(halves),17,color(state),true),3);return tile;}
 private String hoursLabel(int halves){int hours=halves/2;return halves==0?"0 год":(hours>0?hours+" год":"")+(halves%2==1?(hours>0?" ":"")+"30 хв":"");}
 private LinearLayout mini(String icon,String title,String subtitle,int state){LinearLayout l=row();l.setPadding(dp(10),dp(12),dp(10),dp(12));l.setMinimumHeight(dp(84));l.setBackground(shape(tint(state),18));fixed(l,new Glyph(this,theme,icon,color(state)),29,29,0);LinearLayout t=column();add(t,text(title,17,TEXT,true),0);if(!subtitle.isEmpty())add(t,text(subtitle,13,DIM,false),4);weighted(l,t,8);return l;}
 private TextView meta(String kind,String value,int gap){LinearLayout r=row();fixed(r,new Glyph(this,theme,kind,DIM),19,19,0);TextView t=text(value,12,DIM,false);weighted(r,t,9);add(root,r,gap);return t;}
 private int tab=0; private long lastUsage=0;
 private class PullScroll extends ScrollView{
  float startX,startY;boolean top,pulling;
  PullScroll(){super(MainActivity.this);}
  @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e){int action=e.getActionMasked();if(action==android.view.MotionEvent.ACTION_DOWN){startX=e.getX();startY=e.getY();top=getScrollY()==0;pulling=false;}else if(action==android.view.MotionEvent.ACTION_MOVE&&tab==0&&!group.isEmpty()&&top&&e.getY()-startY>dp(64)&&Math.abs(e.getX()-startX)<dp(45)){pulling=true;return true;}return super.onInterceptTouchEvent(e);}
  @Override public boolean onTouchEvent(android.view.MotionEvent e){if(pulling){int action=e.getActionMasked();if(action==android.view.MotionEvent.ACTION_MOVE&&root!=null&&Motion.enabled(MainActivity.this)){root.setTranslationY(Math.min(dp(18),Math.max(0,(e.getY()-startY-dp(64))*.20f)));}else if(action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL){pulling=false;if(root!=null){root.animate().cancel();root.animate().translationY(0).setDuration(Motion.enabled(MainActivity.this)?160:0).start();}if(action==android.view.MotionEvent.ACTION_UP&&e.getY()-startY>dp(72))refresh(true,false);}return true;}return super.onTouchEvent(e);}
 }
 private FrameLayout pageFrame,pageHost111,navTrack111;private View navIndicator111;private ScrollView outgoing111;private int slideDirection111,navActive111=-1,overviewOffset114;private LinearLayout shellFrame,navFrame;private ProgressBar progressStrip;private final LinearLayout[] navItems=new LinearLayout[3];private final Glyph[] navIcons=new Glyph[3];private final TextView[] navLabels=new TextView[3];private int renderedTab=-1,renderedAddress=-2;private String navAppearance="";
 private String visualKey(){if(overview())return overviewKey();if(group.isEmpty())return "empty";ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);LocalDate date=now.toLocalDate();int[] a=slots(date),b=slots(date.plusDays(1));int at=now.getHour()*2+now.getMinute()/30;String fresh=Reliability.freshness(data,region,fetched,System.currentTimeMillis());int[] previous=HistoryStore.previous(this,region,group,date,a),nextPrevious=HistoryStore.previous(this,region,group,date.plusDays(1),b);int active="current".equals(fresh)?a[at]:Schedule.UNKNOWN,begin=at,end=at+1;while(begin>0&&a[begin-1]==active&&previous[begin-1]==previous[at])begin--;while(end<48&&a[end]==active&&previous[end]==previous[at])end++;JSONObject attention=data==null?null:data.optJSONObject("attention"),st=data==null?null:data.optJSONObject("lastUpdateStatus");return region+"|"+group+"|"+selected+"|"+date+"|"+at+"|"+Reliability.validatedInternet127(this)+"|"+fresh+"|"+Arrays.toString(a)+"|"+Arrays.toString(b)+"|"+Arrays.toString(previous)+"|"+Arrays.toString(nextPrevious)+"|"+active+"|"+("current".equals(fresh)?begin+":"+end:"")+"|"+(attention==null?"":attention.optString("text"))+"|"+(st==null?"":st.optString("status"))+"|"+message;}
 private void setTextIfDifferent(TextView v,String value){if(v!=null&&!value.contentEquals(v.getText())){v.setText(value);if(v==weatherChip150||v==sunText150||v==liveWindow125)Motion.refresh(v);}}
 private void updateMetadata(){JSONObject f=fact();String updated=f==null?"":f.optString("update","");setTextIfDifferent(livePublication,("observed".equals(data==null?"":data.optString("publicationKind"))?"Зафіксовано застосунком: ":"Оператор оновив: ")+(updated.isEmpty()?"невідомо":updated));setTextIfDifferent(liveVerified,"Остання успішна перевірка: "+(fetched==0?"ще немає даних":Instant.ofEpochMilli(fetched).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))));setTextIfDifferent(liveReload,busy&&showRefreshProgress?"Оновлення…":"Оновити ↻");if(progressStrip!=null){progressStrip.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent()));progressStrip.setVisibility(busy&&showRefreshProgress&&foreground&&tab==0?View.VISIBLE:View.GONE);}}
 private void updateLive(){if(root==null||tab!=0||outgoing111!=null)return;updateWeather150();if(overview()){if(!visualKey().equals(lastVisualKey))render();return;}if(group.isEmpty())return;if(!visualKey().equals(lastVisualKey)){render();return;}ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int at=now.getHour()*2+now.getMinute()/30;
  if(liveIntervalClock!=null){String value="Зараз · "+now.format(DateTimeFormatter.ofPattern("HH:mm"));if(!value.contentEquals(liveIntervalClock.getText()))liveIntervalClock.setText(value);}
  if(liveCountdown!=null){ScheduleWindow w=new ScheduleWindow(slots(now.toLocalDate()),slots(now.toLocalDate().plusDays(1)),at);long target=w.target(now);if(target>0){String value=(w.state==Schedule.ON?"До вимкнення: ":"До увімкнення: ")+ScheduleWindow.duration(target-System.currentTimeMillis());if(!value.contentEquals(liveCountdown.getText()))liveCountdown.setText(value);}}
  updatePlanning125();updateMetadata();if(!reportCardKey.isEmpty()&&visibleBlock("community")&&!simpleHome()){updateReportCard(reportCardKey);loadReports(region,group,"read",false);}
 }
 private void refreshHome(){if(tab!=0||outgoing111!=null)return;if(root==null||!visualKey().equals(lastVisualKey))render();else updateLive();}
 private int navIndex111(int page){return page==0?0:page==3?1:2;}
 private ScrollView newScroll111(){ScrollView v=new PullScroll();v.setFillViewport(true);v.setVerticalScrollBarEnabled(false);v.setBackgroundColor(theme.translucent()?android.graphics.Color.TRANSPARENT:surface(BG));return v;}
 private final Runnable slideWatchdog132=()->{if(outgoing111!=null){clearSlide111();if(foreground&&tab==0)refreshHome();}};
 private void clearSlide111(){
  handler.removeCallbacks(slideWatchdog132);slideDirection111=0;
  if(scroll!=null){scroll.animate().cancel();scroll.setTranslationX(0);scroll.setAlpha(1);}
  if(outgoing111!=null){ScrollView old=outgoing111;outgoing111=null;old.animate().cancel();if(old.getParent()==pageHost111)pageHost111.removeView(old);}
 }
 private void prepareSlide111(int direction){
  clearSlide111();if(direction==0||!Motion.enabled(this)||pageHost111==null||pageHost111.getWidth()==0)return;
  outgoing111=scroll;outgoing111.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  scroll=newScroll111();slideDirection111=direction;scroll.setTranslationX(direction*pageHost111.getWidth());pageHost111.addView(scroll,new FrameLayout.LayoutParams(-1,-1));handler.postDelayed(slideWatchdog132,1000);
 }
 private void playSlide111(){
  if(slideDirection111==0||outgoing111==null)return;int direction=slideDirection111;slideDirection111=0;final ScrollView old=outgoing111,current=scroll;
  if(!Motion.enabled(this)){clearSlide111();return;}handler.removeCallbacks(slideWatchdog132);handler.postDelayed(slideWatchdog132,1000);float distance=pageHost111.getWidth();android.view.animation.Interpolator curve=Motion.navigationCurve();
  old.animate().translationX(-direction*distance).setDuration(330).setInterpolator(curve).start();
  current.animate().translationX(0).setDuration(330).setInterpolator(curve).withEndAction(()->{if(outgoing111==old&&scroll==current){handler.removeCallbacks(slideWatchdog132);outgoing111=null;current.setTranslationX(0);current.setAlpha(1);old.animate().cancel();if(old.getParent()==pageHost111)pageHost111.removeView(old);if(tab==0&&foreground)current.post(()->{if(scroll==current&&outgoing111==null&&foreground)refreshHome();});}}).start();
 }
 private void createShell(){
  pageFrame=new FrameLayout(this);shellFrame=column();shellFrame.setBackgroundColor(surface(BG));
  pageHost111=new FrameLayout(this){@Override public boolean onInterceptTouchEvent(MotionEvent e){return outgoing111!=null||super.onInterceptTouchEvent(e);}@Override public boolean onTouchEvent(MotionEvent e){return outgoing111!=null||super.onTouchEvent(e);}};
  pageHost111.setClipChildren(true);scroll=newScroll111();pageHost111.addView(scroll,new FrameLayout.LayoutParams(-1,-1));shellFrame.addView(pageHost111,new LinearLayout.LayoutParams(-1,0,1));
  navTrack111=new FrameLayout(this);navIndicator111=new View(this);navIndicator111.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);navTrack111.addView(navIndicator111,new FrameLayout.LayoutParams(0,0));
  navFrame=row();navTrack111.addView(navFrame,new FrameLayout.LayoutParams(-1,-2));LinearLayout.LayoutParams navParams=new LinearLayout.LayoutParams(-1,-2);navParams.setMargins(dp(12),dp(4),dp(12),dp(5));shellFrame.addView(navTrack111,navParams);
  navFrame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)positionNav111(false);});
  pageFrame.addView(shellFrame,new FrameLayout.LayoutParams(-1,-1));progressStrip=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progressStrip.setIndeterminate(true);progressStrip.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent()));progressStrip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);progressStrip.setVisibility(View.GONE);pageFrame.addView(progressStrip,new FrameLayout.LayoutParams(-1,dp(3),Gravity.TOP));setContentView(pageFrame);
  shellFrame.setOnApplyWindowInsetsListener((v,in)->{shellFrame.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)progressStrip.getLayoutParams();if(params.topMargin!=in.getSystemWindowInsetTop()){params.topMargin=in.getSystemWindowInsetTop();progressStrip.setLayoutParams(params);}return in.consumeSystemWindowInsets();});shellFrame.requestApplyInsets();
 }
 private void positionNav111(boolean animate){
  if(navIndicator111==null||navActive111<0||navItems[navActive111]==null)return;LinearLayout item=navItems[navActive111];if(item.getWidth()==0||item.getHeight()==0)return;
  FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)navIndicator111.getLayoutParams();int width=item.getWidth()-dp(4),height=item.getHeight();if(params.width!=width||params.height!=height){params.width=width;params.height=height;navIndicator111.setLayoutParams(params);}
  float x=item.getLeft()+dp(2),y=item.getTop();navIndicator111.animate().cancel();navIndicator111.setTranslationY(y);
  if(animate&&Motion.enabled(this))navIndicator111.animate().translationX(x).setDuration(330).setInterpolator(Motion.navigationCurve()).start();else navIndicator111.setTranslationX(x);
 }
 private void updateNav(){String appearance=homeMode()+"|"+accent();boolean rebuild=navItems[0]==null;boolean styleChanged=!appearance.equals(navAppearance);navAppearance=appearance;int active=navIndex111(tab),previous=navActive111;navActive111=active;String[] tabs={"Головна","Календар","Налаштування"};
  navTrack111.setBackground(theme.shape(PANEL,24));navIndicator111.setBackground(shape(0xff393324,18));navFrame.setPadding(dp(8),dp(4),dp(8),dp(4));
  for(int k=0;k<3;k++){final int index=k;if(rebuild){LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setMinimumHeight(dp(54));item.setPadding(dp(4),dp(8),dp(4),dp(8));Glyph icon=new Glyph(this,theme,k==0?"home":k==1?"calendar":"settings",DIM);centerAdd(item,icon,27,27,0);TextView label=text(tabs[k],12,DIM,true);label.setVisibility(View.GONE);item.setOnClickListener(v->{int next=index==0?0:index==1?3:2;if(tab!=next||addressDetail){addressDetail=false;tab=next;render();refreshOverview(false);}});weighted(navFrame,item,0);navItems[k]=item;navIcons[k]=icon;navLabels[k]=label;}
   LinearLayout item=navItems[k];Glyph icon=navIcons[k];TextView label=navLabels[k];int ink=active==k?AMBER:DIM;icon.ink=ink;icon.invalidate();label.setTextColor(fg(ink));label.setTextSize(simpleHome()?14:12);item.setSelected(active==k);item.setContentDescription(tabs[k]+(active==k?", обрано":""));if(rebuild||styleChanged)Motion.press(item);
   icon.animate().cancel();if(previous>=0&&previous!=active&&Motion.enabled(this)&&(k==active||k==previous)){icon.animate().scaleX(k==active?1.10f:1f).scaleY(k==active?1.10f:1f).setDuration(260).setInterpolator(Motion.navigationCurve()).start();}else if(previous!=active||styleChanged){icon.setScaleX(k==active?1.10f:1f);icon.setScaleY(k==active?1.10f:1f);}
  }
  final boolean animate=previous>=0&&previous!=active&&!rebuild&&!styleChanged;if(animate)positionNav111(true);else navFrame.post(()->positionNav111(false));
 }
 private void syncSnow(){if(snowEnabled()){if(snowOverlay==null)snowOverlay=new Snow(this,theme,this::snowEnabled,()->foreground,snowEpoch);if(snowOverlay.getParent()==null)pageFrame.addView(snowOverlay,new FrameLayout.LayoutParams(-1,-1));snowOverlay.bringToFront();snowOverlay.invalidate();}else if(snowOverlay!=null&&snowOverlay.getParent()==pageFrame)pageFrame.removeView(snowOverlay);}
 private void launchBulb(){if(pageFrame==null||!Motion.enabled(this))return;FrameLayout overlay=new FrameLayout(this);overlay.setBackgroundColor(surface(BG));overlay.setClickable(true);overlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);ImageView bulb=new ImageView(this);bulb.setImageResource(R.drawable.ic_brand_bulb);bulb.setScaleType(ImageView.ScaleType.FIT_CENTER);FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(76),dp(76),Gravity.CENTER);overlay.addView(bulb,bp);pageFrame.addView(overlay,new FrameLayout.LayoutParams(-1,-1));bulb.setAlpha(0f);bulb.setScaleX(.76f);bulb.setScaleY(.76f);
  Runnable remove=()->{if(overlay.getParent()==pageFrame)pageFrame.removeView(overlay);};overlay.setOnClickListener(v->remove.run());bulb.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(210).setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).withEndAction(()->overlay.animate().alpha(0f).setStartDelay(100).setDuration(180).withEndAction(remove).start()).start();handler.postDelayed(remove,650);
 }
 private void finishRender(int old,boolean animated){if(tab==0)WeatherSync121.active(this,(weatherChip150!=null||sunText150!=null)?weatherCity150():"");final LinearLayout current=root;final ScrollView sc=scroll;Motion.wire(current);updateMetadata();current.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){public boolean onPreDraw(){android.view.ViewTreeObserver observer=current.getViewTreeObserver();if(observer.isAlive())observer.removeOnPreDrawListener(this);if(root==current&&scroll==sc){sc.scrollTo(0,old);if(slideDirection111!=0)playSlide111();else if(animated&&outgoing111==null)Motion.enter(current,dp(7));}return true;}});}
 private void render(){
  if(prefs==null||isFinishing())return;boolean newShell=pageFrame==null;boolean tabChanged=renderedTab!=tab;boolean addressChanged=renderedAddress!=selected&&tab==0;boolean overviewChanged=!newShell&&!tabChanged&&tab==0&&renderedOverview!=overview();if(overviewChanged&&renderedOverview&&scroll!=null)overviewOffset114=scroll.getScrollY();if(tabChanged&&renderedTab>=0&&scroll!=null)tabOffsets[renderedTab]=scroll.getScrollY();int old=scroll==null?0:overviewChanged?(overview()?overviewOffset114:0):tabChanged?tabOffsets[tab]:addressChanged?0:scroll.getScrollY();if(placesScroll!=null)placesOffset=placesScroll.getScrollX();placesScroll=null;
  locationLabel150=null;homeSun121=null;sunArc150=null;sunText150=null;liveWindow125=null;liveRemaining125=null;liveCountdown=null;liveIntervalClock=null;livePublication=null;liveVerified=null;liveReload=null;homeParts.clear();reportCardKey="";reportSummary=null;
  if(newShell)createShell();else if(tabChanged)prepareSlide111(Integer.signum(navIndex111(tab)-navIndex111(renderedTab)));else if(overviewChanged)prepareSlide111(overview()?-1:1);else if(addressChanged&&!overview())prepareSlide111(Integer.signum(selected-renderedAddress));applyGlassBackground();if(newShell||tabChanged||!navAppearance.equals(homeMode()+"|"+accent()))updateNav();renderedTab=tab;renderedAddress=selected;
  if(root!=null){android.transition.TransitionManager.endTransitions(root);root.animate().cancel();root.setAlpha(1);root.setTranslationY(0);}scroll.removeAllViews();root=column();int side=Math.max(dp(20),(getResources().getDisplayMetrics().widthPixels-dp(720))/2);root.setPadding(side,dp(14),side,dp(26));scroll.addView(root,new FrameLayout.LayoutParams(-1,-2));syncSnow();
  boolean animatePage=!newShell&&(tabChanged||addressChanged||overviewChanged);renderedOverview=overview();
  boolean narrowHeader125=getResources().getConfiguration().screenWidthDp<440||getResources().getConfiguration().fontScale>1.15f;
  LinearLayout header=row();LinearLayout brand=row();ImageView bulb=new ImageView(this);bulb.setImageResource(R.drawable.ic_brand_bulb);bulb.setScaleType(ImageView.ScaleType.FIT_CENTER);
  int brandSize=tab==0&&narrowHeader125?21:26;
  TextView word=text("Ламп",brandSize,TEXT,true),tail=text("Світ",brandSize,AMBER,true);word.setSingleLine(true);tail.setSingleLine(true);
  brand.addView(word,new LinearLayout.LayoutParams(-2,-2));fixed(brand,bulb,tab==0&&narrowHeader125?18:22,tab==0&&narrowHeader125?24:29,0);bulb.setTranslationY(dp(4));brand.addView(tail,new LinearLayout.LayoutParams(-2,-2));
  brand.setContentDescription("ЛампоСвіт");brand.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);weighted(header,brand,0);weatherChip150=null;
  if(tab==0){
   // Keep the add-address control at the far right, regardless of address count.
   headerAction(header,"battery","Калькулятор автономності",this::batteryCalculator150);
   if(selected>=0&&prefs.getBoolean("weather150",true))weatherHeader150(header);
   if(!narrowHeader125&&!overview()&&!group.isEmpty()&&selected>=0)headerAction(header,"bell","Сповіщення",()->notificationSettings(selected));
   headerAction(header,"plus","Додати адресу",this::addLocation);
  }
  header.setMinimumHeight(dp(48));add(root,header,0);if(snowEnabled()){Garland garland=new Garland(this,theme);root.addView(garland,new LinearLayout.LayoutParams(-1,dp(27)));}
  if(tab==1){statistics();finishRender(old,animatePage);return;}if(tab==2){settingsPage();finishRender(old,animatePage);return;}if(tab==3){calendarPage();finishRender(old,animatePage);return;}
   if(prefs.getBoolean("autoLocation150",false)){locationLabel150=text(locationStatus150,12,DIM,false);locationLabel150.setOnClickListener(v->locationSettings150());add(root,locationLabel150,5);}else if(prefs.getBoolean("autoSchedule150",false)){TextView auto=text("Автовибір за розкладом (Beta)",12,DIM,false);auto.setOnClickListener(v->scheduleAddressSettings150());add(root,auto,5);}
   if(overview()){renderOverview();lastVisualKey=visualKey();finishRender(old,animatePage);return;}
  if(group.isEmpty()){
   LinearLayout empty=column();empty.setGravity(Gravity.CENTER);empty.setPadding(dp(20),dp(28),dp(20),dp(28));empty.setBackground(shape(PANEL,22));centerAdd(empty,new Glyph(this,theme,"pin",DIM),60,60,0);TextView title=text("Додати адресу\nабо підчергу",25,TEXT,true);title.setGravity(Gravity.CENTER);centerAdd(empty,title,-1,-2,18);TextView hint=text("Обери, для кого показувати графік",14,DIM,false);hint.setGravity(Gravity.CENTER);centerAdd(empty,hint,-1,-2,10);TextView plus=action("+  Додати",this::addLocation);plus.setTextColor(BG);plus.setBackground(shape(AMBER,15));centerAdd(empty,plus,-1,-2,22);LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,0,1);ep.topMargin=dp(20);root.addView(empty,ep);lastVisualKey=visualKey();finishRender(old,animatePage);return;
  }
  JSONObject entry=addresses.optJSONObject(selected);
  {LinearLayout addr=row();addr.setPadding(dp(12),dp(10),dp(12),dp(10));addr.setBackground(shape(PANEL,16));fixed(addr,new Glyph(this,theme,entry==null?"pin":placeIcon(entry),entry==null?DIM:placeColor(entry)),28,30,0);LinearLayout at=column();String name=entry==null?regionName(region):placeName(entry);add(at,text(name,16,TEXT,true),0);add(at,text(entry==null?"Підчерга "+group.replace("GPV",""):placeDetail(entry),12,DIM,false),3);weighted(addr,at,9);if(narrowHeader125&&entry!=null)headerAction(addr,"bell","Сповіщення",()->notificationSettings(selected));Glyph sw=new Glyph(this,theme,"swap",DIM);fixed(addr,sw,34,34,6);addr.setContentDescription(name+", змінити адресу");addr.setOnClickListener(v->{if(addresses.length()>1){addressDetail=false;render();}else manageAddresses();});if(entry!=null)addr.setOnLongClickListener(v->{placeActions(selected);return true;});add(root,addr,18);}
  if(entry!=null&&!entry.optBoolean("groupOnly",false)&&entry.optLong("addressChecked",0)>0&&System.currentTimeMillis()-entry.optLong("addressChecked",0)>30L*86400000){final int n=selected;TextView recheck=text("Давно не перевіряли підчергу · Перевірити ›",12,AMBER,true);recheck.setPadding(0,dp(8),0,dp(8));recheck.setOnClickListener(v->recheckAddress(n,entry));add(root,recheck,6);}
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int idx=now.getHour()*2+now.getMinute()/30;int[] a=new int[96];System.arraycopy(slots(now.toLocalDate()),0,a,0,48);System.arraycopy(slots(now.toLocalDate().plusDays(1)),0,a,48,48);String freshness=Reliability.freshness(data,region,fetched,System.currentTimeMillis());lastVisualKey=visualKey();boolean offline=!Reliability.validatedInternet127(this);boolean cachedToday=ScheduleWindow.hasData(Arrays.copyOf(a,48));boolean cachedPlan=Reliability.unverified131(this,freshness)&&Reliability.showSaved131(data,region,Arrays.copyOf(a,48))&&!Reliability.suspended(data);int state=(("current".equals(freshness)&&!Reliability.suspended(data))||cachedPlan)?a[idx]:Schedule.UNKNOWN;
  if(offline){LinearLayout warning=panel();warning.setBackground(shape(0xff393324,14));add(warning,text("Немає інтернету. Зміни графіка можуть надійти із затримкою.",13,AMBER,true),0);if(Reliability.suspended(data))add(warning,text("За останніми даними оператор призупинив графіки. Інтервали нижче лише планові.",12,DIM,false),4);add(root,warning,10);}
  int from=idx,to=idx+1;while(from>0&&a[from-1]==state)from--;while(to<96&&a[to]==state)to++;
   String headline=cachedPlan?(state==Schedule.ON?"За графіком світло є":state==Schedule.OFF?"За графіком світла немає":state==Schedule.MAYBE?"Можливе відключення":"Графік недоступний"):Reliability.suspended(data)?"Графік не діє":"stale".equals(freshness)?"Графік застарів":state==Schedule.ON?"Зараз світло є":state==Schedule.OFF?"Зараз світла немає":state==Schedule.MAYBE?"Можливе відключення":"Графік недоступний";
   LinearLayout hero=row();hero.setPadding(dp(14),dp(14),dp(14),dp(14));hero.setBackground(state==Schedule.ON?gradient(0xff244c32,0xff13241c,18):state==Schedule.OFF?gradient(0xff54272b,0xff28191d,18):shape(PANEL,18));fixed(hero,new Glyph(this,theme,state==Schedule.OFF?"off":state==Schedule.UNKNOWN?"info":"bulb",color(state)),42,42,0);LinearLayout heroText=column();weighted(hero,heroText,12);LinearLayout heroHeading=row();weighted(heroHeading,text(headline,21,TEXT,true),0);if(cachedPlan){TextView mark=text("!",14,AMBER,true);mark.setContentDescription("Графік не оновлено");fixed(heroHeading,mark,20,24,4);mark.setOnClickListener(v->sheet("Графік не оновлено","Показано останній збережений план. Перевірка відбувається у фоні.",l->add(l,sheetButton("Оновити",true,()->refresh(true,false)),8)));}add(heroText,heroHeading,0);
   ScheduleWindow window=new ScheduleWindow(Arrays.copyOf(a,48),Arrays.copyOfRange(a,48,96),idx);long target=("current".equals(freshness)&&!offline&&!Reliability.suspended(data)||cachedPlan)?window.target(now):0;
   if(ScheduleWindow.definite(state)){
    int start=window.start;String currentRange=range(start,window.end);
    if(start==0){int[] yesterday=slots(now.toLocalDate().minusDays(1));int p=48;while(p>0&&yesterday[p-1]==state)p--;if(p<48)currentRange=Schedule.time(p)+" (вчора)–"+(window.end<=48?Schedule.time(window.end):Schedule.time(window.end-48)+" (завтра)");}
    add(heroText,text(state==Schedule.OFF?"Період відключення":"Період зі світлом",12,DIM,false),9);
    add(heroText,text(currentRange,18,TEXT,true),2);
    if(target>0){liveCountdown=text((state==Schedule.ON?"До вимкнення: ":"До увімкнення: ")+ScheduleWindow.duration(target-System.currentTimeMillis()),15,state==Schedule.OFF?GREEN:RED,true);add(heroText,liveCountdown,9);add(heroText,text(state==Schedule.OFF?"Наступний період зі світлом":"Наступне відключення",12,DIM,false),9);add(heroText,text(range(window.end,window.nextEnd),16,TEXT,true),2);}
    else add(heroText,text("Час наступної зміни невідомий",12,DIM,false),8);
   }else add(heroText,text("Немає підтвердженого інтервалу",12,DIM,false),5);
   add(root,hero,12);
   if(!offline&&!cachedPlan&&!"current".equals(freshness))add(root,text("suspended".equals(freshness)?"Планові інтервали нижче можуть не діяти.":"Збережений графік · перевір актуальність",13,AMBER,true),8);
   int blockStart=root.getChildCount();
  if(entry!=null&&!simpleHome()&&visibleBlock("community"))communityCard(entry);
  captureBlock("community",blockStart);blockStart=root.getChildCount();
  todaySchedule(now.toLocalDate(),Arrays.copyOf(a,48),idx);captureBlock("today",blockStart);blockStart=root.getChildCount();
  if(visibleBlock("planner125")&&!simpleHome())planningCard125();captureBlock("planner125",blockStart);blockStart=root.getChildCount();
  if(visibleBlock("sun150")&&!simpleHome())sunCard150();captureBlock("sun150",blockStart);blockStart=root.getChildCount();
  if(visibleBlock("stats150")&&!simpleHome())statsCard150(now);captureBlock("stats150",blockStart);blockStart=root.getChildCount();
  if(visibleBlock("others150")&&!simpleHome())othersCard150();captureBlock("others150",blockStart);blockStart=root.getChildCount();
  tomorrowSchedule(now.toLocalDate().plusDays(1),Arrays.copyOfRange(a,48,96),freshness);captureBlock("tomorrow",blockStart);blockStart=root.getChildCount();
  JSONObject f=fact();String updated=f==null?"":f.optString("update","");livePublication=meta("cloud",("observed".equals(data==null?"":data.optString("publicationKind"))?"Зафіксовано застосунком: ":"Оператор оновив: ")+(updated.isEmpty()?"невідомо":updated),14);liveVerified=meta("phone","Остання успішна перевірка: "+(fetched==0?"ще немає даних":Instant.ofEpochMilli(fetched).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))),4);captureBlock("source",blockStart);
  applyHomeBlocks();
  JSONObject st=data==null?null:data.optJSONObject("lastUpdateStatus");if(st!=null&&"error".equalsIgnoreCase(st.optString("status")))add(root,text("Джерело повідомляє про помилку оновлення",12,AMBER,false),5);if(!message.isEmpty())add(root,text(message,12,AMBER,false),5);JSONObject notice=data==null?null:data.optJSONObject("attention");if(notice!=null&&!notice.optString("text","").trim().isEmpty()){TextView warn=text("Повідомлення оператора ›",12,AMBER,true);warn.setPadding(0,dp(7),0,dp(7));warn.setOnClickListener(v->sheet("Повідомлення оператора",notice.optString("text"),l->{}));add(root,warn,4);}
  placeReport8(false);finishRender(old,animatePage);
 }
 private void shareAddress(JSONObject entry){
  String r=entry.optString("region"),g=entry.optString("group");if(!Arrays.asList(REGION_IDS).contains(r)||!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))return;
  String link="https://lampo-svit.pp.ua/share/"+r+"/"+g;
  sheet("Поділитися графіком","За замовчуванням — без адреси",l->{add(l,text(link,13,DIM,false),12);add(l,sheetButton("Зберегти / поділитися PNG",false,()->exportSchedule(entry)),8);add(l,sheetButton("Копіювати посилання",true,()->copyLink(link)),10);add(l,sheetButton("Поділитися",false,()->sendLink(link)),8);add(l,sheetButton("Кілька графіків або з адресою",false,()->shareSelection(entry)),8);});
 }
 private void copyLink(String link){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("ЛампоСвіт",link));Toast.makeText(this,"Скопійовано",Toast.LENGTH_SHORT).show();}
 private void sendLink(String link){startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,link),"Поділитися графіком"));}
 private void shareSelection(JSONObject initial){final Dialog[] d=new Dialog[1];d[0]=sheet("Обрати адреси","До 10 графіків · термін дії можна обрати",l->{ScrollView sc=new ScrollView(this);LinearLayout list=column();sc.addView(list);ArrayList<CheckBox> choices=new ArrayList<>();ArrayList<JSONObject> entries=new ArrayList<>();for(int i=0;i<addresses.length();i++){JSONObject e=addresses.optJSONObject(i);if(e==null)continue;CheckBox c=new CheckBox(this);c.setText(placeName(e));c.setTextColor(fg(TEXT));c.setChecked(e==initial);add(list,c,4);entries.add(e);choices.add(c);}l.addView(sc,new LinearLayout.LayoutParams(-1,dp(Math.min(260,Math.max(48,entries.size()*48)))));Toggle includeName=alertSwitch("Додати назву адреси",false),includeAddress=alertSwitch("Додати повну адресу",false);add(l,includeName,8);add(l,includeAddress,4);add(l,text("Термін дії посилання",14,TEXT,true),8);int[] durations={1,7,30,0};String[] labels={"24 години","7 днів","30 днів","До відкликання"};int[] ttl={7};RadioGroup choices150=new RadioGroup(this);for(int i=0;i<durations.length;i++){RadioButton b=new RadioButton(this);b.setId(1510+i);b.setText(labels[i]);b.setTextColor(fg(TEXT));choices150.addView(b);if(durations[i]==7)choices150.check(b.getId());}choices150.setOnCheckedChangeListener((g,id)->{int i=id-1510;if(i>=0&&i<durations.length)ttl[0]=durations[i];});add(l,choices150,4);add(l,text("Лише люди з посиланням зможуть переглянути ці дані, але вони можуть переслати його іншим. Можна відкликати посилання.",13,DIM,false),8);add(l,sheetButton("Створити посилання",true,()->{JSONArray payload=new JSONArray();StringBuilder preview=new StringBuilder();try{for(int i=0;i<choices.size();i++)if(choices.get(i).isChecked()){JSONObject e=entries.get(i),row=new JSONObject().put("region",e.optString("region")).put("group",e.optString("group"));if(includeName.isChecked())row.put("name",e.optString("name"));if(includeAddress.isChecked())row.put("address",e.optString("address"));preview.append(includeAddress.isChecked()?e.optString("address"):regionName(e.optString("region"))+" · "+e.optString("group"));if(includeName.isChecked())preview.append(" · ").append(e.optString("name"));preview.append("\n");payload.put(row);}}catch(Exception ignored){return;}if(payload.length()<1||payload.length()>10){Toast.makeText(this,"Обери від 1 до 10 адрес",Toast.LENGTH_SHORT).show();return;}new AlertDialog.Builder(this).setTitle("Підтвердити поширення").setMessage(preview.toString()+"\nПосилання можна переслати.").setNegativeButton("Скасувати",null).setPositiveButton("Створити",(x,y)->{d[0].dismiss();createShare(payload,ttl[0]);}).show();}),10);});}
 private void createShare(JSONArray entries,int ttlDays){executor.execute(()->{try{JSONObject result=apiPost("/shares",new JSONObject().put("entries",entries).put("ttlDays",ttlDays));String token=result.getString("token"),revoke=result.getString("revoke");if(!token.matches("[A-Za-z0-9_-]{43}")||!revoke.matches("[A-Za-z0-9_-]{43}"))throw new IOException();runOnUiThread(()->{if(isDestroyed())return;getSharedPreferences("lampo_shares",MODE_PRIVATE).edit().putString(token,revoke).apply();String link="https://lampo-svit.pp.ua/share/"+token;sheet("Посилання готове",result.optLong("expires",0)>=253402300799L?"Діє до відкликання":"Діє до "+Instant.ofEpochSecond(result.optLong("expires")).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")),l->{add(l,text(link,13,DIM,false),8);add(l,sheetButton("Копіювати",true,()->copyLink(link)),10);add(l,sheetButton("Поділитися",false,()->sendLink(link)),8);});});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Не вдалося створити посилання",Toast.LENGTH_LONG).show());}});}
 private void manageShares(){SharedPreferences p=getSharedPreferences("lampo_shares",MODE_PRIVATE);sheet("Мої посилання","Відкликання припиняє доступ за посиланням.",l->{if(p.getAll().isEmpty())add(l,text("Немає посилань",15,DIM,false),12);for(String token:p.getAll().keySet()){if(!token.matches("[A-Za-z0-9_-]{43}"))continue;LinearLayout card=panel();String link="https://lampo-svit.pp.ua/share/"+token;add(card,text(link,12,DIM,false),0);add(card,sheetButton("Копіювати",false,()->copyLink(link)),4);add(card,sheetButton("Відкликати",false,()->executor.execute(()->{try{apiPost("/shares/revoke",new JSONObject().put("token",token).put("revoke",p.getString(token,"")));p.edit().remove(token).apply();runOnUiThread(()->{card.setVisibility(View.GONE);Toast.makeText(this,"Відкликано",Toast.LENGTH_SHORT).show();});}catch(Exception ex){runOnUiThread(()->Toast.makeText(this,"Не вдалося відкликати",Toast.LENGTH_SHORT).show());}})),4);add(l,card,8);}});}
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(!handleWidget(intent))handleShared(intent);}
 private void handleShared(Intent intent){Uri u=intent==null?null:intent.getData();if(u==null||!"https".equals(u.getScheme())||!"lampo-svit.pp.ua".equals(u.getHost()))return;List<String> p=u.getPathSegments();if(p.size()==2&&"share".equals(p.get(0))&&p.get(1).matches("[A-Za-z0-9_-]{43}")){setIntent(new Intent(this,MainActivity.class));readShare(p.get(1));return;}if(p.size()!=3||!"share".equals(p.get(0))||!Arrays.asList(REGION_IDS).contains(p.get(1))||!p.get(2).matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))return;String r=p.get(1),g=p.get(2);setIntent(new Intent(this,MainActivity.class));new AlertDialog.Builder(this).setTitle("Спільний графік").setMessage(regionName(r)+" · "+g.substring(3)+"\nДодати до своїх адрес?").setNegativeButton("Скасувати",null).setNeutralButton("Переглянути",(d,w)->previewShared(r,g)).setPositiveButton("Додати",(d,w)->{lookupRegion=r;tab=0;saveLocation(regionName(r)+" · "+g.substring(3),g,true,"","","",null);}).show();}
 private void readShare(String token){executor.execute(()->{try{JSONObject j=new JSONObject(download(LAMPO_API+"/shares/"+token,65536));JSONArray rows=j.getJSONArray("entries");if(rows.length()>10)throw new IOException();runOnUiThread(()->{if(isDestroyed())return;sheet("Спільні графіки","Переглянь або підтвердь додавання кожної адреси.",l->{for(int i=0;i<rows.length();i++){JSONObject item=rows.optJSONObject(i);if(item==null)continue;String r=item.optString("region"),g=item.optString("group");if(!Arrays.asList(REGION_IDS).contains(r)||!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))continue;String address=item.optString("address",regionName(r)+" · "+g.substring(3));LinearLayout box=panel();add(box,text(address,16,TEXT,true),0);add(box,text(regionName(r)+" · "+g.substring(3),13,DIM,false),4);add(box,sheetButton("Переглянути графік",false,()->previewShared(r,g)),6);add(box,sheetButton("Додати адресу",true,()->importShared(item)),6);add(l,box,8);}});});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Посилання недійсне або прострочене",Toast.LENGTH_LONG).show());}});}
 private void importShared(JSONObject item){String r=item.optString("region"),g=item.optString("group"),address=item.optString("address",regionName(r)+" · "+g.substring(3));new AlertDialog.Builder(this).setTitle("Додати адресу?").setMessage(address+" · "+g.substring(3)).setNegativeButton("Скасувати",null).setPositiveButton("Додати",(d,w)->{try{for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&address.equals(p.optString("address"))&&r.equals(p.optString("region"))&&g.equals(p.optString("group"))){tab=0;selectAddress(i);return;}}addresses.put(applyNewAddressDefaults(new JSONObject().put("address",address).put("name",item.optString("name")).put("region",r).put("group",g).put("groupOnly",!item.has("address"))));tab=0;revealPlace=true;selectAddress(addresses.length()-1);notificationHint(addresses.length()-1);refreshOverview(false);}catch(Exception ignored){}}).show();}
 private void previewShared(String r,String g){final Dialog[] ref=new Dialog[1];ref[0]=sheet("Спільний графік",regionName(r)+" · "+g.substring(3),l->{TextView result=text("Завантаження…",15,TEXT,false);add(l,result,12);executor.execute(()->{String out;try{JSONObject j=new JSONObject(download(LAMPO_API+"/"+r+".json",2*1024*1024));JSONObject days=j.getJSONObject("fact").getJSONObject("data");String key=String.valueOf(LocalDate.now(Schedule.ZONE).atStartOfDay(Schedule.ZONE).toEpochSecond());JSONObject hours=days.getJSONObject(key).getJSONObject(g);StringBuilder b=new StringBuilder("За графіком оператора\n");int[] values=new int[48];for(int i=0;i<48;i++)values[i]=Schedule.half(hours.optString(String.valueOf(i/2+1)),i%2);for(int i=0;i<48;){int end=i+1;while(end<48&&values[end]==values[i])end++;b.append(Schedule.time(i)).append("–").append(Schedule.time(end)).append("  ").append(Schedule.name(values[i])).append("\n");i=end;}out=b.toString();}catch(Exception e){out="Не вдалося отримати графік.";}final String value=out;runOnUiThread(()->{if(!isDestroyed())result.setText(value);});});add(l,sheetButton("Додати адресу",true,()->{ref[0].dismiss();lookupRegion=r;tab=0;saveLocation(regionName(r)+" · "+g.substring(3),g,true,"","","",null);}),8);});}
 private void historyPage(){sheet("Історія змін графіка","Локально зафіксовані оновлення · "+group.replace("GPV",""),l->{try{JSONArray log=new JSONArray(prefs.getString("changes_"+region,"[]"));int shown=0;for(int i=log.length()-1;i>=0&&shown<20;i--){JSONObject e=log.optJSONObject(i);if(e==null||!group.equals(e.optString("group")))continue;shown++;LinearLayout box=panel();add(box,text(e.optString("updated",e.optString("date")),16,TEXT,true),0);add(box,text(e.optString("diff"),13,DIM,false),5);add(l,box,8);}if(shown==0)add(l,text("Зафіксованих змін ще немає.",14,DIM,false),12);}catch(Exception ignored){}});}
 private void statistics(){add(root,text("Статистика",25,TEXT,true),18);if(group.isEmpty()){add(root,text("Спочатку додай адресу.",15,DIM,false),12);return;}add(root,text(regionName(region)+" · "+group.substring(3),15,DIM,false),6);for(int period:new int[]{1,7,30}){int on=0,off=0,unknown=0,maybe=0;try{JSONObject history=new JSONObject(prefs.getString("history_"+region,"{}"));for(int d=0;d<period;d++){LocalDate date=LocalDate.now(Schedule.ZONE).minusDays(d);JSONObject day=history.optJSONObject(date.toString()),hours=day==null?null:day.optJSONObject(group);int[] cells=d==0?slots(date):new int[48];if(d!=0&&hours!=null)for(int i=0;i<48;i++)cells[i]=Schedule.half(hours.optString(String.valueOf(i/2+1)),i%2);for(int cell:cells){if(cell==Schedule.ON)on++;else if(cell==Schedule.OFF)off++;else if(cell==Schedule.MAYBE)maybe++;else unknown++;}}}catch(Exception ignored){}LinearLayout box=panel();add(box,text(period==1?"Сьогодні":period+" днів",19,TEXT,true),0);add(box,text("Зі світлом: "+(on/2.0)+" год",16,GREEN,true),10);add(box,text("Без світла: "+(off/2.0)+" год",16,RED,true),5);add(box,text("Можливе: "+(maybe/2.0)+" год · Невідомо: "+(unknown/2.0)+" год",13,DIM,false),5);add(root,box,12);}add(root,text("За збереженими графіками, не фактичними вимірюваннями.",13,DIM,false),12);add(root,action("Історія змін графіка",this::historyPage),8);}
 private boolean advancedSettings8;
 private LinearLayout groupSettings8(String title){add(root,text(title,11,DIM,true),15);LinearLayout card=panel();card.setPadding(dp(12),dp(2),dp(12),dp(2));add(root,card,6);return card;}
 private void settingsRow8(LinearLayout group,String name,Runnable run){if(group.getChildCount()>0){View line=new View(this);line.setBackgroundColor(surface(0xff34363b));group.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));}LinearLayout r=row();r.setMinimumHeight(dp(48));r.setPadding(dp(5),dp(10),dp(5),dp(10));weighted(r,text(name,14,TEXT,false),0);fixed(r,text("›",20,DIM,false),18,30,8);r.setOnClickListener(v->run.run());r.setContentDescription(name);add(group,r,0);}
 private void settingsPage(){add(root,text("Налаштування",25,TEXT,true),12);
  LinearLayout tools=groupSettings8("ГРАФІКИ ТА АДРЕСИ");settingsRow8(tools,"Мої адреси",this::manageAddresses);settingsRow8(tools,"Автовибір за геолокацією (Beta)",this::locationSettings150);settingsRow8(tools,"Автовибір за розкладом (Beta)",this::scheduleAddressSettings150);settingsRow8(tools,"Статистика",()->{tab=1;render();});settingsRow8(tools,"Планування зі світлом",this::planning);settingsRow8(tools,"Порівняти графіки",this::compareSchedules);
  LinearLayout notify=groupSettings8("СПОВІЩЕННЯ ТА ВІДЖЕТИ");settingsRow8(notify,"Віджети Android",this::widgetSettings);settingsRow8(notify,"Історія сповіщень",this::notificationHistory);
  Toggle ongoing=alertSwitch("Постійний статус закріпленої адреси",prefs.getBoolean("ongoing",true));ongoing.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("ongoing",on).apply();if(on&&Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this))requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);Alerts.configure(this,true);Alerts.scan(this);});add(notify,ongoing,10);add(notify,text("Закріпи основну адресу в меню адрес. Без закріпленої адреси постійний статус не показується.",12,DIM,false),4);Toggle progress=alertSwitch("Смуга прогресу у сповіщенні",prefs.getBoolean("ongoingProgress108",false));progress.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("ongoingProgress108",on).apply();Alerts.status(this);});add(notify,progress,4);settingsRow8(notify,"Увімкнути рекомендовані сповіщення",this::recommendedNotifications123);
  LinearLayout look=groupSettings8("ОФОРМЛЕННЯ");settingsRow8(look,"Тема оформлення",this::themePicker);settingsRow8(look,"Вигляд головного екрана",this::homeSettings);settingsRow8(look,"Колір акценту",this::accentPicker);settingsRow8(look,"Погода у шапці",this::weatherSettings150);
  LinearLayout info125=groupSettings8("ІНФОРМАЦІЯ");settingsRow8(info125,"Про застосунок\nВерсія "+versionDisplay125(),this::about);
  LinearLayout more=panel();more.setPadding(dp(12),dp(2),dp(12),dp(2));settingsRow8(more,advancedSettings8?"Згорнути додаткові налаштування":"Додаткові налаштування",()->{advancedSettings8=!advancedSettings8;render();});add(root,more,15);
  if(advancedSettings8){LinearLayout extraTools=groupSettings8("ІНСТРУМЕНТИ");settingsRow8(extraTools,"Плитка швидких налаштувань",this::tileSettings);settingsRow8(extraTools,"З’єднання та економія",this::reliabilitySettings);settingsRow8(extraTools,"Перевірити сповіщення",this::notificationTest);if(Build.VERSION.SDK_INT>=31)settingsRow8(extraTools,"Точні нагадування Android",this::exactReminderSettings);settingsRow8(extraTools,"Резервна копія",this::backupMenu);settingsRow8(extraTools,"Мої посилання",this::manageShares);
  LinearLayout extras=groupSettings8("СПІЛЬНОТА ТА ОФОРМЛЕННЯ");communityPreferences(extras);Toggle glass=alertSwitch("Скляний ефект (Beta)",prefs.getBoolean("glassEffectBeta",false));glass.setOnCheckedChangeListener((v,on)->{if(on){confirmGlass(glass);}else if(prefs.getBoolean("glassEffectBeta",false)){prefs.edit().putBoolean("glassEffectBeta",false).apply();renderAfterToggle();}});add(extras,glass,8);if(prefs.getBoolean("glassEffectBeta",false)){Toggle transparent=alertSwitch("Прозоре скло",prefs.getBoolean("glassTransparent",true));transparent.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("glassTransparent",on).apply();renderAfterToggle();});add(extras,transparent,5);}Toggle snow=alertSwitch("Зимове оформлення",prefs.getBoolean("snow",true));snow.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("snow",on).apply();renderAfterToggle();});add(extras,snow,12);if(snowEnabled()&&(Reliability.saver(this)||simpleHome()))add(extras,text("Анімацію призупинено в режимі економії або спрощеному режимі; прикраси залишаються.",12,DIM,false),4);
  LinearLayout privacy=groupSettings8("ОНОВЛЕННЯ ТА ПРИВАТНІСТЬ");settingsRow8(privacy,"Перевірити оновлення",this::checkUpdate);Toggle auto=alertSwitch("Автоматична перевірка оновлень",prefs.getBoolean("autoUpdates",true));auto.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("autoUpdates",on).apply());add(privacy,auto,8);Toggle consent=alertSwitch("Статистика використання",prefs.getBoolean("telemetry",true));consent.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("telemetry",on).putBoolean("telemetryNoticeSeen",true).apply();if(on)sendUsage();else withdrawUsage();});add(privacy,consent,12);add(privacy,text("Випадковий ідентифікатор установки та версія застосунку. Без адрес, координат та історії дій. Можна вимкнути будь-коли.",13,DIM,false),4);
  LinearLayout help=groupSettings8("ПІДТРИМКА");settingsRow8(help,"Повідомити про помилку",this::bugReport);settingsRow8(help,"Підтримка",()->openLink("https://lampo-svit.pp.ua/support"));}
 }

 private final String[] HOME_DEFAULT={"community","today","planner125","sun150","stats150","others150","tomorrow","source"};
 private final Map<String,List<View>> homeParts=new LinkedHashMap<>();
 private String homeMode(){return prefs==null?"compact":prefs.getString("homeMode","compact");}
 private boolean simpleHome(){return "simple".equals(homeMode());}
 private String blockLabel(String id){switch(id){case "sun150":return "Схід і захід сонця";case "stats150":return "Статистика за сьогодні";case "others150":return "Інші адреси";case "planner125":return "Вікно зі світлом та залишок на сьогодні";case "intervals":return "Поточний і наступний інтервали";case "today":return "Графік на сьогодні";case "tomorrow":return "Графік на завтра";case "community":return "Фактична наявність світла";default:return "Джерело й час перевірки";}}
 private List<String> blockOrder(){ArrayList<String> order=new ArrayList<>();for(String k:prefs.getString("homeOrder",String.join(",",HOME_DEFAULT)).split(","))if(Arrays.asList(HOME_DEFAULT).contains(k)&&!order.contains(k))order.add(k);for(String k:HOME_DEFAULT)if(!order.contains(k))order.add(k);return order;}
 private boolean visibleBlock(String id){return id.equals("today")||prefs.getBoolean("homeShow_"+id,!Arrays.asList("sun150","stats150","others150").contains(id));}
 private void captureBlock(String id,int start){ArrayList<View> parts=new ArrayList<>();while(root.getChildCount()>start){View v=root.getChildAt(start);root.removeViewAt(start);parts.add(v);}homeParts.put(id,parts);}
 private void applyHomeBlocks(){for(String id:blockOrder()){if(!visibleBlock(id)||(simpleHome()&&(id.equals("community")||id.equals("intervals"))))continue;List<View> views=homeParts.get(id);if(views==null)continue;for(View v:views){ViewGroup.LayoutParams p=v.getLayoutParams();if(p==null)add(root,v,10);else root.addView(v,p);}}}
 private void homeSettings(){
  sheet("Вигляд головного екрана","Статус, графік на сьогодні та критичні попередження завжди доступні.",l->{
   String[] names={"Компактний","Детальний","Спрощений"},modes={"compact","detail","simple"},descriptions={"Головне та короткий графік","Усі інтервали сьогодні","Великі елементи, менше дій"};
   LinearLayout presets=column();add(l,presets,12);
   Runnable[] redraw=new Runnable[1];redraw[0]=()->{presets.removeAllViews();for(int i=0;i<modes.length;i++){final String mode=modes[i];LinearLayout card=column();card.setPadding(dp(14),dp(10),dp(14),dp(10));GradientDrawable bg=shape(0xff292b32,14);boolean selected=mode.equals(homeMode());if(selected)bg.setStroke(dp(2),accent());card.setBackground(bg);add(card,text(names[i]+(selected?" · Обрано":""),16,selected?AMBER:TEXT,true),0);add(card,text(descriptions[i],13,DIM,false),4);card.setMinimumHeight(dp(56));card.setFocusable(true);card.setSelected(selected);card.setOnClickListener(v->{prefs.edit().putString("homeMode",mode).apply();todayKey="";redraw[0].run();Motion.wire(presets);});add(presets,card,7);}};redraw[0].run();
   add(l,text("ВИДИМІСТЬ БЛОКІВ",11,DIM,true),18);LinearLayout list=column();add(l,list,6);drawBlockEditor(list);
   add(l,sheetButton("Стандартний вигляд",false,()->{SharedPreferences.Editor e=prefs.edit().remove("homeOrder").remove("homeMode");for(String k:HOME_DEFAULT)e.remove("homeShow_"+k);e.apply();todayKey="";redraw[0].run();drawBlockEditor(list);}),10);
   add(l,text("Зміни зберігаються одразу. Спрощений режим приховує другорядні блоки й не змінює твої збережені налаштування.",12,DIM,false),8);
  }).setOnDismissListener(d->{todayKey="";render();});
 }
 private void drawBlockEditor(LinearLayout list){
  list.removeAllViews();List<String> order=blockOrder();for(String id:order){LinearLayout card=column();card.setPadding(dp(8),dp(7),dp(8),dp(7));card.setBackground(shape(0xff292b32,13));LinearLayout title=row();TextView grip=text("⠿",22,DIM,true);grip.setGravity(Gravity.CENTER);grip.setContentDescription("Утримуй для переміщення");fixed(title,grip,36,48,0);grip.setOnLongClickListener(v->card.startDragAndDrop(ClipData.newPlainText("home-block",id),new View.DragShadowBuilder(card),id,0));card.setOnDragListener((v,event)->{Object raw=event.getLocalState();if(!(raw instanceof String)||!Arrays.asList(HOME_DEFAULT).contains(raw))return false;switch(event.getAction()){case DragEvent.ACTION_DRAG_STARTED:return true;case DragEvent.ACTION_DRAG_ENTERED:card.setAlpha(.7f);return true;case DragEvent.ACTION_DRAG_EXITED:case DragEvent.ACTION_DRAG_ENDED:card.setAlpha(1f);return true;case DragEvent.ACTION_DROP:card.setAlpha(1f);List<String> next=blockOrder();int from=next.indexOf(raw),to=next.indexOf(id);if(from>=0&&to>=0&&from!=to){next.remove(from);next.add(to,(String)raw);prefs.edit().putString("homeOrder",String.join(",",next)).apply();list.post(()->{drawBlockEditor(list);Motion.enter(list,dp(4));});}return true;default:return true;}});weighted(title,text(blockLabel(id),13,TEXT,true),0);for(int d:new int[]{-1,1}){int target=order.indexOf(id)+d;if(target<0||target>=order.size())continue;fixed(title,action(d<0?"↑":"↓",()->{List<String> next=blockOrder();int i=next.indexOf(id),j=i+d;if(j>=0&&j<next.size()){Collections.swap(next,i,j);prefs.edit().putString("homeOrder",String.join(",",next)).apply();drawBlockEditor(list);}}),42,48,3);}add(card,title,0);
   if(!id.equals("today")){Toggle toggle=alertSwitch("Показувати",visibleBlock(id));toggle.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("homeShow_"+id,on).apply());add(card,toggle,4);}else add(card,text("Завжди показується",12,DIM,false),4);add(list,card,7);}Motion.wire(list);
 }
 private void themePicker(){String[] values={"dark","light","amoled","system"},labels={"Темна","Світла","AMOLED","Системна"};final Dialog[] ref=new Dialog[1];ref[0]=sheet("Тема оформлення","Обери вигляд застосунку",l->{for(int i=0;i<values.length;i++){String value=values[i];boolean chosen=value.equals(prefs.getString("theme","dark"));add(l,sheetButton(labels[i]+(chosen?" · Обрано":""),chosen,()->{prefs.edit().putString("theme",value).apply();ref[0].dismiss();recreate();}),8);}});}
 private void accentPicker(){String[] names={"Жовтий","Помаранчевий","Блакитний","Зелений","Фіолетовий"};int[] colors={AMBER,0xffffa26d,0xff83b9ff,0xff70ef8e,0xffb5a1ff};final Dialog[] ref=new Dialog[1];ref[0]=sheet("Колір акценту","Обери фірмовий колір",l->{for(int i=0;i<colors.length;i++){int c=colors[i];boolean selected=accent()==c;LinearLayout r=row();r.setMinimumHeight(dp(48));r.setPadding(dp(12),dp(6),dp(12),dp(6));r.setBackground(shape(0xff292b32,12));View dot=new View(this);GradientDrawable swatch=new GradientDrawable();swatch.setColor(c);swatch.setCornerRadius(dp(12));dot.setBackground(swatch);fixed(r,dot,24,24,0);weighted(r,text(names[i]+(selected?" · Обрано":""),15,TEXT,true),10);r.setFocusable(true);r.setSelected(selected);r.setOnClickListener(v->{prefs.edit().putInt("accent",c).apply();ref[0].dismiss();render();});add(l,r,8);}});}
 private static final int EXPORT_BACKUP=801,IMPORT_BACKUP=802;
 private void backupMenu(){sheet("Резервна копія","Файл може містити твої адреси. Зберігай його в безпечному місці.",l->{add(l,sheetButton("Експортувати",true,()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Lamposvit-backup.json"),EXPORT_BACKUP)),12);add(l,sheetButton("Імпортувати",false,()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE),IMPORT_BACKUP)),8);});}
 private JSONObject safeAddress(JSONObject a)throws JSONException{String r=a.getString("region"),g=a.getString("group");if(!Arrays.asList(REGION_IDS).contains(r)||!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))throw new JSONException("Invalid group");JSONObject b=new JSONObject().put("region",r).put("group",g);for(String k:new String[]{"address","name","city","street","house","icon"}){String v=a.optString(k,"");if(v.length()>250)throw new JSONException("Long text");b.put(k,v);}for(String k:new String[]{"groupOnly","notify","notifyBefore","notifyRestore","notifyChanges","notifyEmergency","quiet","pinned"})b.put(k,a.optBoolean(k,k.equals("notifyBefore")||k.equals("notifyChanges")||k.equals("notifyEmergency")));for(String k:new String[]{"notifyMinutes","restoreMinutes"})b.put(k,ReminderRules.clamp(a.optInt(k,15),15));b.put("notifyLeads",Alerts.jsonLeads(Alerts.leads(a,false))).put("restoreLeads",Alerts.jsonLeads(Alerts.leads(a,true))).put("notifyCancel",a.optBoolean("notifyCancel",true)).put("notifyTomorrow",a.optBoolean("notifyTomorrow",true)).put("notifyCharge",a.optBoolean("notifyCharge",true)).put("chargeDuration",Math.max(30,Math.min(720,a.optInt("chargeDuration",180)))).put("chargeLead",ReminderRules.clamp(a.optInt("chargeLead",60),60));JSONArray lp=a.optJSONArray("lookupPath");if(lp!=null&&lp.length()<=8&&lp.toString().length()<=2000)b.put("lookupPath",lp);b.put("addressChecked",Math.max(0,a.optLong("addressChecked",0)));b.put("iconColor",placeColor(a));b.put("quietStart",Math.max(0,Math.min(23,a.optInt("quietStart",22))));b.put("quietEnd",Math.max(0,Math.min(23,a.optInt("quietEnd",7))));return b;}
 @Override protected void onActivityResult(int request,int result,Intent intent){super.onActivityResult(request,result,intent);if(result!=RESULT_OK||intent==null||intent.getData()==null)return;Uri uri=intent.getData();if(request==EXPORT_BACKUP){try{JSONArray rows=new JSONArray();for(int i=0;i<addresses.length();i++)rows.put(safeAddress(addresses.getJSONObject(i)));JSONObject copy=new JSONObject().put("format",1).put("addresses",rows).put("theme",prefs.getString("theme","dark")).put("accent",accent()).put("snow",prefs.getBoolean("snow",true)).put("autoUpdates",prefs.getBoolean("autoUpdates",true));try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException();out.write(copy.toString().getBytes(StandardCharsets.UTF_8));}Toast.makeText(this,"Копію збережено",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Не вдалося зберегти копію",Toast.LENGTH_LONG).show();}}else if(request==IMPORT_BACKUP){try{JSONObject copy;try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){if(in==null)throw new IOException();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>262144)throw new IOException();out.write(b,0,n);}copy=new JSONObject(out.toString("UTF-8"));}if(copy.getInt("format")!=1)throw new JSONException("Format");JSONArray a=copy.getJSONArray("addresses");if(a.length()>100)throw new JSONException("Too many addresses");JSONArray validated=new JSONArray();for(int i=0;i<a.length();i++)validated.put(safeAddress(a.getJSONObject(i)));new AlertDialog.Builder(this).setTitle("Імпорт резервної копії").setMessage("Адрес: "+validated.length()+". Дублікати пропустимо, наявні адреси не буде видалено. Налаштування оформлення буде відновлено.").setNegativeButton("Скасувати",null).setPositiveButton("Імпортувати",(d,w)->mergeBackup(copy,validated)).show();}catch(Exception e){Toast.makeText(this,"Некоректна резервна копія",Toast.LENGTH_LONG).show();}}}
 private void mergeBackup(JSONObject copy,JSONArray rows){try{for(int i=0;i<rows.length();i++){JSONObject item=rows.getJSONObject(i);boolean duplicate=false;for(int j=0;j<addresses.length();j++){JSONObject a=addresses.optJSONObject(j);if(a!=null&&a.optString("region").equals(item.optString("region"))&&a.optString("group").equals(item.optString("group"))&&a.optString("address").equals(item.optString("address"))){duplicate=true;break;}}if(!duplicate&&addresses.length()<100){item.put("pinned",false);addresses.put(item);}}String theme=copy.optString("theme","dark");if(!Arrays.asList("dark","light","amoled","system").contains(theme))theme="dark";int a=copy.optInt("accent",AMBER);if(!Arrays.asList(AMBER,0xffffa26d,0xff83b9ff,0xff70ef8e,0xffb5a1ff).contains(a))a=AMBER;prefs.edit().putString("theme",theme).putInt("accent",a).putBoolean("snow",copy.optBoolean("snow",true)).putBoolean("autoUpdates",copy.optBoolean("autoUpdates",true)).apply();if(selected<0&&addresses.length()>0)selectAddress(0);else persist();recreate();}catch(Exception ignored){}}
 private void reliabilitySettings(){sheet("З’єднання та економія","Налаштування фонових запитів і діагностика",l->{
  add(l,text("Економія мобільного інтернету",17,TEXT,true),8);add(l,text("Рідші перевірки, резервні джерела та великі оновлення лише через Wi-Fi.",13,DIM,false),4);Toggle traffic=alertSwitch("Економія трафіку",Reliability.dataSaver(this));traffic.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("dataSaver",on).apply();Alerts.configure(this,true);});add(l,traffic,6);
  add(l,text("Режим енергоспоживання",17,TEXT,true),14);String[] modeIds={"normal","economy","auto"},modeNames={"Звичайний","Економний","Автоматичний"};android.widget.RadioGroup modes=new android.widget.RadioGroup(this);String chosenMode=Reliability.powerMode(this);for(int i=0;i<modeIds.length;i++){android.widget.RadioButton rb=new android.widget.RadioButton(this);rb.setText(modeNames[i]);rb.setTextColor(fg(TEXT));rb.setId(1500+i);modes.addView(rb);if(modeIds[i].equals(chosenMode))modes.check(rb.getId());}modes.setOnCheckedChangeListener((view,id)->{int pos=id-1500;if(pos<0||pos>=modeIds.length)return;prefs.edit().putString("powerMode150",modeIds[pos]).apply();Alerts.configure(this,true);PushSync.schedule(this,true);if(snowOverlay!=null)snowOverlay.invalidate();});add(l,modes,6);add(l,text("Економний режим рідше оновлює дані та вимикає необов’язкові анімації. Фонові сповіщення можуть затримуватися.",12,DIM,false),4);
  Toggle fast=alertSwitch("Швидке оновлення графіків",prefs.getBoolean("fastRevision",true));fast.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("fastRevision",on).apply();PushSync.schedule(this,true);});add(l,fast,8);add(l,text("Для сигналів Firebase передаються регіони, підчерги та токен доставки; без точних адрес. Можна вимкнути.",12,DIM,false),5);
  add(l,text("Діагностика API",17,TEXT,true),14);TextView status=text(Reliability.describe(prefs.getString("apiDiagnostic","")),14,DIM,false);add(l,status,6);add(l,sheetButton("Перевірити з’єднання",true,()->{status.setText("Перевіряємо…");executor.execute(()->{String code;try{Reliability.fetch(this,region);code="ok";}catch(Exception e){code=Reliability.reason(e);}Reliability.diagnostic(this,code);final String value=code;runOnUiThread(()->{if(!isDestroyed())status.setText(Reliability.describe(value));});});}),8);
  add(l,text("Резервне джерело: "+(mirrorInfo(region)==null?"не налаштовано для цього оператора":mirrorInfo(region)[2]),13,DIM,false),10);
 });}
 private void checkUpdate(){Updates.check(this,executor,true);}
 Dialog updatePrompt126(String title,String msg,String positive,Runnable yes,String negative,Runnable no){
  final Dialog[] dialog=new Dialog[1];dialog[0]=sheet(title,msg,l->{if(positive!=null)add(l,sheetButton(positive,true,()->{dialog[0].dismiss();if(yes!=null)yes.run();}),12);if(negative!=null)add(l,sheetButton(negative,false,()->{dialog[0].dismiss();if(no!=null)no.run();}),6);});return dialog[0];
 }
 private Dialog updateOffer132;boolean updateVisible132(){return foreground&&!isFinishing()&&!isDestroyed();}boolean updateOfferOpen132(){return updateOffer132!=null&&updateOffer132.isShowing();}
 void updateOffer127(String title,String subtitle,String notes,String button,Runnable yes){if(!updateVisible132()||updateOfferOpen132())return;final Dialog[] ref=new Dialog[1];ref[0]=sheet(title,subtitle,l->{add(l,sheetButton(button,true,()->{ref[0].dismiss();yes.run();}),10);add(l,sheetButton("Пізніше",false,()->ref[0].dismiss()),6);if(!notes.trim().isEmpty()){add(l,text("ЩО НОВОГО",12,DIM,true),14);add(l,text(notes,14,TEXT,false),5);}});updateOffer132=ref[0];ref[0].setOnDismissListener(dialog->{if(updateOffer132==ref[0])updateOffer132=null;});}
 Dialog updateProgress126(String title,android.widget.LinearLayout progress,Runnable cancel){final Dialog[] dialog=new Dialog[1];dialog[0]=sheet(title,"",l->{for(int i=0;i<progress.getChildCount();i++){View child=progress.getChildAt(i);if(child instanceof TextView)((TextView)child).setTextColor(fg(TEXT));if(child instanceof ProgressBar)((ProgressBar)child).setProgressTintList(android.content.res.ColorStateList.valueOf(accent()));}add(l,progress,8);add(l,sheetButton("Скасувати",false,()->{cancel.run();dialog[0].dismiss();}),8);});return dialog[0];}

 private String installation(String key){String value=prefs.getString(key,"");if(!value.matches("[a-f0-9]{32}")){value=UUID.randomUUID().toString().replace("-","");prefs.edit().putString(key,value).apply();}return value;}
 private JSONObject apiPost(String path,JSONObject body)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(LAMPO_API+path).openConnection();try{ApiAuth.apply(this,c);c.setConnectTimeout(8000);c.setReadTimeout(12000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}if(c.getResponseCode()!=200)throw new Reliability.HttpError(c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>65536)throw new IOException("Large response");out.write(buf,0,n);}return new JSONObject(out.toString("UTF-8"));}}finally{c.disconnect();}}
 private boolean usageNoticeOpen=false;
 private boolean usageEnabled(){return prefs.getBoolean("telemetryNoticeSeen",false)&&prefs.getBoolean("telemetry",true);}
 private void explainUsage(){if(prefs.getBoolean("telemetryNoticeSeen",false)||usageNoticeOpen||isFinishing()||isDestroyed())return;if(prefs.contains("telemetry")){prefs.edit().putBoolean("telemetryNoticeSeen",true).apply();return;}usageNoticeOpen=true;Dialog d=updatePrompt126("Статистика використання","Щоб покращувати ЛампоСвіт, ми підраховуємо активні установки. За замовчуванням увімкнено передачу випадкового ідентифікатора установки та версії застосунку. Адреси, координати й історію дій не збираємо. Вимкнути статистику можна зараз або в налаштуваннях.","Продовжити",()->{prefs.edit().putBoolean("telemetry",true).putBoolean("telemetryNoticeSeen",true).apply();sendUsage();if(tab==2)render();},"Вимкнути",()->{prefs.edit().putBoolean("telemetry",false).putBoolean("telemetryNoticeSeen",true).apply();if(tab==2)render();});d.setOnDismissListener(dialog->usageNoticeOpen=false);}
 private void withdrawUsage(){String id=prefs.getString("telemetryId","");if(id.isEmpty())return;executor.execute(()->{try{apiPost("/usage/remove",new JSONObject().put("id",id));if(!usageEnabled())prefs.edit().remove("telemetryId").apply();}catch(Exception ignored){}});}
 private void sendUsage(){if(!usageEnabled()){if(prefs.getBoolean("telemetryNoticeSeen",false)&&prefs.contains("telemetryId"))withdrawUsage();return;}String id=installation("telemetryId");executor.execute(()->{try{if(usageEnabled())apiPost("/usage",new JSONObject().put("id",id).put("version",versionName()));}catch(Exception ignored){}});}
 private final ExecutorService reportsWorker=Executors.newSingleThreadExecutor();
 private final Map<String,JSONObject> reportCache=new HashMap<>();
 private final Map<String,Long> reportChecked=new HashMap<>();
 private final Set<String> reportPending=new HashSet<>();
 private final Set<String> reportStale125=new HashSet<>();
 private LinearLayout reportCardView,reportHead8,reportControls8;
 private TextView reportFold8;
 private String reportExpanded8="";
 private boolean reportAtBottom8=false;
 private JSONObject currentReport8(String key){JSONObject j=reportCache.get(key);if(j==null||j.optBoolean("failed"))return j;long now=System.currentTimeMillis()/1000;long expires=j.optLong("myExpiresAt",j.optLong("myUpdated",0)+1800),period=j.optLong("periodExpiresAt",0);if((period>0&&period<=now)||(!j.optString("myState").isEmpty()&&expires<=now)){reportCache.remove(key);reportChecked.remove(key);if(reportExpanded8.equals(key))reportExpanded8="";return null;}return j;}
 private void placeReport8(boolean animate){if(root==null||reportCardView==null||reportCardKey.isEmpty()||reportCardView.getParent()!=root)return;JSONObject j=currentReport8(reportCardKey);boolean voted=j!=null&&!j.optBoolean("failed")&&!j.optString("myState").isEmpty();int at=root.indexOfChild(reportCardView);if(voted){if(at!=root.getChildCount()-1){if(animate&&Motion.enabled(this))android.transition.TransitionManager.beginDelayedTransition(root,new android.transition.AutoTransition().setDuration(240));ViewGroup.LayoutParams lp=reportCardView.getLayoutParams();root.removeView(reportCardView);root.addView(reportCardView,lp);}reportAtBottom8=true;}else if(reportAtBottom8){reportAtBottom8=false;handler.post(()->{if(!isDestroyed()&&!isFinishing()&&tab==0&&reportCardView!=null&&reportCardView.getParent()==root)render();});}}
 private String voteTitle8(String label,JSONObject j,String key){return label+"  \uFFFC "+(j!=null&&!j.optBoolean("failed")&&j.has(key)&&!j.isNull(key)&&j.optInt(key,-1)>=0?String.valueOf(j.optInt(key)):"—");}
 private CharSequence voteSpan8(String title,int ink){int at=title.indexOf('\uFFFC');if(at<0)return title;android.text.SpannableString out=new android.text.SpannableString(title);int size=dp(13);android.graphics.drawable.Drawable icon=new android.graphics.drawable.Drawable(){final android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);public void draw(android.graphics.Canvas canvas){android.graphics.Rect b=getBounds();canvas.save();canvas.translate(b.left,b.top);canvas.scale(b.width()/24f,b.height()/24f);p.setColor(ink);p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(2);p.setStrokeCap(android.graphics.Paint.Cap.ROUND);canvas.drawCircle(12,7,3,p);canvas.drawArc(5,12,19,26,180,180,false,p);canvas.restore();}public void setAlpha(int a){p.setAlpha(a);}public void setColorFilter(android.graphics.ColorFilter f){p.setColorFilter(f);}public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}};icon.setBounds(0,0,size,size);out.setSpan(new android.text.style.ImageSpan(icon,android.text.style.ImageSpan.ALIGN_BASELINE),at,at+1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);return out;}

 private TextView reportSummary,reportOn,reportOff,reportDetailSummary,reportDetailOn,reportDetailOff,reportDetailClear;private String reportDetailKey="";
 private String reportCardKey="";
 private String reportKey(String r,String g){return r+"|"+g;}
 private String reportMessage(JSONObject j){
  if(j==null)return "Завантаження повідомлень…";
  if(j.optBoolean("failed"))return Reliability.describe(j.optString("reason"));
  if(!j.optBoolean("enough"))return "Менше 3 активних повідомлень. Голоси не є офіційними даними.";
  int scheduled=j.optInt("scheduledState");String msg=scheduled==Schedule.OFF?j.optInt("on")+" повідомили, що світло є попри графік.":scheduled==Schedule.ON?j.optInt("off")+" повідомили про відсутність світла попри графік.":"За повідомленнями користувачів.";
  long stamp=j.optLong("lastUpdated",0);if(stamp>0)msg+=" · "+Instant.ofEpochSecond(stamp).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));return msg;
 }
 private String compactReport(JSONObject j){if(j==null)return "Перевіряємо голоси…";if(j.optBoolean("failed"))return "Не вдалося оновити голоси";String mine=j.optString("myState");if(!j.optBoolean("enough"))return mine.isEmpty()?"Поки менше 3 повідомлень":"Твій голос: "+("on".equals(mine)?"є світло":"немає світла");return (mine.isEmpty()?"Повідомлення спільноти":"Твій голос: "+("on".equals(mine)?"є":"немає"))+" · "+j.optInt("on")+" є / "+j.optInt("off")+" немає";}
 private void paintVote(TextView view,String title,int state,boolean selected,boolean pending){String signature=title+"|"+selected+"|"+pending;if(signature.equals(view.getTag()))return;view.setTag(signature);GradientDrawable bg=shape(selected?tint(state):0xff292b32,12);if(selected)bg.setStroke(dp(1),scheduleInk(state));view.setBackground(bg);view.setText(voteSpan8(title,fg(color(state))));view.setTextColor(fg(color(state)));view.setSelected(selected);view.setEnabled(!pending);view.setContentDescription(title+(selected?", твій голос. Повторне натискання скасовує":""));view.animate().cancel();if(Motion.enabled(this))view.animate().alpha(pending?.55f:1f).setDuration(140).start();else view.setAlpha(pending?.55f:1f);}
 private void updateReportCard(String key){
  JSONObject j=currentReport8(key);boolean ok=j!=null&&!j.optBoolean("failed")&&j.optBoolean("enough");String own=j==null?"":j.optString("myState");boolean pending=reportPending.contains(key);
  if(key.equals(reportCardKey)&&reportSummary!=null){
   paintVote(reportOn,voteTitle8("Є світло",j,"on"),Schedule.ON,"on".equals(own),pending);paintVote(reportOff,voteTitle8("Немає",j,"off"),Schedule.OFF,"off".equals(own),pending);
   setTextIfDifferent(reportSummary,compactReport(j)+trustLabel(j)+(reportStale125.contains(key)?" · Не оновлено":""));
   boolean folded=!own.isEmpty()&&!key.equals(reportExpanded8);boolean was=reportFold8.getVisibility()==View.VISIBLE;
   if(was!=folded&&reportCardView.getParent()==root&&Motion.enabled(this))android.transition.TransitionManager.beginDelayedTransition(root,new android.transition.AutoTransition().setDuration(240));
   reportFold8.setVisibility(folded?View.VISIBLE:View.GONE);reportHead8.setVisibility(folded?View.GONE:View.VISIBLE);reportControls8.setVisibility(folded?View.GONE:View.VISIBLE);reportSummary.setVisibility(folded?View.GONE:View.VISIBLE);
   if(folded){String label="Твій голос: "+("on".equals(own)?"є світло":"немає");long e=j.optLong("myExpiresAt",0);if(e>0)label+="  ·  до "+Instant.ofEpochSecond(e).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));reportFold8.setText(label+(reportStale125.contains(key)?" · Не оновлено":"")+"  ⌄");}
   if(own.isEmpty()&&key.equals(reportExpanded8))reportExpanded8="";
   placeReport8(was!=folded);
  }
  if(key.equals(reportDetailKey)&&reportDetailSummary!=null){
   paintVote(reportDetailOn,voteTitle8("Є світло",j,"on"),Schedule.ON,"on".equals(own),pending);paintVote(reportDetailOff,voteTitle8("Немає",j,"off"),Schedule.OFF,"off".equals(own),pending);
   setTextIfDifferent(reportDetailSummary,reportMessage(j)+trustLabel(j)+(reportStale125.contains(key)?" · Не оновлено":""));reportDetailClear.setEnabled(!pending&&!own.isEmpty());reportDetailClear.setAlpha(reportDetailClear.isEnabled()?1f:.4f);
  }
 }
 private void vote(String r,String g,String state){JSONObject previous=currentReport8(reportKey(r,g));loadReports(r,g,previous!=null&&!previous.optBoolean("failed")&&state.equals(previous.optString("myState"))?"clear":state,true);}
 private void loadReports(String r,String g,String state,boolean force){
  String key=reportKey(r,g);long now=SystemClock.elapsedRealtime();if(reportPending.contains(key)||(!force&&now-reportChecked.getOrDefault(key,-120000L)<(Reliability.saver(this)||Reliability.dataSaver(this)?180000:60000)))return;
  reportPending.add(key);updateReportCard(key);String token=installation("reportId");
  reportsWorker.execute(()->{JSONObject result;try{result=apiPost("/reports",new JSONObject().put("region",r).put("group",g).put("token",token).put("state",state));}catch(Exception e){result=new JSONObject();try{result.put("failed",true).put("reason",Reliability.reason(e));}catch(Exception ignored){}}final JSONObject value=result;runOnUiThread(()->{if(isDestroyed())return;reportPending.remove(key);reportChecked.put(key,SystemClock.elapsedRealtime());if(reportCache.size()>100){reportCache.clear();reportChecked.clear();}if(value.optBoolean("failed")){reportStale125.add(key);}else reportStale125.remove(key);if(!value.optBoolean("failed")||!reportCache.containsKey(key))reportCache.put(key,value);if(!state.equals("read")&&!value.optBoolean("failed"))reportExpanded8="";updateReportCard(key);if(!value.optBoolean("failed")){if(state.equals("clear"))prefs.edit().remove("communityVote_"+key).remove("communityVoteState_"+key).apply();CommunityAlerts.observe(this,r,g,value);}if(!state.equals("read"))Toast.makeText(this,value.optBoolean("failed")?"Не вдалося надіслати повідомлення":state.equals("clear")?"Голос скасовано":"Повідомлення враховано",Toast.LENGTH_SHORT).show();});});
 }
 private void communityCard(JSONObject entry){
  String r=entry.optString("region"),g=entry.optString("group"),key=reportKey(r,g);reportCardKey=key;reportCardView=panel();reportCardView.setPadding(dp(12),dp(9),dp(12),dp(10));reportAtBottom8=false;
   reportFold8=text("Твій голос",13,TEXT,true);reportFold8.setMinHeight(dp(48));reportFold8.setGravity(Gravity.CENTER_VERTICAL);reportFold8.setVisibility(View.GONE);reportFold8.setOnClickListener(v->{reportExpanded8=key;updateReportCard(key);});add(reportCardView,reportFold8,0);
  LinearLayout head=row();reportHead8=head;weighted(head,text("Є світло зараз?",15,TEXT,true),0);TextView detail=text("Деталі ›",12,AMBER,true);detail.setGravity(Gravity.CENTER);detail.setMinHeight(dp(48));detail.setPadding(dp(8),0,0,0);detail.setOnClickListener(v->community(entry));head.addView(detail,new LinearLayout.LayoutParams(-2,-2));add(reportCardView,head,0);
  LinearLayout controls=row();reportControls8=controls;reportOn=action("Є світло",()->vote(r,g,"on"));reportOff=action("Немає",()->vote(r,g,"off"));for(TextView v:new TextView[]{reportOn,reportOff}){v.setMinHeight(dp(48));v.setPadding(dp(7),dp(8),dp(7),dp(8));v.setTextSize(13);}
  weighted(controls,reportOn,0);weighted(controls,reportOff,6);add(reportCardView,controls,0);reportSummary=text("",11,DIM,false);reportSummary.setMaxLines(1);reportSummary.setEllipsize(android.text.TextUtils.TruncateAt.END);add(reportCardView,reportSummary,6);add(reportCardView,action("Історія голосів ›",()->voteHistory126(entry)),4);add(root,reportCardView,9);
  currentReport8(key);updateReportCard(key);loadReports(r,g,"read",true);
 }
 private void voteHistory126(JSONObject entry){
  String r=entry.optString("region"),g=entry.optString("group"),key=reportKey(r,g);
  sheet("Історія голосів",regionName(r)+" · Підчерга "+g.replace("GPV",""),l->{
   add(l,text("Анонімні підсумки за 15 хвилин за останню добу. Голоси стосуються підчерги, не окремого будинку.",13,DIM,false),5);
   LinearLayout rows=column();add(l,rows,8);final JSONObject[] last={reportCache.get(key)};
   java.util.function.Consumer<JSONObject> draw=j->{rows.removeAllViews();if(j==null||j.optBoolean("failed")){add(rows,text("Немає даних. Спробуй оновити.",14,DIM,false),5);return;}
    long mine=j.optLong("myUpdated",0);if(mine>0&&j.optLong("myExpiresAt",mine+1800)>System.currentTimeMillis()/1000&&!j.optString("myState").isEmpty()){add(rows,text("Твій активний голос: "+("on".equals(j.optString("myState"))?"є світло":"немає світла")+" · "+Instant.ofEpochSecond(mine).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm")),13,TEXT,true),5);}
    JSONArray history=j.optJSONArray("history");if(history==null){add(rows,text("Потрібне оновлення сервера.",13,AMBER,false),6);return;}if(history.length()==0)add(rows,text("Поки немає достатньо голосів для історії. Показуємо завершені проміжки з щонайменше 3 голосами.",13,DIM,false),6);
    for(int i=0;i<history.length();i++){JSONObject item=history.optJSONObject(i);if(item==null||item.optLong("from",0)<=0)continue;LinearLayout line=panel();String start=Instant.ofEpochSecond(item.optLong("from")).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm")),end=Instant.ofEpochSecond(item.optLong("to")).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));add(line,text(start+"–"+end,14,TEXT,true),0);LinearLayout counts=row();weighted(counts,text("Є світло · "+item.optInt("on"),15,GREEN,true),0);weighted(counts,text("Немає · "+item.optInt("off"),15,RED,true),6);add(line,counts,6);add(rows,line,5);}
   };
   TextView reload=sheetButton("Оновити",false,()->{});add(l,reload,8);Runnable refresh=()->{if(!reload.isEnabled())return;reload.setEnabled(false);reload.setText("Оновлення…");reportsWorker.execute(()->{JSONObject value;try{value=apiPost("/reports",new JSONObject().put("region",r).put("group",g).put("token",installation("reportId")).put("state","read"));}catch(Exception ex){value=null;}final JSONObject result=value;runOnUiThread(()->{if(isDestroyed())return;reload.setEnabled(true);reload.setText("Оновити");if(!rows.isAttachedToWindow())return;if(result!=null&&!result.optBoolean("failed"))last[0]=result;draw.accept(last[0]);if(result==null||result.optBoolean("failed"))add(rows,text("Не вдалося оновити. Показано останні доступні дані.",12,AMBER,false),5);});});};reload.setOnClickListener(v->refresh.run());draw.accept(last[0]);rows.post(refresh);
  });
 }
 private void community(JSONObject entry){
  String r=entry.optString("region"),g=entry.optString("group"),key=reportKey(r,g);reportDetailKey=key;
  Dialog dialog=sheet("Є світло зараз?","За повідомленнями спільноти · підчерга "+g.replace("GPV",""),l->{
   reportDetailSummary=text("Завантаження…",14,DIM,false);add(l,reportDetailSummary,12);
   LinearLayout controls=row();reportDetailOn=action("Є світло",()->vote(r,g,"on"));reportDetailOff=action("Немає",()->vote(r,g,"off"));weighted(controls,reportDetailOn,0);weighted(controls,reportDetailOff,8);add(l,controls,12);
   reportDetailClear=sheetButton("Скасувати мій голос",false,()->loadReports(r,g,"clear",true));add(l,reportDetailClear,8);add(l,sheetButton("Історія голосів",false,()->voteHistory126(entry)),6);
   add(l,text("Голоси стосуються підчерги, а не окремого будинку. Вони не змінюють офіційний графік.",12,DIM,false),10);add(l,sheetButton("Статус будинку",false,()->houseStatus(entry)),8);
   updateReportCard(key);loadReports(r,g,"read",false);
  });dialog.setOnDismissListener(d->{if(key.equals(reportDetailKey)){reportDetailKey="";reportDetailSummary=null;reportDetailOn=null;reportDetailOff=null;reportDetailClear=null;}});
 }
 private final BroadcastReceiver cacheEvents=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){String id=i.getStringExtra("region");if(id!=null){if(id.equals(region))loadCache(id);if(id.equals(region)||overview())refreshHome();}if(id!=null&&plannerRefresh150!=null)plannerRefresh150.run();}};
 private android.net.ConnectivityManager.NetworkCallback networkCallback;
 private boolean watchingNetwork=false,offlineSeen=false;private long lastReconnect=0;
 private final Runnable networkRefresh=()->{if(!isDestroyed()&&!isFinishing()&&watchingNetwork&&Reliability.validatedInternet127(this)){long now=SystemClock.elapsedRealtime();if(now-lastReconnect<30000&&lastReconnect>0){handler.postDelayed(networkRefreshSafe(),30000-(now-lastReconnect));return;}lastReconnect=now;lastAttempt=0;offlineSeen=false;refreshHome();refresh(false,false);Alerts.configure(this,true);Alerts.status(this);}};
 private Runnable networkRefreshSafe(){return networkRefresh;}
 private void watchNetwork(){if(watchingNetwork)return;try{if(Build.VERSION.SDK_INT>=33)registerReceiver(cacheEvents,new IntentFilter(Reliability.ACTION),Context.RECEIVER_NOT_EXPORTED);else registerReceiver(cacheEvents,new IntentFilter(Reliability.ACTION));watchingNetwork=true;offlineSeen=!Reliability.validatedInternet127(this);android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);if(cm!=null){networkCallback=new android.net.ConnectivityManager.NetworkCallback(){@Override public void onLost(android.net.Network n){handler.post(()->{if(watchingNetwork){offlineSeen=!Reliability.validatedInternet127(MainActivity.this);refreshHome();Alerts.status(MainActivity.this);}});}@Override public void onAvailable(android.net.Network n){handler.post(()->{if(watchingNetwork&&offlineSeen){handler.removeCallbacks(networkRefresh);handler.postDelayed(networkRefresh,2500);}});}@Override public void onCapabilitiesChanged(android.net.Network n,android.net.NetworkCapabilities caps){handler.post(()->{if(!watchingNetwork)return;boolean nowOffline=!Reliability.validatedInternet127(MainActivity.this);if(nowOffline!=offlineSeen){offlineSeen=nowOffline;refreshHome();Alerts.status(MainActivity.this);if(!nowOffline){handler.removeCallbacks(networkRefresh);handler.postDelayed(networkRefresh,2500);}}});}};cm.registerDefaultNetworkCallback(networkCallback);}}catch(Exception ignored){}}
 private void stopNetwork(){handler.removeCallbacks(networkRefresh);if(watchingNetwork){try{unregisterReceiver(cacheEvents);}catch(Exception ignored){}watchingNetwork=false;}if(networkCallback!=null){try{getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(networkCallback);}catch(Exception ignored){}networkCallback=null;}}
 private void refresh(boolean manual,boolean direct){
  if(group.isEmpty()||busy||!RefreshPolicy132.due(lastAttempt,System.currentTimeMillis(),manual?15000:Reliability.poll(this)))return;
  if(overview())refreshOverview(manual);
  if(!Reliability.validatedInternet127(this)){offlineSeen=true;lastAttempt=System.currentTimeMillis();message="Немає інтернету. Збережений графік може бути застарілим.";Reliability.diagnostic(this,"network");refreshHome();return;}
  busy=true;refreshStarted=SystemClock.elapsedRealtime();showRefreshProgress=manual||fetched==0;handler.removeCallbacks(progressTimeout);if(showRefreshProgress)handler.postDelayed(progressTimeout,12000);lastAttempt=System.currentTimeMillis();message="";updateMetadata();final String id=region;final JSONObject previous=data;
  scheduleExecutor.execute(()->{JSONObject result=null;String origin="",failure="",diagnostic="ok";long verified=0;
   try{
   try{Reliability.Result remote=Reliability.fetch(this,id);JSONObject j=remote.data;boolean correct=regionIndex(id)>=4||"dtek-mirror".equals(j.optString("sourceKind"));if(correct&&(previous==null||!today(previous)||stamp(j)>=stamp(previous))){Alerts.accept(this,id,j,remote.checked,remote.etag);result=compact(j);verified=remote.checked;origin=j.optString("source","Lampo API");if(!"current".equals(Reliability.freshness(j,id,verified,System.currentTimeMillis()))&&!Reliability.suspended(j))diagnostic="invalid";}else diagnostic="invalid";
   }catch(Exception e){diagnostic=Reliability.reason(e);}
   // Only the established same-operator mirror is allowed as fallback; never guess another region.
   if((result==null||(!"current".equals(Reliability.freshness(result,id,verified,System.currentTimeMillis()))&&!Reliability.suspended(result)))&&!(Reliability.dataSaver(this)&&Reliability.metered(this))){
    String[] mirror=mirrorInfo(id);
    if(mirror!=null)try{JSONObject j=new JSONObject(download(mirror[0],2*1024*1024));if("chernivtsi".equals(mirror[1]))j=chernivtsiData(j);if(!usable(j,mirror[1])||!today(j)||stamp(j)<=0||stamp(j)>System.currentTimeMillis()+300000)throw new JSONException("Invalid mirror");JSONObject st=j.optJSONObject("lastUpdateStatus");if(st!=null&&(!st.optBoolean("ok",true)||"error".equalsIgnoreCase(st.optString("status"))))throw new JSONException("Failed mirror");if(previous!=null&&today(previous)&&stamp(j)<stamp(previous))throw new JSONException("Older mirror");if(result!=null&&stamp(j)<stamp(result))throw new JSONException("Older mirror");j.put("regionId",id);validateMirror(j,id);result=compact(j);verified=System.currentTimeMillis();origin=mirror[2];}catch(Exception ignored){}
   }
   if(result==null)failure="Не вдалося перевірити графік. Показуємо збережені дані.";else if(!"current".equals(Reliability.freshness(result,id,verified,System.currentTimeMillis()))&&!Reliability.suspended(result))failure="Дані джерела не підтверджені як актуальні.";
   if(result!=null&&"current".equals(Reliability.freshness(result,id,verified,System.currentTimeMillis())))HistoryStore.record(this,id,result);Reliability.diagnostic(this,diagnostic);
   }catch(Exception error){failure="Не вдалося оновити графік. Показуємо збережені дані.";}
   finally{final JSONObject r=result;final String o=origin,m=failure;final long at=verified;
   runOnUiThread(()->{if(isDestroyed())return;busy=false;showRefreshProgress=false;handler.removeCallbacks(progressTimeout);updateMetadata();if(r!=null){storeCache(id,r,o,at);ScheduleWidget.refresh(this);}if(region.equals(id)){loadCache(id);message="current".equals(Reliability.freshness(data,region,fetched,System.currentTimeMillis()))?"":m;refreshHome();}else{lastAttempt=0;refresh(false,false);}if(plannerRefresh150!=null)plannerRefresh150.run();});}

  });
 }
 private String download(String endpoint,int max)throws Exception{return HttpTransport.download(this,endpoint,max);}

 private boolean addressDetail=false,renderedOverview=false;
 private GlassBackdrop glassBackdrop;
 private int pendingOnboarding=-1;
 private final AddressSchedules addressSchedules=new AddressSchedules();
 private boolean overview(){return tab==0&&addresses.length()>1&&!addressDetail;}
 private void refreshOverview(boolean manual){if(!overview())return;addressSchedules.refresh(this,addresses,region,manual,()->runOnUiThread(()->{if(!isDestroyed()&&overview())refreshHome();}));}
 private void headerAction(LinearLayout header,String glyph,String label,Runnable click){FrameLayout hit=new FrameLayout(this);Glyph icon=new Glyph(this,theme,glyph,glyph.equals("plus")?AMBER:TEXT);hit.addView(icon,new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));if(glyph.equals("plus")){GradientDrawable bg=shape(PANEL,14);bg.setStroke(dp(1),accent());hit.setBackground(bg);}hit.setContentDescription(label);hit.setFocusable(true);hit.setOnClickListener(v->click.run());fixed(header,hit,48,48,4);}
 private String overviewKey(){ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);StringBuilder k=new StringBuilder(now.toLocalDate().toString()).append('|').append(now.getHour()*2+now.getMinute()/30).append('|').append(Reliability.validatedInternet127(this));for(int i:placeOrder()){JSONObject p=addresses.optJSONObject(i);String r=p.optString("region","kyiv-region"),g=p.optString("group");AddressSchedules.Snapshot s=AddressSchedules.read(this,r);k.append('|').append(p.toString()).append('|').append(Reliability.freshness(s.data,r,s.checked,System.currentTimeMillis())).append('|').append(Arrays.toString(ScheduleData.slots(s.data,g,now.toLocalDate()))).append('|').append(Arrays.toString(ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1))));}return k.toString();}
 private void renderOverview(){boolean offline=!Reliability.validatedInternet127(this);if(offline){LinearLayout warning=panel();warning.setBackground(shape(0xff393324,14));add(warning,text("Немає інтернету. Зміни графіка можуть надійти із затримкою.",13,AMBER,true),0);add(root,warning,10);}ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int at=now.getHour()*2+now.getMinute()/30;Map<String,AddressSchedules.Snapshot> snapshots=new HashMap<>();for(int index:placeOrder()){JSONObject p=addresses.optJSONObject(index);if(p==null)continue;String r=p.optString("region","kyiv-region"),g=p.optString("group");AddressSchedules.Snapshot s=snapshots.get(r);if(s==null){s=AddressSchedules.read(this,r);snapshots.put(r,s);}String f=Reliability.freshness(s.data,r,s.checked,System.currentTimeMillis());int[] today=ScheduleData.slots(s.data,g,now.toLocalDate()),tomorrow=ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1));boolean current="current".equals(f)&&!offline&&!Reliability.suspended(s.data);boolean cached=!current&&Reliability.showSaved131(s.data,r,today);boolean suspended=Reliability.suspended(s.data);int state=(current||cached&&!suspended)?today[at]:Schedule.UNKNOWN;String display=cached?(suspended?"cached-suspended":"cached"):f;AddressCard card=new AddressCard(this,theme,placeName(p),g.replace("GPV",""),placeIcon(p),placeColor(p),state,display,cached?AddressPreview.cachedIntervals(today,tomorrow,at,!suspended):AddressPreview.intervals(today,tomorrow,at,current),()->{addressDetail=true;selectAddress(index);},()->placeActions(index));add(root,card,10);}
  add(root,text("За графіками операторів",11,DIM,false),9);add(root,action("Спільні години зі світлом",this::planning),9);
 }
 private void notificationHint(int index){int count=addresses.length();JSONObject place=addresses.optJSONObject(index);if(place==null||isDestroyed()||isFinishing())return;String key="notificationHint"+count;if((count!=1&&count!=2)||prefs.getBoolean(key,false)){requestDefaultPermission();return;}prefs.edit().putBoolean(key,true).apply();String msg="Для нової адреси увімкнено нагадування за 30 хв до відключення, зміни графіка, скасування відключень, графік на завтра та нагадування про заряджання пристроїв. "+(prefs.getBoolean("ongoing",true)?"Постійний статус закріпленої адреси показуватиметься у сповіщеннях. ":"")+(count==1?"Налаштуй їх через дзвіночок.":"Для кожної адреси налаштування окремі. Відкрий потрібну адресу й натисни дзвіночок.")+(Alerts.allowed(this)?"":" Потрібен дозвіл Android.");updatePrompt126("Сповіщення",msg,"Налаштувати",()->notificationSettings(index),"Зрозуміло",this::requestDefaultPermission);}
 @Override public void onBackPressed(){if(tab==1){tab=2;render();return;}if(tab==2||tab==3||addressDetail&&addresses.length()>1){tab=0;addressDetail=false;render();refreshOverview(false);return;}super.onBackPressed();}

 private void applyGlassBackground(){boolean translucent=theme.translucent();if(translucent){if(glassBackdrop==null)glassBackdrop=new GlassBackdrop(this,theme);if(glassBackdrop.getParent()==null)pageFrame.addView(glassBackdrop,0,new FrameLayout.LayoutParams(-1,-1));shellFrame.setBackgroundColor(android.graphics.Color.TRANSPARENT);scroll.setBackgroundColor(android.graphics.Color.TRANSPARENT);}else{if(glassBackdrop!=null&&glassBackdrop.getParent()==pageFrame)pageFrame.removeView(glassBackdrop);shellFrame.setBackgroundColor(surface(BG));scroll.setBackgroundColor(surface(BG));}}
 private void renderAfterToggle(){final LinearLayout shown=root;handler.postDelayed(()->{if(!isDestroyed()&&!isFinishing()&&root==shown){navAppearance="";render();}},Motion.enabled(this)?260:0);}
 private void glassLink(LinearLayout parent,String icon,String name,String url){LinearLayout link=row();link.setMinimumHeight(dp(48));link.setPadding(dp(9),dp(4),dp(9),dp(4));fixed(link,new Glyph(this,theme,icon,0xff83b9ff),23,23,0);TextView label=text(name,14,0xff83b9ff,true);label.setPaintFlags(label.getPaintFlags()|android.graphics.Paint.UNDERLINE_TEXT_FLAG);weighted(link,label,9);link.addView(text("↗",16,0xff83b9ff,true));link.setContentDescription(name+", зовнішнє посилання");link.setOnClickListener(v->openLink(url));add(parent,link,4);}
 private void confirmGlass(Toggle toggle){
  Dialog d=new Dialog(this);LinearLayout body=column();body.setPadding(dp(20),dp(18),dp(20),dp(18));body.setBackground(theme.glassSurface(25));LinearLayout head=row();fixed(head,new Glyph(this,theme,"layers",AMBER),32,32,0);weighted(head,text("Скляний ефект (Beta)",21,TEXT,true),10);add(body,head,0);
  add(body,text("Це експериментальне оформлення з прозорими поверхнями, об’ємними відблисками та світлими краями. Можливі візуальні помилки.",14,TEXT,false),12);
  add(body,text("Знайшли помилку? Повідомте нас у Telegram або на сайті.",14,TEXT,false),10);
  glassLink(body,"telegram","Написати у Telegram","https://t.me/lamposvit?direct");glassLink(body,"globe","Перейти на сайт","https://lampo-svit.pp.ua/support");
  boolean[] accepted={false};LinearLayout buttons=row();TextView cancel=sheetButton("Скасувати",false,d::dismiss);TextView confirm=sheetButton("Я зрозумів (3 с)",true,()->{accepted[0]=true;prefs.edit().putBoolean("glassEffectBeta",true).apply();d.dismiss();renderAfterToggle();});confirm.setEnabled(false);confirm.setAlpha(.5f);weighted(buttons,cancel,0);weighted(buttons,confirm,8);add(body,buttons,14);
  ScrollView wrap=new ScrollView(this);wrap.addView(body,new FrameLayout.LayoutParams(-1,-2));d.setContentView(wrap);Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.CENTER);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams attrs=w.getAttributes();attrs.dimAmount=.55f;w.setAttributes(attrs);w.setWindowAnimations(Motion.enabled(this)?R.style.LampoSheetAnimation:0);}
  d.setOnDismissListener(dialog->{if(!accepted[0])toggle.setChecked(false);});Motion.wire(body);d.show();if(w!=null)w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(480)),-2);
  final long deadline=SystemClock.elapsedRealtime()+3000;handler.post(new Runnable(){public void run(){if(!d.isShowing()||isDestroyed())return;long left=deadline-SystemClock.elapsedRealtime();if(left<=0){confirm.setText("Я зрозумів");confirm.setEnabled(true);confirm.setAlpha(1f);}else{confirm.setText("Я зрозумів ("+((left+999)/1000)+" с)");handler.postDelayed(this,Math.min(left,250));}}});
 }

 private void recommendedNotifications123(){
  updatePrompt126("Рекомендовані сповіщення","Увімкнути постійний статус, зміни графіка, скасування відключень, графік на завтра та нагадування про заряджання для всіх адрес, де сповіщення вже дозволені? Адреси з вимкненими сповіщеннями залишаться без змін.","Увімкнути",()->{
   try{for(int i=0;i<addresses.length();i++){JSONObject entry=addresses.optJSONObject(i);if(entry==null||!Alerts.enabled(entry))continue;for(String key:new String[]{"notifyChanges","notifyCancel","notifyTomorrow","notifyCharge"})entry.put(key,true);}prefs.edit().putBoolean("ongoing",true).apply();persist();Alerts.configure(this,true);requestDefaultPermission();render();}catch(JSONException e){Toast.makeText(this,"Не вдалося зберегти налаштування",Toast.LENGTH_SHORT).show();}
  },"Скасувати",null);
 }
 private JSONObject applyNewAddressDefaults(JSONObject place)throws JSONException{
  // New addresses only. Do not overwrite a user's earlier choices or restored backup.
  return place.put("notify",true).put("notifyBefore",true).put("notifyMinutes",30).put("notifyLeads",new JSONArray().put(30)).put("notifyRestore",false).put("notifyChanges",true).put("notifyEmergency",false).put("notifyCancel",true).put("notifyTomorrow",true).put("notifyCharge",true).put("quiet",false);
 }
 private void requestDefaultPermission(){
  if(Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this)&&!prefs.getBoolean("defaultPermissionAsked093",false)){prefs.edit().putBoolean("defaultPermissionAsked093",true).apply();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);}
  else{Alerts.configure(this,true);Alerts.scan(this);}
 }
 private boolean handleWidget(Intent intent){
  String action=intent==null?null:intent.getAction();if("ua.lampa.app.PINNED_STATUS_OPEN".equals(action)){setIntent(new Intent(this,MainActivity.class));for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&p.optBoolean("pinned",false)){tab=0;addressDetail=true;selectAddress(i);return true;}}tab=0;addressDetail=false;render();return true;}if("ua.lampa.app.WIDGET_MULTI_OPEN".equals(action)){int id=intent.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,-1),position=intent.getIntExtra("position",-1);setIntent(new Intent(this,MainActivity.class));if(ScheduleWidget.multi(this,id)){List<Integer> rows=ScheduleWidget.multiIndices(this,id,addresses);if(position>=0&&position<rows.size()){tab=0;addressDetail=true;selectAddress(rows.get(position));}}return true;}if("ua.lampa.app.TILE_OPEN".equals(action)){setIntent(new Intent(this,MainActivity.class));int index=PowerTile.index(this);if(index>=0){tab=0;addressDetail=true;selectAddress(index);}return true;}if(!ScheduleWidget.OPEN.equals(action)&&!ScheduleWidget.BELL.equals(action))return false;
  int id=intent.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,-1);int index=ScheduleWidget.index(this,id,addresses);setIntent(new Intent(this,MainActivity.class));
  if(index<0){Toast.makeText(this,"Адреса віджета недоступна. Налаштуй віджет повторно.",Toast.LENGTH_LONG).show();return true;}
  tab=0;addressDetail=true;selectAddress(index);scroll.scrollTo(0,0);if(ScheduleWidget.BELL.equals(action))notificationSettings(index);return true;
 }
 private void widgetSettings(){
  sheet("Віджети Android","Затисни вільне місце робочого столу → Віджети → ЛампоСвіт. Обери 1×1, 2×2, 3×2, 2×3, 3×3 або «Кілька адрес». Розміри залежать від лаунчера.",l->{
   add(l,text("Кожен віджет має власну адресу. Натискання відкриває її графік. Якщо місця достатньо — показано оновлення, дзвіночок та налаштування.",14,DIM,false),10);
   for(int id:ScheduleWidget.ids(this)){int index=ScheduleWidget.index(this,id,addresses);JSONObject place=addresses.optJSONObject(index);add(l,sheetButton(place==null?"Обрати адресу віджета":placeName(place)+" · віджет "+id,false,()->startActivity(new Intent(this,WidgetConfig.class).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,id))),8);}
   add(l,text("Графік плановий, не фактичний стан. Android може відкладати фонові оновлення.",12,DIM,false),10);
  });
 }
 private void exactReminderSettings(){
  if(Build.VERSION.SDK_INT<31)return;android.app.AlarmManager m=getSystemService(android.app.AlarmManager.class);
  if(m!=null&&m.canScheduleExactAlarms()){updatePrompt126("Точні нагадування","Android дозволяє точні будильники. Доставка все одно залежить від актуальності графіка, дозволу сповіщень та системних обмежень.","Зрозуміло",null,null,null);return;}
  updatePrompt126("Точні нагадування","За бажанням дозволь точні будильники для нагадувань за графіком. Без цього Android може затримати сповіщення.","Налаштування",()->{try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){Toast.makeText(this,"Налаштування недоступні на цьому пристрої",Toast.LENGTH_LONG).show();}},"Скасувати",null);
 }
 private TextView liveWindow125,liveRemaining125;
 private void planningCard125(){LinearLayout card=panel();add(card,text("Найближче вікно зі світлом",16,TEXT,true),0);liveWindow125=text("",15,GREEN,true);add(card,liveWindow125,6);liveRemaining125=text("",13,DIM,false);add(card,liveRemaining125,8);add(card,action("Знайти час ›",this::planning),8);add(root,card,10);updatePlanning125();}
 private static String duration125(long minutes){return minutes>=60?minutes/60+" год "+minutes%60+" хв":minutes+" хв";}
 private void updatePlanning125(){if(liveWindow125==null||liveRemaining125==null)return;ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);if(!"current".equals(Reliability.freshness(data,region,fetched,now.toInstant().toEpochMilli()))){setTextIfDifferent(liveWindow125,"Немає актуального графіка");setTextIfDifferent(liveRemaining125,"Залишок часу невідомий");return;}int[] today=slots(now.toLocalDate()),next=slots(now.toLocalDate().plusDays(1));int[] all=Arrays.copyOf(today,96);System.arraycopy(next,0,all,48,48);List<PowerPlanner.Window> windows=PowerPlanner.find(Collections.singletonList(all),now,1);if(windows.isEmpty())setTextIfDifferent(liveWindow125,"Немає відомого вікна зі світлом");else{PowerPlanner.Window w=windows.get(0);DateTimeFormatter fmt=DateTimeFormatter.ofPattern("dd.MM HH:mm");setTextIfDifferent(liveWindow125,w.start.format(fmt)+" – "+w.end.format(fmt)+" · "+duration125(Duration.between(w.start,w.end).toMinutes()));}long[] left=PowerPlanner.remainingToday(today,now);long known=left[Schedule.ON]+left[Schedule.OFF],unknown=left[Schedule.UNKNOWN]+left[Schedule.MAYBE];String value=known==0?"До кінця дня: недостатньо даних":"До кінця дня зі світлом за графіком: "+duration125(left[Schedule.ON]/60);if(unknown>0&&known>0)value+=" · Неповні дані";setTextIfDifferent(liveRemaining125,value);}

 private final ExecutorService weatherWorker150=Executors.newFixedThreadPool(2);
 private final Map<String,JSONObject> weatherCache150=new HashMap<>();
 private final Map<String,Long> weatherCacheStamp121=new HashMap<>();
 private final Map<String,Long> weatherAttempt150=new HashMap<>();
 private final Set<String> weatherPending150=new HashSet<>(),weatherFailed113=new HashSet<>();
 private final Map<String,LinkedHashSet<Runnable>> weatherListeners113=new HashMap<>();
 private TextView weatherChip150,sunText150;
 private final String[] cityNames150={"Київ","Біла Церква","Харків","Одеса","Дніпро","Львів","Запоріжжя","Вінниця","Житомир","Рівне","Луцьк","Тернопіль","Хмельницький","Івано-Франківськ","Ужгород","Чернівці","Чернігів","Суми","Полтава","Черкаси","Кропивницький","Миколаїв","Херсон","Донецьк","Луганськ","Сімферополь","Севастополь","Кременчук","Кривий Ріг","Бровари","Бориспіль","Ірпінь","Буча"};
 private final String[] cityIds150={"kyiv","bila-tserkva","kharkiv","odesa","dnipro","lviv","zaporizhzhia","vinnytsia","zhytomyr","rivne","lutsk","ternopil","khmelnytskyi","ivano-frankivsk","uzhhorod","chernivtsi","chernihiv","sumy","poltava","cherkasy","kropyvnytskyi","mykolaiv","kherson","donetsk","luhansk","simferopol","sevastopol","kremenchuk","kryvyi-rih","brovary","boryspil","irpin","bucha"};
 private String weatherPreference150(){JSONObject e=addresses.optJSONObject(selected);return e==null?"": "weatherCity150_"+Alerts.hash(Alerts.key(e));}
 private final Set<String> autoWeatherPending115=new HashSet<>();
 private final Map<String,Long> autoWeatherAttempt115=new HashMap<>();
 private String settlementName115(JSONObject e){
  if(e==null||e.optBoolean("groupOnly",false))return "";
  String name=e.optString("city").trim();if(name.isEmpty()){String raw=e.optString("address");if(raw.contains(","))name=raw.substring(0,raw.indexOf(",")).trim();}
  return name.replaceFirst("(?iu)^м\\.\\s*","");
 }
 private String settlementArea115(JSONObject e){
  if(e==null)return "";String id=e.optString("region");if(!Arrays.asList(REGION_IDS).contains(id))return "";
  return regionName(id).replaceFirst("\\s*\\(.*\\)$","");
 }
 private String weatherCity150(){
  JSONObject e=addresses.optJSONObject(selected);if(e==null)return "";String key=weatherPreference150(),explicit=prefs.getString(key,"");
  if(Arrays.asList(cityIds150).contains(explicit)||explicit.matches("gn-[0-9]{1,12}"))return explicit;
  String name=settlementName115(e),area=settlementArea115(e);if(name.isEmpty()||area.isEmpty())return "";
  return prefs.getString(key+"_auto115_"+Alerts.hash(name+"|"+area),"");
 }
 private void autoWeather115(){
  JSONObject e=addresses.optJSONObject(selected);if(e==null||!weatherCity150().isEmpty())return;String name=settlementName115(e),area=settlementArea115(e),key=weatherPreference150();
  if(name.length()<2||area.isEmpty()||key.isEmpty())return;String identity=key+"_auto115_"+Alerts.hash(name+"|"+area);long now=SystemClock.elapsedRealtime();
  if(autoWeatherPending115.contains(identity)||autoWeatherAttempt115.containsKey(identity)&&now-autoWeatherAttempt115.get(identity)<300000L)return;
  autoWeatherPending115.add(identity);autoWeatherAttempt115.put(identity,now);
  weatherWorker150.execute(()->{JSONObject place=null;try{JSONObject response=new JSONObject(download(LAMPO_API+"/weather/resolve?q="+encodeSafe(name)+"&area="+encodeSafe(area),32768));place=response.optJSONObject("place");}catch(Exception ignored){}
   final JSONObject result=place;runOnUiThread(()->{autoWeatherPending115.remove(identity);if(isDestroyed())return;if(result!=null&&result.optString("id").matches("gn-[0-9]{1,12}")){String id=result.optString("id");prefs.edit().putString(identity,id).putString("weatherName108_"+id,result.optString("name")).apply();}if(weatherPreference150().equals(key)&&tab==0)updateWeather150();});
  });
 }

 private String weatherName150(String id){int i=Arrays.asList(cityIds150).indexOf(id);return i<0?prefs.getString("weatherName108_"+id,"Населений пункт"):cityNames150[i];}
 private JSONObject weatherData150(String id){
  if(!WeatherSync121.valid(id))return null;long stamp=prefs.getLong("weatherReceived121_"+id,0);
  if(!weatherCache150.containsKey(id)||!Objects.equals(weatherCacheStamp121.get(id),stamp)){JSONObject value=WeatherSync121.cached(this,id);if(value!=null){weatherCache150.put(id,value);weatherCacheStamp121.put(id,stamp);}}
  return weatherCache150.get(id);
 }
 private JSONObject currentWeather121(JSONObject data){
  if(data==null)return null;JSONObject current=data.optJSONObject("current"),best=current;long now=System.currentTimeMillis(),distance=Long.MAX_VALUE;
  if(current!=null)try{distance=Math.abs(OffsetDateTime.parse(current.optString("time")).toInstant().toEpochMilli()-now);}catch(Exception ignored){}
  JSONArray hours=data.optJSONArray("hourly");if(hours!=null)for(int i=0;i<hours.length();i++){JSONObject item=hours.optJSONObject(i);if(item==null)continue;try{long gap=Math.abs(OffsetDateTime.parse(item.optString("time")).toInstant().toEpochMilli()-now);if(gap<distance){distance=gap;best=item;}}catch(Exception ignored){}}
  return best;
 }
 private String symbol150(String s){return s.contains("thunder")?"ϟ":s.contains("sleet")?"☂":s.contains("snow")?"❄":s.contains("rain")?"☂":s.contains("clearsky")?(s.contains("_night")?"☾":"☀"):s.contains("partlycloudy")||s.contains("fair")?"⛅":"☁";}
 private String condition150(String s){return s.contains("thunder")?"Гроза":s.contains("sleet")?"Мокрий сніг":s.contains("snow")?"Сніг":s.contains("rain")?"Дощ":s.contains("fog")?"Туман":s.contains("clearsky")?"Ясно":s.contains("partlycloudy")||s.contains("fair")?"Мінлива хмарність":s.isEmpty()?"Немає опису":"Хмарно";}
 private String temp150(JSONObject j,String key){double v=j==null?Double.NaN:j.optDouble(key,Double.NaN);return Double.isFinite(v)?String.format(Locale.ROOT,"%+d°",Math.round(v)):"—";}
 private boolean weatherStale150(JSONObject j){return j==null||j.optBoolean("stale")||System.currentTimeMillis()-WeatherSync121.received(this,j.optString("city"))>WeatherCadence121.INTERVAL+3600000L;}
 private void weatherHeader150(LinearLayout header){weatherChip150=text("☁ —",13,DIM,true);weatherChip150.setGravity(Gravity.CENTER);weatherChip150.setSingleLine(true);weatherChip150.setContentDescription("Погода");weatherChip150.setOnClickListener(v->weatherDetails150());weatherChip150.setMinHeight(dp(44));weatherChip150.setPadding(dp(2),0,dp(2),0);boolean compact=getResources().getConfiguration().screenWidthDp<440||getResources().getConfiguration().fontScale>1.15f;if(compact){weatherChip150.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);}header.addView(weatherChip150,new LinearLayout.LayoutParams(compact?dp(52):-2,dp(48)));updateWeather150();}
 private void updateWeather150(){
  if(tab!=0||weatherChip150==null&&sunText150==null)return;String city=weatherCity150();WeatherSync121.active(this,city);if(!city.isEmpty())requestWeather150(city,false,null);else autoWeather115();
  JSONObject j=weatherData150(city),current=currentWeather121(j);boolean stale=weatherStale150(j);
  if(weatherChip150!=null){String value=city.isEmpty()?"☁ —":current==null?(weatherPending150.contains(city)?"☁ …":"☁ —"):symbol150(current.optString("symbol"))+" "+temp150(current,"temp");setTextIfDifferent(weatherChip150,value);weatherChip150.setTextColor(fg(stale?DIM:TEXT));weatherChip150.setContentDescription("Погода "+weatherName150(city)+(stale?", не оновлено":"")+(current==null?"":", "+temp150(current,"temp")));}
  updateSun150(j);
 }
 private void requestWeather150(String city,boolean force,Runnable callback){
  if(!WeatherSync121.valid(city)||isDestroyed())return;
  if(weatherPending150.contains(city)){if(callback!=null)weatherListeners113.computeIfAbsent(city,k->new LinkedHashSet<>()).add(callback);return;}
  long now=SystemClock.elapsedRealtime();Long last=weatherAttempt150.get(city);
  if(!force&&(!WeatherSync121.due(this,city)||(weatherFailed113.contains(city)&&last!=null&&!WeatherCadence121.retryAllowed(now,last))))return;
  if(callback!=null)weatherListeners113.computeIfAbsent(city,k->new LinkedHashSet<>()).add(callback);weatherPending150.add(city);
  weatherWorker150.execute(()->{
   JSONObject value=null;try{value=WeatherSync121.refresh(this,city,force);}catch(Exception ignored){}
   final JSONObject result=value;runOnUiThread(()->{
    weatherPending150.remove(city);LinkedHashSet<Runnable> listeners=weatherListeners113.remove(city);if(isDestroyed())return;weatherAttempt150.put(city,SystemClock.elapsedRealtime());
    if(result!=null){weatherFailed113.remove(city);weatherCache150.put(city,result);weatherCacheStamp121.put(city,prefs.getLong("weatherReceived121_"+city,0));}else weatherFailed113.add(city);
    if(city.equals(weatherCity150()))updateWeather150();if(listeners!=null)for(Runnable listener:listeners)listener.run();
   });
  });
 }

 private void chooseWeatherCity150(){
  String key=weatherPreference150();if(key.isEmpty())return;final Dialog[] d=new Dialog[1];
  d[0]=sheet("Населений пункт","Міста, селища та села України · GeoNames",l->{
   EditText field=new EditText(this);field.setSingleLine(true);field.setHint("Назва населеного пункту");field.setTextColor(fg(TEXT));field.setHintTextColor(fg(DIM));field.setBackground(shape(0xff303137,12));field.setPadding(dp(12),dp(10),dp(12),dp(10));add(l,field,8);
   LinearLayout results=column();add(l,results,8);final long[] sequence={0};
   Runnable search=()->{String query=field.getText().toString().trim();if(query.length()<2){field.setError("Щонайменше 2 символи");return;}long seq=++sequence[0];results.removeAllViews();add(results,text("Пошук…",13,DIM,false),4);
    weatherWorker150.execute(()->{JSONObject response=null;try{response=new JSONObject(download(LAMPO_API+"/weather/search?q="+encodeSafe(query),128*1024));}catch(Exception ignored){}final JSONObject data=response;runOnUiThread(()->{
     if(isDestroyed()||d[0]==null||!d[0].isShowing()||seq!=sequence[0])return;results.removeAllViews();JSONArray places=data==null?null:data.optJSONArray("places");
     if(places==null||places.length()==0){add(results,text(places==null?"Довідник тимчасово недоступний":"Нічого не знайдено",13,DIM,false),6);return;}
     for(int i=0;i<places.length();i++){JSONObject p=places.optJSONObject(i);if(p==null)continue;String id=p.optString("id"),name=p.optString("name"),area=p.optString("area");if(!id.matches("gn-[0-9]{1,12}"))continue;LinearLayout item=column();item.setPadding(dp(10),dp(8),dp(10),dp(8));item.setMinimumHeight(dp(48));item.setBackground(shape(PANEL,12));add(item,text(name,15,TEXT,true),0);add(item,text(area+" · "+String.format(Locale.ROOT,"%.2f°, %.2f°",p.optDouble("lat"),p.optDouble("lon")),11,DIM,false),3);item.setOnClickListener(v->{prefs.edit().putString(key,id).putString("weatherName108_"+id,name).apply();d[0].dismiss();render();weatherDetails150();});add(results,item,4);}Motion.wire(results);Motion.enter(results,dp(4));
    });});
   };add(l,sheetButton("Знайти",true,search),4);
   add(l,sheetButton("Автоматично за адресою",false,()->{prefs.edit().remove(key).apply();autoWeatherAttempt115.clear();d[0].dismiss();render();}),5);
   add(l,sheetButton("Популярні міста",false,()->{List<String> names=Arrays.asList(cityNames150);pick("Міста","Швидкий вибір",names,true,name->{prefs.edit().putString(key,cityIds150[names.indexOf(name)]).apply();d[0].dismiss();render();weatherDetails150();});}),4);
   JSONObject entry=addresses.optJSONObject(selected);if(entry!=null){String name=entry.optString("city");if(name.isEmpty()&&!entry.optBoolean("groupOnly",false)){String raw=entry.optString("address");if(raw.contains(","))name=raw.substring(0,raw.indexOf(","));}field.setText(name);}
  });
 }

 private void weatherSettings150(){final Dialog[] dialog=new Dialog[1];dialog[0]=sheet("Погода","Автоматичне оновлення приблизно двічі на добу. У шапці — іконка та температура.",l->{Toggle t=alertSwitch("Погода у шапці",prefs.getBoolean("weather150",true));add(l,t,6);add(l,sheetButton("Обрати населений пункт",false,()->{dialog[0].dismiss();chooseWeatherCity150();}),8);add(l,text("Прогноз: MET Norway · CC BY 4.0. Додатковий блок сходу й заходу сонця налаштовується у вигляді головного екрана.",12,DIM,false),8);add(l,sheetButton("Зберегти",true,()->{prefs.edit().putBoolean("weather150",t.isChecked()).apply();dialog[0].dismiss();render();}),10);});}
 private String weatherDay108(String day){try{LocalDate date=LocalDate.parse(day),today=LocalDate.now(Schedule.ZONE);if(date.equals(today))return "Сьогодні";if(date.equals(today.plusDays(1)))return "Завтра";String name=date.format(DateTimeFormatter.ofPattern("EEEE",new Locale("uk","UA")));return name.substring(0,1).toUpperCase(new Locale("uk","UA"))+name.substring(1);}catch(Exception e){return day;}}
 private String weatherDate121(String day){try{return LocalDate.parse(day).format(DateTimeFormatter.ofPattern("dd.MM"));}catch(Exception e){return "";}}
 private String windDirection126(JSONObject j){double deg=j.optDouble("windDirection",Double.NaN);if(!Double.isFinite(deg)||deg<0||deg>360)return "—";String[] names={"Пн","ПнСх","Сх","ПдСх","Пд","ПдЗх","Зх","ПнЗх"};return names[((int)Math.floor((deg+22.5)/45))%8];}
 private String windValue126(JSONObject j,String key){double value=j.optDouble(key,Double.NaN);return Double.isFinite(value)&&value>=0?String.format(Locale.ROOT,"%.1f",value).replace(".0","").replace('.',','):"—";}
 private void weatherDetails150(){String city=weatherCity150();if(city.isEmpty()){chooseWeatherCity150();return;}final Dialog[] d=new Dialog[1];d[0]=sheet("Погода","",l->{
  LinearLayout toolbar=row();toolbar.setGravity(Gravity.CENTER_VERTICAL);TextView cityTitle=text(weatherName150(city),19,TEXT,true);weighted(toolbar,cityTitle,0);
  LinearLayout result=column();Runnable[] draw=new Runnable[1];Runnable complete=()->{if(d[0]!=null&&d[0].isShowing())draw[0].run();};
  headerAction(toolbar,"refresh","Оновити прогноз",()->{requestWeather150(city,true,complete);draw[0].run();});
  headerAction(toolbar,"pin","Обрати населений пункт",()->{d[0].dismiss();chooseWeatherCity150();});add(l,toolbar,0);add(l,result,4);
  draw[0]=()->{JSONObject j=weatherData150(city),cur=currentWeather121(j);setTextIfDifferent(cityTitle,weatherName150(city));result.removeAllViews();
   if(cur==null){if(weatherPending150.contains(city)){LinearLayout loading=row();loading.setGravity(Gravity.CENTER_VERTICAL);ProgressBar spinner=new ProgressBar(this);spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent()));fixed(loading,spinner,24,24,0);weighted(loading,text("Завантажуємо прогноз…",14,DIM,false),10);add(result,loading,12);}else add(result,text("Не вдалося завантажити прогноз. Спробуй оновити.",14,DIM,false),12);return;}
   LinearLayout current=row();current.setGravity(Gravity.CENTER_VERTICAL);weighted(current,text(symbol150(cur.optString("symbol"))+"  "+temp150(cur,"temp"),32,TEXT,true),0);
   LinearLayout info=column();add(info,text(condition150(cur.optString("symbol")),14,TEXT,true),0);if(!cur.isNull("feels"))add(info,text("Відчувається "+temp150(cur,"feels"),12,DIM,false),3);weighted(current,info,8);add(result,current,5);
   LinearLayout details=row();if(!cur.isNull("wind"))weighted(details,text("Вітер "+windValue126(cur,"wind")+" м/с · "+windDirection126(cur),12,DIM,false),0);if(!cur.isNull("precip"))weighted(details,text("Опади "+cur.optInt("precip")+"%",12,DIM,false),5);add(result,details,4);
   add(result,text("ПОГОДИННО",11,DIM,true),14);HorizontalScrollView h=new HorizontalScrollView(this);h.setHorizontalScrollBarEnabled(false);LinearLayout hourly=row();JSONArray hours=j.optJSONArray("hourly");
   if(hours!=null)for(int i=0;i<hours.length();i++){JSONObject item=hours.optJSONObject(i);if(item==null)continue;LinearLayout col=column();col.setGravity(Gravity.CENTER);String time=item.optString("time");try{if(OffsetDateTime.parse(time).toInstant().isBefore(Instant.now().minusSeconds(1800)))continue;}catch(Exception ignored){continue;}centerAdd(col,text(time.length()>=16?time.substring(11,16):"—",12,DIM,false),-2,-2,0);centerAdd(col,text(symbol150(item.optString("symbol")),20,TEXT,false),-2,-2,4);centerAdd(col,text(temp150(item,"temp"),15,TEXT,true),-2,-2,3);fixed(hourly,col,57,75,0);}h.addView(hourly);if(hourly.getChildCount()>0)add(result,h,5);else add(result,text("Погодинний прогноз потребує оновлення",12,DIM,false),5);
   add(result,text("ПРОГНОЗ НА 7 ДНІВ",11,DIM,true),12);
   JSONArray days=j.optJSONArray("daily");
   if(days!=null&&days.length()>0){
    LinearLayout week=column();week.setPadding(dp(12),dp(8),dp(12),dp(8));week.setBackground(shape(0xff292b32,16));
    LinearLayout legend=row();legend.setGravity(Gravity.CENTER_VERTICAL);weighted(legend,text("День",11,DIM,true),0);fixed(legend,text("Вітер",11,DIM,true),72,24,4);TextView cold=text("Мін.",11,DIM,true),warm=text("Макс.",11,DIM,true);cold.setGravity(Gravity.CENTER);warm.setGravity(Gravity.CENTER);fixed(legend,cold,34,24,2);fixed(legend,warm,34,24,2);add(week,legend,0);
    int count=0;for(int i=0;i<days.length()&&count<7;i++){JSONObject item=days.optJSONObject(i);if(item==null)continue;String date=item.optString("date");try{if(LocalDate.parse(date).isBefore(LocalDate.now(Schedule.ZONE)))continue;}catch(Exception ignored){continue;}
     if(count++>0){View divider=new View(this);divider.setBackgroundColor(surface(0xff383a40));week.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));}
     LinearLayout line=row();line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(0,dp(8),0,dp(8));line.setMinimumHeight(dp(56));
     TextView icon=text(symbol150(item.optString("symbol")),23,TEXT,false);icon.setGravity(Gravity.CENTER);fixed(line,icon,32,36,0);
     LinearLayout labels=column();add(labels,text(weatherDay108(date),14,TEXT,true),0);add(labels,text(weatherDate121(date)+" · "+condition150(item.optString("symbol")),11,DIM,false),3);weighted(line,labels,8);
     LinearLayout wind=column();add(wind,text(windValue126(item,"wind")+" м/с",12,TEXT,true),0);add(wind,text(windDirection126(item),11,DIM,false),1);add(wind,text("Пориви "+windValue126(item,"gust"),10,DIM,false),1);fixed(line,wind,72,56,4);
     TextView low=text(temp150(item,"low"),15,0xff9acbff,true),high=text(temp150(item,"high"),15,AMBER,true);low.setGravity(Gravity.CENTER);high.setGravity(Gravity.CENTER);fixed(line,low,34,36,2);fixed(line,high,34,36,2);
     line.setContentDescription(weatherDay108(date)+", "+condition150(item.optString("symbol"))+", мінімум "+temp150(item,"low")+", максимум "+temp150(item,"high")+", вітер "+windValue126(item,"wind")+" м/с, "+windDirection126(item)+", пориви "+windValue126(item,"gust"));add(week,line,0);
    }if(count>0)add(result,week,5);else add(result,text("Денні дані недоступні",12,DIM,false),5);
    if(count>0&&count<7)add(result,text("Доступно днів прогнозу: "+count,11,DIM,false),4);
   }else add(result,text("Денні дані недоступні",12,DIM,false),5);
   SunPanel121 sun=new SunPanel121();sun.update(j);add(result,sun,10);long checked=WeatherSync121.received(this,city)/1000;add(result,text((weatherPending150.contains(city)?"Оновлення… · ":weatherFailed113.contains(city)?"Не вдалося оновити · ":weatherStale150(j)?"Збережені дані · ":"Оновлено · ")+(checked>0?Instant.ofEpochSecond(checked).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm")):"—"),11,DIM,false),8);add(result,text("MET Norway · CC BY 4.0. Вітер — середня швидкість і переважний напрямок, пориви — максимум у м/с за доступними відліками. «—» означає відсутність даних.",11,DIM,false),5);add(result,action("Офіційні попередження УкрГМЦ ↗",()->openLink("https://www.meteo.gov.ua/ua/Meteorolohichni-poperedzhennya")),5);Motion.wire(result);Motion.enter(result,dp(4));
  };requestWeather150(city,false,complete);draw[0].run();
 });}

 private SunPanel121 homeSun121;
 private Instant[] sunTimes121(JSONObject j){
  Instant now=Instant.now(),rise=null,set=null,next=null;boolean nextRise=false;
  JSONArray days=j==null?null:j.optJSONArray("sun");LocalDate today=LocalDate.now(Schedule.ZONE);
  if(days!=null)for(int i=0;i<days.length();i++){JSONObject day=days.optJSONObject(i);if(day==null)continue;
   for(String key:new String[]{"sunrise","sunset"})try{Instant t=OffsetDateTime.parse(day.optString(key)).toInstant();boolean r=key.equals("sunrise");if(t.atZone(Schedule.ZONE).toLocalDate().equals(today)){if(r)rise=t;else set=t;}if(t.isAfter(now)&&(next==null||t.isBefore(next))){next=t;nextRise=r;}}catch(Exception ignored){}
  }
  return new Instant[]{rise,set,next,nextRise?next:null};
 }
 private String clock121(Instant i){return i==null?"—":i.atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));}
 private void updateSun150(JSONObject j){if(homeSun121!=null)homeSun121.update(j);}
 private SunArc150 sunArc150;
 private final class SunPanel121 extends LinearLayout{
  final TextView title,countdown,event,riseLabel,setLabel,note;final SunArc150 arc;JSONObject data;
  final Runnable tick= new Runnable(){public void run(){if(isAttachedToWindow()){update(data);postDelayed(this,30000);}}};
  SunPanel121(){super(MainActivity.this);setOrientation(VERTICAL);setPadding(dp(15),dp(14),dp(15),dp(14));setBackground(shape(PANEL,20));
   add(this,text("Схід і захід сонця",14,TEXT,true),0);
   LinearLayout head=row();head.setGravity(Gravity.CENTER_VERTICAL);LinearLayout words=column();title=text("Дані про сонце",12,DIM,true);countdown=text("—",27,AMBER,true);add(words,title,0);add(words,countdown,2);weighted(head,words,0);
   event=text("—",16,TEXT,true);event.setGravity(Gravity.CENTER);event.setPadding(dp(10),dp(8),dp(10),dp(8));event.setBackground(shape(0xff303137,12));head.addView(event,new LinearLayout.LayoutParams(-2,-2));add(this,head,10);
   arc=new SunArc150();add(this,arc,4);arc.getLayoutParams().height=dp(100);
   LinearLayout times=row();riseLabel=text("Схід  —",13,TEXT,true);setLabel=text("Захід  —",13,TEXT,true);setLabel.setGravity(Gravity.END);weighted(times,riseLabel,0);weighted(times,setLabel,0);add(this,times,2);
   note=text("",11,DIM,false);add(this,note,7);
  }
  @Override protected void onAttachedToWindow(){super.onAttachedToWindow();removeCallbacks(tick);postDelayed(tick,30000);}
  @Override protected void onDetachedFromWindow(){removeCallbacks(tick);super.onDetachedFromWindow();}
  void update(JSONObject value){
   data=value;Instant[] t=sunTimes121(data);Instant next=t[2];boolean sunrise=t[3]!=null;setTextIfDifferent(title,next==null?"Час сонця недоступний":sunrise?"До сходу сонця":"До заходу сонця");
   setTextIfDifferent(countdown,next==null?"—":ScheduleWindow.duration(Math.max(0,Duration.between(Instant.now(),next).toMillis())));
   setTextIfDifferent(event,next==null?"—":(next.atZone(Schedule.ZONE).toLocalDate().isAfter(LocalDate.now(Schedule.ZONE))?"Завтра ":"")+clock121(next));
   setTextIfDifferent(riseLabel,"Схід  "+clock121(t[0]));setTextIfDifferent(setLabel,"Захід  "+clock121(t[1]));
   String detail="";if(t[0]!=null&&t[1]!=null&&t[1].isAfter(t[0]))detail="Світловий день: "+ScheduleWindow.duration(Duration.between(t[0],t[1]).toMillis());if(data!=null&&weatherStale150(data))detail+=(detail.isEmpty()?"":" · ")+"Збережені дані";setTextIfDifferent(note,detail);note.setVisibility(detail.isEmpty()?View.GONE:View.VISIBLE);
   arc.update(t[0],t[1]);
  }
 }
 private final class SunArc150 extends View {
  final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  Instant rise,set;
  SunArc150(){super(MainActivity.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
  void update(Instant r,Instant s){rise=r;set=s;setVisibility(r==null||s==null||!s.isAfter(r)?View.GONE:View.VISIBLE);invalidate();}
  @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);if(rise==null||set==null||!set.isAfter(rise))return;float left=dp(12),right=getWidth()-dp(12),bottom=getHeight()-dp(13),height=Math.max(1,bottom-dp(15));if(right<=left||bottom<=dp(8))return;
   Instant now=Instant.now();double fraction=Math.max(0,Math.min(1,(double)Duration.between(rise,now).toMillis()/Duration.between(rise,set).toMillis()));
   android.graphics.Path total=new android.graphics.Path(),past=new android.graphics.Path(),fill=new android.graphics.Path();total.moveTo(left,bottom);past.moveTo(left,bottom);fill.moveTo(left,bottom);
   for(int i=1;i<=80;i++){double t=i/80.0;float x=left+(right-left)*(float)t,y=bottom-height*(float)Math.sin(Math.PI*t);total.lineTo(x,y);if(t<fraction){past.lineTo(x,y);fill.lineTo(x,y);}}
   float x=left+(right-left)*(float)fraction,y=bottom-height*(float)Math.sin(Math.PI*fraction);past.lineTo(x,y);fill.lineTo(x,y);fill.lineTo(x,bottom);fill.close();
   paint.setStyle(android.graphics.Paint.Style.FILL);paint.setShader(new android.graphics.LinearGradient(0,dp(8),0,bottom,new int[]{0x42ffc45c,0x04ffc45c},null,android.graphics.Shader.TileMode.CLAMP));canvas.drawPath(fill,paint);paint.setShader(null);
   paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);paint.setStrokeWidth(dp(2));paint.setColor(surface(0xff53545c));canvas.drawLine(left,bottom,right,bottom,paint);
   paint.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(4),dp(5)},0));canvas.drawPath(total,paint);paint.setPathEffect(null);paint.setStrokeWidth(dp(2.5f));paint.setColor(AMBER);canvas.drawPath(past,paint);
   paint.setStyle(android.graphics.Paint.Style.FILL);canvas.drawCircle(left,bottom,dp(3),paint);canvas.drawCircle(right,bottom,dp(3),paint);
   if(now.isAfter(rise)&&now.isBefore(set)){paint.setColor(0x35ffc45c);canvas.drawCircle(x,y,dp(13),paint);paint.setColor(AMBER);canvas.drawCircle(x,y,dp(6),paint);paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(dp(1.5f));for(int i=0;i<8;i++){double a=i*Math.PI/4;canvas.drawLine(x+dp(9)*(float)Math.cos(a),y+dp(9)*(float)Math.sin(a),x+dp(11)*(float)Math.cos(a),y+dp(11)*(float)Math.sin(a),paint);}}
  }
 }
 private void sunCard150(){homeSun121=new SunPanel121();sunText150=homeSun121.countdown;sunArc150=homeSun121.arc;add(root,homeSun121,9);updateWeather150();}
 private void statsCard150(ZonedDateTime now){if(!"current".equals(Reliability.freshness(data,region,fetched,System.currentTimeMillis())))return;int[] cells=slots(now.toLocalDate());LinearLayout card=panel();add(card,text("Статистика за сьогодні",15,TEXT,true),0);add(card,text("Є: "+hoursLabel(ScheduleWindow.count(cells,Schedule.ON))+" · Немає: "+hoursLabel(ScheduleWindow.count(cells,Schedule.OFF)),14,TEXT,false),5);add(card,text("Можливо: "+hoursLabel(ScheduleWindow.count(cells,Schedule.MAYBE))+" · Невідомо: "+hoursLabel(ScheduleWindow.count(cells,Schedule.UNKNOWN)),12,DIM,false),4);add(root,card,9);}
 private void othersCard150(){if(addresses.length()<2)return;LinearLayout card=panel();add(card,text("Інші адреси",15,TEXT,true),0);ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);for(int i:placeOrder()){if(i==selected)continue;JSONObject e=addresses.optJSONObject(i);if(e==null)continue;int[] cells=comparisonCells(e,now.toLocalDate());int state=cells[now.getHour()*2+now.getMinute()/30];LinearLayout line=row();weighted(line,text(placeName(e),14,TEXT,false),0);line.addView(text(shortState(state),12,color(state),true));line.setMinimumHeight(dp(44));line.setOnClickListener(v->{addressDetail=true;selectAddress(i);});add(card,line,3);}add(root,card,9);}
 private EditText decimal150(String hint,String value){EditText f=numberField(hint,0);f.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);f.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(12)});f.setText(value);return f;}
 private double decimalValue150(EditText f){try{return Double.parseDouble(f.getText().toString().replace(',','.'));}catch(Exception e){return Double.NaN;}}
 private static final String[] BATTERY_KEYS150={"capacity","voltage","load","charge","efficiency"};
 private JSONArray batteryProfiles150(){try{return new JSONArray(prefs.getString("batteryProfiles150","[]"));}catch(JSONException e){return new JSONArray();}}
 private void batteryCalculator150(){batterySimple124();}
 private String runtime124(double hours){
  if(!Double.isFinite(hours))return "—";
  long mins=(long)Math.floor(hours*60);
  return mins==0&&hours>0?"Менше 1 хв":mins/60+" год "+mins%60+" хв";
 }
 private void batteryMode124(LinearLayout l,boolean advanced,Dialog[] dialog){
  LinearLayout modes=row();
  weighted(modes,sheetButton("Звичайний",!advanced,()->{if(advanced){dialog[0].dismiss();batterySimple124();}}),0);
  weighted(modes,sheetButton("Розширений",advanced,()->{if(!advanced){dialog[0].dismiss();batteryAdvanced124();}}),8);add(l,modes,4);
 }
 private final class BatteryComparison133 {
  final TextView summary; final TextView address; int index=selected;
  double hours=Double.NaN;
  final Runnable tick=new Runnable(){public void run(){if(!summary.isAttachedToWindow())return;if(foreground)render();summary.postDelayed(this,30000);}};
  BatteryComparison133(LinearLayout panel){
   add(panel,text("НАЙБЛИЖЧЕ ВІДКЛЮЧЕННЯ",11,DIM,true),12);
   address=sheetButton("Обрати адресу",false,()->{
    List<String> choices=new ArrayList<>();List<Integer> indexes=new ArrayList<>();
    for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null){indexes.add(i);choices.add((i+1)+". "+placeName(p)+" · "+p.optString("group").replace("GPV",""));}}
    if(choices.isEmpty()){Toast.makeText(MainActivity.this,"Спочатку додай адресу",Toast.LENGTH_SHORT).show();return;}
    pick("Адреса для розрахунку","Графік цієї адреси буде використано для оцінки",choices,false,value->{int pos=choices.indexOf(value);if(pos>=0){index=indexes.get(pos);render();}});
   });
   add(panel,address,5);summary=text("",14,TEXT,false);add(panel,summary,6);
   summary.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
    public void onViewAttachedToWindow(View v){summary.removeCallbacks(tick);tick.run();}
    public void onViewDetachedFromWindow(View v){summary.removeCallbacks(tick);}
   });
  }
  void update(double value){hours=value;render();}
  void render(){
   JSONObject p=addresses.optJSONObject(index);
   if(p==null){setTextIfDifferent(address,"Обрати адресу");show("Додай адресу, щоб порівняти автономність із графіком.",DIM);return;}
   String r=p.optString("region"),g=p.optString("group");
   setTextIfDifferent(address,placeName(p)+" · "+g.replace("GPV","")+"  ▾");
   ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);AddressSchedules.Snapshot s=AddressSchedules.read(MainActivity.this,r);
   if(!Reliability.validatedInternet127(MainActivity.this)||!"current".equals(Reliability.freshness(s.data,r,s.checked,now.toInstant().toEpochMilli()))||Reliability.suspended(s.data)){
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
  void show(String value,int color){setTextIfDifferent(summary,value);summary.setTextColor(fg(color));}
 }
 private void batterySimple124(){
  final Dialog[] dialog=new Dialog[1];dialog[0]=sheet("Калькулятор автономності","Дізнайся, на скільки приблизно вистачить зарядної станції або батареї.",l->{
   batteryMode124(l,false,dialog);
   LinearLayout result=panel();result.setBackground(shape(0xff303137,20));add(result,text("ПРИБЛИЗНИЙ ЧАС РОБОТИ",11,DIM,true),0);TextView runtime=text("—",31,GREEN,true),details=text("Вкажи ємність і обери пристрої",13,DIM,false);add(result,runtime,5);add(result,details,4);BatteryComparison133 comparison=new BatteryComparison133(result);
   add(l,text("1. Яка ємність твоєї станції?",16,TEXT,true),15);add(l,text("Шукай число у Вт·год (Wh) на корпусі або в характеристиках. Це не потужність у ватах (W).",12,DIM,false),5);
   EditText capacity=decimal150("Ємність, Вт·год (Wh)",prefs.getString("batterySimpleCapacity124",""));add(l,capacity,6);
   for(int[] options:new int[][]{{256,512,1000},{1500,2000,3000}}){LinearLayout line=row();for(int wh:options)weighted(line,action(wh+" Wh",()->capacity.setText(String.valueOf(wh))),4);add(l,line,4);}
   add(l,text("2. Скільки заряду залишилось?",16,TEXT,true),15);EditText charge=decimal150("Заряд, %",prefs.getString("batterySimpleCharge124","100"));add(l,charge,5);
   LinearLayout charges=row();for(int percent:new int[]{25,50,75,100})weighted(charges,action(percent+"%",()->charge.setText(String.valueOf(percent))),4);add(l,charges,4);
   add(l,text("3. Що буде працювати від батареї?",16,TEXT,true),15);add(l,text("Потужності нижче — приблизні приклади. Заміни їх фактичними значеннями в розширеному режимі, якщо вони відомі.",12,DIM,false),5);
   String[] names={"Wi-Fi роутер","LED-лампа","Зарядка телефона","Ноутбук","Телевізор","Холодильник (середнє)"};int[] watts={10,10,15,60,80,60};
   Toggle[] devices=new Toggle[names.length];int mask=prefs.getInt("batterySimpleDevices124",0);
   int[] quantities=new int[names.length];Runnable[] recalc=new Runnable[1];
   for(int i=0;i<names.length;i++){final int index=i;quantities[i]=Math.max(1,Math.min(20,prefs.getInt("batteryQuantity126_"+i,1)));LinearLayout line=row();devices[i]=alertSwitch(names[i]+" · ~"+watts[i]+" Вт",(mask&(1<<i))!=0);weighted(line,devices[i],0);TextView qty=text(String.valueOf(quantities[i]),14,TEXT,true);qty.setGravity(Gravity.CENTER);
    fixed(line,action("−",()->{quantities[index]=Math.max(1,quantities[index]-1);qty.setText(String.valueOf(quantities[index]));if(recalc[0]!=null)recalc[0].run();}),40,48,2);fixed(line,qty,24,48,1);fixed(line,action("+",()->{quantities[index]=Math.min(20,quantities[index]+1);qty.setText(String.valueOf(quantities[index]));devices[index].setChecked(true);if(recalc[0]!=null)recalc[0].run();}),40,48,1);add(l,line,4);}
   add(l,text("Інші пристрої разом, Вт (необов’язково)",13,TEXT,true),10);EditText other=decimal150("0",prefs.getString("batterySimpleOther124",""));add(l,other,4);
   Runnable calc=()->{
    int bits=0;double load=0;for(int i=0;i<devices.length;i++)if(devices[i].isChecked()){bits|=1<<i;load+=watts[i]*quantities[i];}
    double extra=other.getText().toString().trim().isEmpty()?0:decimalValue150(other);
    if(!Double.isFinite(extra)||extra<0)load=Double.NaN;else load+=extra;
    double wh=decimalValue150(capacity),percent=decimalValue150(charge),hours=EnergyEstimate150.hours(wh,load,percent,85);
    runtime.setText(runtime124(hours));comparison.update(hours);details.setText(Double.isFinite(hours)?String.format(Locale.ROOT,"Споживання ≈ %.0f Вт · ККД 85%%",load):load==0?"Обери хоча б один пристрій":"Перевір ємність, заряд та потужність");
    prefs.edit().putString("batterySimpleCapacity124",capacity.getText().toString()).putString("batterySimpleCharge124",charge.getText().toString()).putString("batterySimpleOther124",other.getText().toString()).putInt("batterySimpleDevices124",bits).apply();SharedPreferences.Editor quantityPrefs=prefs.edit();for(int i=0;i<quantities.length;i++)quantityPrefs.putInt("batteryQuantity126_"+i,quantities[i]);quantityPrefs.apply();
   };
   recalc[0]=calc;for(EditText field:new EditText[]{capacity,charge,other})watchText(field,calc);for(Toggle device:devices)device.setOnCheckedChangeListener((view,on)->calc.run());calc.run();
   add(l,text("Розрахунок орієнтовний: фактичне споживання, стан батареї та власне споживання станції можуть змінити результат. Потужність запуску приладів не враховано.",12,DIM,false),12);add(l,result,12);
  });
 }
 private void batteryAdvanced124(){
  final Dialog[] dialog=new Dialog[1];dialog[0]=sheet("Калькулятор автономності","Точніші параметри та збережені профілі.",l->{
   batteryMode124(l,true,dialog);
   JSONArray profiles=batteryProfiles150();LinearLayout form=column();add(l,form,6);
   final int[] active={Math.max(0,Math.min(profiles.length(),prefs.getInt("batteryActive150",0)))};
   Runnable[] draw=new Runnable[1];draw[0]=()->{
    form.removeAllViews();JSONObject profile=active[0]==0?null:profiles.optJSONObject(active[0]-1);
    String name=profile==null?"Без профілю":profile.optString("name","Профіль");
    add(form,sheetButton(name+"  ▾",false,()->{List<String> names=new ArrayList<>();names.add("0. Без профілю");for(int i=0;i<profiles.length();i++)names.add((i+1)+". "+profiles.optJSONObject(i).optString("name"));pick("Профілі батарей","Обери збережені параметри",names,false,value->{active[0]=names.indexOf(value);prefs.edit().putInt("batteryActive150",active[0]).apply();draw[0].run();});}),4);
    Toggle ah=alertSwitch("Ємність в А·год та напруга",profile==null?prefs.getBoolean("battery150_ah",false):profile.optBoolean("ah",false));add(form,ah,8);
    String[] labels={"Ємність","Номінальна напруга батареї, В","Загальне середнє споживання, Вт","Поточний заряд, %","ККД перетворення, %"};String[] defaults={"1000","12","150","100","90"};EditText[] f=new EditText[5];TextView[] headings=new TextView[5];
    for(int i=0;i<5;i++){headings[i]=text(labels[i],14,TEXT,true);add(form,headings[i],8);f[i]=decimal150(labels[i],profile==null?prefs.getString("battery150_"+BATTERY_KEYS150[i],defaults[i]):profile.optString(BATTERY_KEYS150[i],defaults[i]));add(form,f[i],3);}
    LinearLayout estimate=panel();estimate.setBackground(shape(0xff303137,18));add(estimate,text("РОЗРАХУНКОВИЙ ЧАС РОБОТИ",11,DIM,true),0);TextView result=text("",30,GREEN,true),energy=text("",13,DIM,false);add(estimate,result,5);add(estimate,energy,4);BatteryComparison133 comparison=new BatteryComparison133(estimate);
    Runnable calc=()->{
     boolean useAh=ah.isChecked();headings[0].setText(useAh?"Ємність, А·год":"Ємність, Вт·год");headings[1].setVisibility(useAh?View.VISIBLE:View.GONE);f[1].setVisibility(useAh?View.VISIBLE:View.GONE);
     double capacity=decimalValue150(f[0]);if(useAh)capacity=EnergyEstimate150.wattHours(capacity,decimalValue150(f[1]));
     double hours=EnergyEstimate150.hours(capacity,decimalValue150(f[2]),decimalValue150(f[3]),decimalValue150(f[4]));comparison.update(hours);
     if(Double.isFinite(hours)){result.setText(runtime124(hours));energy.setText(String.format(Locale.ROOT,"Доступна енергія ≈ %.0f Вт·год · Навантаження %.1f Вт",EnergyEstimate150.usable(capacity,decimalValue150(f[3]),decimalValue150(f[4])),decimalValue150(f[2])));}else{result.setText("Перевір значення");energy.setText("Ємність і потужність > 0 · заряд 0–100% · ККД > 0–100%");}
     if(profile==null){SharedPreferences.Editor edit=prefs.edit().putBoolean("battery150_ah",useAh);for(int i=0;i<5;i++)edit.putString("battery150_"+BATTERY_KEYS150[i],f[i].getText().toString());edit.apply();}
     else try{profile.put("ah",useAh);for(int i=0;i<5;i++)profile.put(BATTERY_KEYS150[i],f[i].getText().toString());prefs.edit().putString("batteryProfiles150",profiles.toString()).apply();}catch(JSONException ignored){}
    };
    for(EditText field:f)watchText(field,calc);ah.setOnCheckedChangeListener((v,on)->calc.run());calc.run();
    add(form,sheetButton("+ Новий профіль",false,()->{
     if(profiles.length()>=20){Toast.makeText(this,"Максимум 20 профілів",Toast.LENGTH_SHORT).show();return;}
     final EditText label=new EditText(this);label.setSingleLine(true);label.setHint("Назва профілю");label.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
     new AlertDialog.Builder(this).setTitle("Новий профіль батареї").setView(label).setNegativeButton("Скасувати",null).setPositiveButton("Створити",(d,w)->{String title=label.getText().toString().trim();if(title.isEmpty())return;try{JSONObject item=new JSONObject().put("name",title).put("ah",ah.isChecked());for(int i=0;i<5;i++)item.put(BATTERY_KEYS150[i],f[i].getText().toString());profiles.put(item);active[0]=profiles.length();prefs.edit().putString("batteryProfiles150",profiles.toString()).putInt("batteryActive150",active[0]).apply();draw[0].run();}catch(JSONException ignored){}}).show();
    }),8);
    if(profile!=null)add(form,sheetButton("Видалити профіль",false,()->new AlertDialog.Builder(this).setTitle("Видалити профіль?").setMessage(name).setNegativeButton("Скасувати",null).setPositiveButton("Видалити",(d,w)->{profiles.remove(active[0]-1);active[0]=0;prefs.edit().putString("batteryProfiles150",profiles.toString()).putInt("batteryActive150",0).apply();draw[0].run();}).show()),4);
    add(form,text("Вт·год = А·год × номінальна напруга. Доступна енергія = ємність × частка заряду × ККД. Час = доступна енергія ÷ середнє навантаження. Це оцінка, а не вимірювання; пускові навантаження не враховано.",12,DIM,false),8);add(form,estimate,12);
   };draw[0].run();
  });
 }

 private Runnable plannerRefresh150;
 private void calendarExport150(ZonedDateTime start,ZonedDateTime end){
  if(!end.isAfter(start)||!end.isAfter(ZonedDateTime.now(Schedule.ZONE)))return;
  Intent intent=new Intent(Intent.ACTION_INSERT,android.provider.CalendarContract.Events.CONTENT_URI);
  intent.putExtra(android.provider.CalendarContract.Events.TITLE,"Планове вікно зі світлом · ЛампоСвіт");
  intent.putExtra(android.provider.CalendarContract.Events.DESCRIPTION,"За опублікованим графіком. Час може змінитися; перевір актуальні дані у застосунку.");
  intent.putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME,start.toInstant().toEpochMilli());
  intent.putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME,end.toInstant().toEpochMilli());
  try{startActivity(intent);}catch(ActivityNotFoundException ex){Toast.makeText(this,"Немає застосунку календаря",Toast.LENGTH_LONG).show();}
 }
 private void planning(){
  if(addresses.length()==0){Toast.makeText(this,"Спочатку додай адресу",Toast.LENGTH_SHORT).show();return;}
  sheet("Планування зі світлом","Знайди спільний безперервний плановий проміжок сьогодні або завтра.",l->{
   ArrayList<JSONObject> places=new ArrayList<>();ArrayList<Toggle> checks=new ArrayList<>();for(int i:placeOrder()){JSONObject p=addresses.optJSONObject(i);if(p==null)continue;Toggle t=alertSwitch(placeName(p)+" · "+p.optString("group").replace("GPV",""),i==selected);add(l,t,6);places.add(p);checks.add(t);}
   add(l,text("Мінімальна тривалість (хв)",14,TEXT,true),12);EditText minutes=numberField("15–1440",60);minutes.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});minutes.setText(String.valueOf(prefs.getInt("planMinimum125",60)));add(l,minutes,6);
   LinearLayout presets=column();for(int[] options:new int[][]{{15,30,60},{90,120,180}}){LinearLayout line=row();for(int n:options)weighted(line,action(n+" хв",()->minutes.setText(String.valueOf(n))),6);add(presets,line,4);}add(l,presets,4);
   LinearLayout result=column();Runnable search=()->{
    result.removeAllViews();int need;try{need=number(minutes,15,1440);}catch(Exception e){minutes.setError("15–1440 хв");return;}prefs.edit().putInt("planMinimum125",need).apply();
    ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);ArrayList<int[]> schedules=new ArrayList<>();ArrayList<String> unavailable=new ArrayList<>();int count=0;for(int i=0;i<places.size();i++)if(checks.get(i).isChecked()){count++;JSONObject p=places.get(i);String region=p.optString("region"),g=p.optString("group");AddressSchedules.Snapshot s=AddressSchedules.read(this,region);if(!"current".equals(Reliability.freshness(s.data,region,s.checked,now.toInstant().toEpochMilli()))){unavailable.add(placeName(p));continue;}int[] today=ScheduleData.slots(s.data,g,now.toLocalDate()),tomorrow=ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1));if(!ScheduleWindow.hasData(today)&&!ScheduleWindow.hasData(tomorrow)){unavailable.add(placeName(p));continue;}int[] all=Arrays.copyOf(today,96);System.arraycopy(tomorrow,0,all,48,48);schedules.add(all);}
    if(count==0){add(result,text("Обери хоча б одну адресу.",14,AMBER,true),6);return;}
    if(!unavailable.isEmpty()){add(result,text("Немає підтверджених графіків: "+String.join(", ",unavailable)+". Спільний час не можна визначити.",14,AMBER,true),6);return;}
    List<PowerPlanner.Window> windows=PowerPlanner.find(schedules,now,need);if(windows.isEmpty())add(result,text("Немає підтвердженого спільного проміжку потрібної тривалості.",14,DIM,false),8);
    PowerPlanner.Window longest=null;for(PowerPlanner.Window window:windows){if(longest==null||Duration.between(window.start,window.end).compareTo(Duration.between(longest.start,longest.end))>0)longest=window;}if(longest!=null)add(result,text("Найдовший доступний проміжок: "+ScheduleWindow.duration(Duration.between(longest.start,longest.end).toMillis()),15,GREEN,true),8);
    for(PowerPlanner.Window window:windows){LinearLayout box=panel();String start=window.start.format(DateTimeFormatter.ofPattern("dd.MM HH:mm")),end=window.end.format(DateTimeFormatter.ofPattern("dd.MM HH:mm"));add(box,text(start+" – "+end,15,GREEN,true),0);add(box,text(ScheduleWindow.duration(Duration.between(window.start,window.end).toMillis()),13,DIM,false),4);add(box,action("Додати до календаря",()->calendarExport150(window.start,window.end)),6);add(result,box,7);}
    add(result,text("Лише опубліковані планові ON-інтервали. Можливі й невідомі години не враховано. Це не гарантія фактичного світла.",12,DIM,false),8);Motion.wire(result);Motion.enter(result,dp(5));
   };plannerRefresh150=search;add(l,sheetButton("Знайти проміжки",true,search),10);add(l,result,8);search.run();for(Toggle check:checks)check.setOnCheckedChangeListener((v,on)->search.run());minutes.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence q,int a,int c,int f){}public void onTextChanged(CharSequence q,int a,int b,int c){}public void afterTextChanged(android.text.Editable e){search.run();}});
  }).setOnDismissListener(d->plannerRefresh150=null);
 }

 private void sortAddresses(){sheet("Порядок адрес","Основна адреса завжди перша. Переміщуй інші адреси стрілками.",l->{Runnable[] draw=new Runnable[1];draw[0]=()->{l.removeAllViews();List<Integer> order=placeOrder();for(int pos=0;pos<order.size();pos++){int index=order.get(pos);JSONObject entry=addresses.optJSONObject(index);if(entry==null)continue;LinearLayout line=row();weighted(line,text(placeName(entry)+(entry.optBoolean("pinned")?" · Основна":""),15,TEXT,true),0);for(int delta:new int[]{-1,1}){int other=pos+delta;if(other<0||other>=order.size())continue;int target=order.get(other);JSONObject next=addresses.optJSONObject(target);if(entry.optBoolean("pinned")||next.optBoolean("pinned"))continue;TextView arrow=action(delta<0?"↑":"↓",()->{try{JSONObject current=addresses.optJSONObject(selected);addresses.put(index,next);addresses.put(target,entry);for(int k=0;k<addresses.length();k++)if(addresses.optJSONObject(k)==current)selected=k;persist();render();draw[0].run();}catch(Exception ignored){}});arrow.setContentDescription(delta<0?"Вище":"Нижче");fixed(line,arrow,48,48,4);}add(l,line,6);}Motion.wire(l);};draw[0].run();});}
 private int[] comparisonCells(JSONObject p,LocalDate day){String r=p.optString("region"),g=p.optString("group");AddressSchedules.Snapshot s=AddressSchedules.read(this,r);return "current".equals(Reliability.freshness(s.data,r,s.checked,System.currentTimeMillis()))?ScheduleData.slots(s.data,g,day):new int[48];}
 private View dayScale(int[] cells){View bar=new View(this){@Override protected void onDraw(android.graphics.Canvas c){android.graphics.Paint p=new android.graphics.Paint();for(int i=0;i<48;i++){p.setColor(scheduleInk(cells[i]));float x=getWidth()*i/48f,end=getWidth()*(i+1)/48f;c.drawRect(x,0,Math.max(x,end-1),getHeight(),p);}}};StringBuilder desc=new StringBuilder();for(int i=0;i<48;){int j=i+1;while(j<48&&cells[j]==cells[i])j++;desc.append(Schedule.time(i)).append("–").append(Schedule.time(j)).append(" ").append(Schedule.name(cells[i])).append("; ");i=j;}bar.setContentDescription(desc.toString());bar.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(24)));return bar;}
 private void compareSchedules(){sheet("Порівняння графіків","Спільна шкала 00:00–24:00 · тільки планові дані",l->{if(addresses.length()<2){add(l,text("Додай щонайменше дві адреси.",14,DIM,false),10);return;}LinearLayout results=column();Runnable[] draw=new Runnable[1];java.util.ArrayList<JSONObject> entries=new java.util.ArrayList<>();java.util.ArrayList<Toggle> checks=new java.util.ArrayList<>();for(int i:placeOrder()){JSONObject e=addresses.optJSONObject(i);Toggle check=alertSwitch(placeName(e),true);entries.add(e);checks.add(check);add(l,check,4);}Toggle tomorrow=alertSwitch("Завтра",false);add(l,tomorrow,8);draw[0]=()->{results.removeAllViews();LocalDate day=LocalDate.now(Schedule.ZONE).plusDays(tomorrow.isChecked()?1:0);add(results,text("00:00          06:00          12:00          18:00      24:00",10,DIM,false),4);for(int i=0;i<entries.size();i++)if(checks.get(i).isChecked()){JSONObject e=entries.get(i);int[] cells=comparisonCells(e,day);add(results,text(placeName(e)+" · "+e.optString("group").replace("GPV",""),14,TEXT,true),8);View bar=dayScale(cells);results.addView(bar,new LinearLayout.LayoutParams(-1,dp(24)));add(results,text("Є: "+hoursLabel(ScheduleWindow.count(cells,Schedule.ON))+" · Немає: "+hoursLabel(ScheduleWindow.count(cells,Schedule.OFF))+" · Невідомо: "+hoursLabel(ScheduleWindow.count(cells,Schedule.UNKNOWN)),11,DIM,false),4);}add(results,text("Зелений — є · червоний — немає · жовтий — можливо · сірий — невідомо",12,DIM,false),9);};for(Toggle check:checks)check.setOnCheckedChangeListener((v,on)->draw[0].run());tomorrow.setOnCheckedChangeListener((v,on)->draw[0].run());add(l,results,8);draw[0].run();});}
 private int[] historyCells(JSONObject entry,LocalDate day){int[] cells=new int[48];try{JSONObject history=new JSONObject(prefs.getString("history_"+entry.optString("region"),"{}"));JSONObject date=history.optJSONObject(day.toString()),hours=date==null?null:date.optJSONObject(entry.optString("group"));if(hours!=null)for(int i=0;i<48;i++)cells[i]=Schedule.half(hours.optString(String.valueOf(i/2+1)),i%2);}catch(Exception ignored){}return cells;}
 private void calendarHistory(){tab=3;addressDetail=false;render();}
 private void exportSchedule(JSONObject entry){String r=entry.optString("region"),g=entry.optString("group");LocalDate day=LocalDate.now(Schedule.ZONE);AddressSchedules.Snapshot s=AddressSchedules.read(this,r);int[] cells=ScheduleData.slots(s.data,g,day);String fresh=Reliability.freshness(s.data,r,s.checked,System.currentTimeMillis());if(!ScheduleWindow.hasData(cells)){Toast.makeText(this,"Немає графіка для експорту",Toast.LENGTH_SHORT).show();return;}sheet("Експорт PNG","Адреса та назва приховані. Плановий графік.",l->{android.graphics.Bitmap image=ScheduleImage.render(regionName(r),g.replace("GPV",""),day,cells,fresh,s.checked);ImageView preview=new ImageView(this);preview.setImageBitmap(image);preview.setAdjustViewBounds(true);add(l,preview,8);add(l,sheetButton("Поділитися PNG",true,()->{try{File dir=new File(getCacheDir(),"shares");if(!dir.exists()&&!dir.mkdirs())throw new IOException();File f=new File(dir,"schedule.png");try(FileOutputStream out=new FileOutputStream(f)){image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}Uri uri=androidx.core.content.FileProvider.getUriForFile(this,"ua.lampa.app.updates",f);Intent send=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);send.setClipData(ClipData.newRawUri("Графік",uri));startActivity(Intent.createChooser(send,"Поділитися графіком"));}catch(Exception ex){Toast.makeText(this,"Не вдалося створити PNG",Toast.LENGTH_SHORT).show();}}),8);});}
 private void tileSettings(){List<String> names=new ArrayList<>();for(int i=0;i<addresses.length();i++)names.add((i+1)+". "+placeName(addresses.optJSONObject(i)));if(names.isEmpty()){Toast.makeText(this,"Додай адресу",Toast.LENGTH_SHORT).show();return;}pick("Плитка Android","Обери адресу для шторки",names,false,value->{JSONObject e=addresses.optJSONObject(names.indexOf(value));prefs.edit().putString("tileAddress",Alerts.key(e)).apply();android.service.quicksettings.TileService.requestListeningState(this,new ComponentName(this,PowerTile.class));sheet("Плитка готова","Відкрий редагування швидких налаштувань Android і додай «ЛампоСвіт». Назва адреси у шторці не показується.",l->{});});}
 private void bugReport(){sheet("Звіт про помилку","Перевір діагностику перед надсиланням. Адреси, токени та координати не додаються.",l->{for(String category:new String[]{"Інтерфейс","Віджети","Графік","Сповіщення","Інше"})add(l,sheetButton(category,false,()->{String report="ЛампоСвіт "+versionDisplay125()+"\nAndroid "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")\nКатегорія: "+category;new AlertDialog.Builder(this).setTitle("Перегляд звіту").setMessage(report).setNegativeButton("Скасувати",null).setPositiveButton("Поділитися",(d,w)->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,report),"Надіслати звіт"))).show();}),6);add(l,sheetButton("Telegram підтримки",false,()->openLink("https://t.me/lamposvit?direct")),8);});}

 private String trustLabel(JSONObject j){if(j==null||j.optBoolean("failed"))return "";String trust=j.optString("trust","");String label=trust.equals("high")?"висока":trust.equals("medium")?"середня":trust.equals("low")?"низька":"недостатньо даних";return " · Довіра: "+label;}
 private void refreshCommunityCounts(){Set<String> visible=new HashSet<>();if(tab==0&&!reportCardKey.isEmpty())visible.add(reportCardKey);if(!reportDetailKey.isEmpty())visible.add(reportDetailKey);for(String key:visible){int n=key.indexOf('|');if(n>0)loadReports(key.substring(0,n),key.substring(n+1),"read",false);}}
 private void communityPreferences(LinearLayout root){for(String[] option:new String[][]{{"communityDiscrepancy","Розбіжності з графіком"},{"communityReminder","Нагадати оновити мій голос"}}){Toggle t=alertSwitch(option[1],prefs.getBoolean(option[0],false));t.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean(option[0],on).apply();if(on&&Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this))requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);Alerts.configure(this,true);});add(root,t,6);}add(root,text("Лише добровільні повідомлення. Розбіжності не змінюють офіційний графік. Фонові перевірки залежать від Android.",12,DIM,false),5);}
 private String houseKey(JSONObject p){return "house_"+Alerts.key(p);}
 private void houseStatus(JSONObject entry){String key=houseKey(entry),code=prefs.getString(key,"");if(code.isEmpty()){sheet("Статус будинку","Приватна група за випадковим кодом. Не передавай точну адресу. Голоси зберігаються 30 хвилин; статус доступний лише за достатньої кількості узгоджених повідомлень.",l->{add(l,sheetButton("Створити приватну групу",true,()->{byte[] bytes=new byte[32];new java.security.SecureRandom().nextBytes(bytes);StringBuilder b=new StringBuilder();for(byte x:bytes)b.append(String.format(Locale.ROOT,"%02x",x&255));prefs.edit().putString(key,b.toString()).apply();houseStatus(entry);}),8);EditText input=new EditText(this);input.setSingleLine(true);input.setHint("Код запрошення");input.setTextColor(fg(TEXT));add(l,input,10);add(l,sheetButton("Приєднатися",false,()->{String value=input.getText().toString().trim().toLowerCase(Locale.ROOT);if(!value.matches("[a-f0-9]{64}")){input.setError("Потрібен код із 64 символів");return;}prefs.edit().putString(key,value).apply();houseStatus(entry);}),8);});return;}sheet("Статус будинку","Приватний код · не офіційний графік. Не публікуй код відкрито.",l->{TextView result=text("Перевіряємо повідомлення…",15,TEXT,true);add(l,result,12);LinearLayout controls=row();weighted(controls,sheetButton("Є світло",false,()->houseRequest(entry,code,"on",result)),0);weighted(controls,sheetButton("Немає",false,()->houseRequest(entry,code,"off",result)),6);add(l,controls,8);add(l,sheetButton("Оновити",false,()->houseRequest(entry,code,"read",result)),6);add(l,sheetButton("Скопіювати код запрошення",false,()->copyLink(code)),6);add(l,sheetButton("Вийти та видалити мій голос",false,()->houseRequest(entry,code,"leave",result)),8);houseRequest(entry,code,"read",result);});}
 private void houseRequest(JSONObject entry,String code,String state,TextView result){if(!code.equals(prefs.getString(houseKey(entry),""))){result.setText("Групу залишено.");return;}String token=installation("reportId");result.setText("Оновлення…");reportsWorker.execute(()->{try{JSONObject value=apiPost("/house",new JSONObject().put("code",code).put("token",token).put("state",state.equals("leave")?"clear":state));runOnUiThread(()->{if(isDestroyed())return;if(state.equals("leave")){prefs.edit().remove(houseKey(entry)).apply();result.setText("Голос видалено. Ти вийшов із групи.");return;}String status=value.optString("status"),mine=value.optString("myState");result.setText((status.equals("on")?"За повідомленнями: світло є":status.equals("off")?"За повідомленнями: світла немає":"Недостатньо узгоджених повідомлень")+(mine.isEmpty()?"":" · Твій голос: "+(mine.equals("on")?"є":"немає")));});}catch(Exception ex){runOnUiThread(()->{if(!isDestroyed())result.setText("Сервіс недоступний. Спробуй пізніше.");});}});}

 private boolean addressPreferencesDirty=false;
 private final Runnable applyAddressPreferences=()->flushAddressPreferences();
 private final Runnable apiPreferenceRefresh=()->{if(!isDestroyed()){Alerts.configure(this,true);lastAttempt=0;refresh(false,false);}};
 private void saveAddressPreference(){prefs.edit().putString("addresses",addresses.toString()).apply();addressPreferencesDirty=true;handler.removeCallbacks(applyAddressPreferences);handler.postDelayed(applyAddressPreferences,350);}
 private void flushAddressPreferences(){if(!addressPreferencesDirty||prefs==null)return;addressPreferencesDirty=false;handler.removeCallbacks(applyAddressPreferences);persist();Alerts.configure(this,true);}
 private void watchText(EditText e,Runnable run){e.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){run.run();}public void afterTextChanged(android.text.Editable e){}});}
 private boolean saveNumber(JSONObject target,String key,EditText input,int min,int max){try{int n=number(input,min,max);target.put(key,n);input.setError(null);return true;}catch(Exception e){return false;}}
 private LocalDate calendarDate;
 private void calendarPage(){
  add(root,text("Календар",25,TEXT,true),12);if(addresses.length()==0){add(root,text("Спочатку додай адресу.",14,DIM,false),8);add(root,action("Додати адресу",this::addLocation),8);return;}
  JSONObject entry=null;String key=prefs.getString("calendarAddress","");for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&key.equals(Alerts.key(p)))entry=p;}
  if(entry==null)entry=addresses.optJSONObject(selected>=0?selected:0);if(entry==null)return;final JSONObject address=entry;
  LinearLayout selector=row();selector.setPadding(dp(12),dp(10),dp(12),dp(10));selector.setBackground(shape(PANEL,16));fixed(selector,new Glyph(this,theme,placeIcon(address),placeColor(address)),26,30,0);LinearLayout labels=column();add(labels,text(placeName(address),16,TEXT,true),0);add(labels,text("Підчерга "+address.optString("group").replace("GPV",""),12,DIM,false),3);weighted(selector,labels,8);fixed(selector,new Glyph(this,theme,"swap",DIM),26,30,4);selector.setContentDescription("Обрати адресу календаря");selector.setOnClickListener(v->{List<String> names=new ArrayList<>();for(int i=0;i<addresses.length();i++)names.add((i+1)+". "+placeName(addresses.optJSONObject(i)));pick("Календар","Обери адресу",names,true,value->{JSONObject p=addresses.optJSONObject(names.indexOf(value));if(p!=null){prefs.edit().putString("calendarAddress",Alerts.key(p)).apply();render();}});});add(root,selector,10);
  LocalDate today=LocalDate.now(Schedule.ZONE),first=today.minusDays(13);if(calendarDate==null||calendarDate.isBefore(first)||calendarDate.isAfter(today)){try{calendarDate=LocalDate.parse(prefs.getString("calendarDate",today.toString()));}catch(Exception ex){calendarDate=today;}if(calendarDate.isBefore(first)||calendarDate.isAfter(today))calendarDate=today;}
  LinearLayout card=panel();add(card,text("Останні 14 днів",18,TEXT,true),0);add(card,text(first.format(DateTimeFormatter.ofPattern("dd.MM"))+" – "+today.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),12,DIM,false),3);for(int week=0;week<2;week++){LinearLayout line=row();for(int col=0;col<7;col++){LocalDate date=first.plusDays(week*7+col);int[] cells=calendarCells(address,date);boolean present=ScheduleWindow.hasData(cells),active=date.equals(calendarDate);LinearLayout cell=column();cell.setGravity(Gravity.CENTER);cell.setPadding(0,dp(7),0,dp(7));GradientDrawable bg=shape(active?0xff393324:0xff292b32,10);if(active)bg.setStroke(dp(1.5f),accent());cell.setBackground(bg);TextView wd=text(date.format(DateTimeFormatter.ofPattern("EE",new Locale("uk","UA"))),10,DIM,false);centerAdd(cell,wd,-2,-2,0);centerAdd(cell,text(String.valueOf(date.getDayOfMonth()),16,active?AMBER:TEXT,true),-2,-2,3);View dot=new View(this);dot.setBackground(shape(present?GREEN:DIM,5));centerAdd(cell,dot,5,5,4);cell.setContentDescription(date.toString()+(present?", є історія":", немає історії")+(active?", обрано":""));cell.setOnClickListener(v->{calendarDate=date;prefs.edit().putString("calendarDate",date.toString()).apply();render();if(calendarDetail!=null)Motion.enter(calendarDetail,dp(5));});weighted(line,cell,col==0?0:4);}add(card,line,6);}add(card,text("Зелена точка — є збережений графік",11,DIM,false),7);add(root,card,10);
  calendarDetail=panel();int[] cells=calendarCells(address,calendarDate);add(calendarDetail,text(calendarDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy",new Locale("uk","UA"))),18,TEXT,true),0);add(calendarDetail,text("Плановий графік · не фактичний стан",12,DIM,false),4);if(!ScheduleWindow.hasData(cells))add(calendarDetail,text("Немає збережених даних",14,DIM,false),10);else{IntervalTimeline timeline=new IntervalTimeline(this,theme);for(int i=0;i<48;){int end=i+1;while(end<48&&cells[end]==cells[i])end++;int state=cells[i];LinearLayout item=column();item.setPadding(dp(10),dp(9),dp(10),dp(9));item.setMinimumHeight(dp(44));item.setBackground(shape(tint(state),11));item.setTag(state);LinearLayout band=row();fixed(band,new Glyph(this,theme,state==Schedule.ON?"zap":state==Schedule.OFF?"zap-off":"info",color(state)),20,24,0);weighted(band,text(shortState(state),14,TEXT,true),6);band.addView(text(Schedule.time(i)+"–"+Schedule.time(end),13,DIM,false));add(item,band,0);timeline.addInterval(item);i=end;}add(calendarDetail,timeline,8);LinearLayout totals=row();weighted(totals,scheduleTotal("Зі світлом",ScheduleWindow.count(cells,Schedule.ON),Schedule.ON),0);weighted(totals,scheduleTotal("Без світла",ScheduleWindow.count(cells,Schedule.OFF),Schedule.OFF),8);add(calendarDetail,totals,8);int unknown=ScheduleWindow.count(cells,Schedule.UNKNOWN),maybe=ScheduleWindow.count(cells,Schedule.MAYBE);if(unknown+maybe>0)add(calendarDetail,text("Невідомо: "+hoursLabel(unknown)+" · Можливо: "+hoursLabel(maybe),12,DIM,false),7);}add(root,calendarDetail,10);
 }
 private LinearLayout calendarDetail;
 private int[] calendarCells(JSONObject p,LocalDate day){int[] cells=historyCells(p,day);if(day.equals(LocalDate.now(Schedule.ZONE))){AddressSchedules.Snapshot s=AddressSchedules.read(this,p.optString("region"));int[] cached=ScheduleData.slots(s.data,p.optString("group"),day);if("current".equals(Reliability.freshness(s.data,p.optString("region"),s.checked,System.currentTimeMillis()))&&ScheduleWindow.hasData(cached))return cached;}return cells;}
}
