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
 private void regionPicker(java.util.function.Consumer<String> done){List<String> names=new ArrayList<>(Arrays.asList(REGION_NAMES));names.sort(java.text.Collator.getInstance(Locale.forLanguageTag("uk")));pick("Область","Обери область та оператора",names,true,name->done.accept(REGION_IDS[Arrays.asList(REGION_NAMES).indexOf(name)]));}
 private void loadCache(String id){AddressSchedules.Snapshot s=AddressSchedules.read(this,id);data=s.data;fetched=s.checked;source=data==null?"":data.optString("source",prefs.getString("source_"+id,""));}
 private void storeCache(String id,JSONObject j,String origin,long at){prefs.edit().putString("data_"+id,j.toString()).putString("source_"+id,origin).putLong("fetched_"+id,at).apply();if(region.equals(id)){data=j;source=origin;fetched=at;}}
 private boolean snowEnabled(){return prefs.getBoolean("snow",true)&&LocalDate.now(Schedule.ZONE).getMonthValue()==12;}
 private final long snowEpoch=SystemClock.uptimeMillis();
 private boolean foreground=false;private long lastLocalStatus=0;
 private void decorateHero(LinearLayout hero){add(root,hero,14);}
 private LampoTheme theme;
 private final ExecutorService executor=Executors.newSingleThreadExecutor();
 private final ExecutorService scheduleExecutor=Executors.newSingleThreadExecutor();
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable ticker=new Runnable(){public void run(){if(!isFinishing()&&foreground){if(System.currentTimeMillis()-lastAttempt>=Reliability.poll(MainActivity.this))refresh(false,false);if(tab==0){refreshOverview(false);updateLive();}if(SystemClock.elapsedRealtime()-lastLocalStatus>=60000){lastLocalStatus=SystemClock.elapsedRealtime();ScheduleWidget.refresh(MainActivity.this);Alerts.status(MainActivity.this);}if(SystemClock.elapsedRealtime()-lastUsage>=240000){lastUsage=SystemClock.elapsedRealtime();sendUsage();}handler.postDelayed(this,30000);}}};
 private SharedPreferences prefs; private JSONArray addresses=new JSONArray(); private int selected=-1,offset=0; private JSONObject data;
 private String group="",message="",source=""; private boolean busy=false;private boolean showRefreshProgress=false;private long refreshStarted=0;
 private final Runnable progressTimeout=()->{showRefreshProgress=false;updateMetadata();};
 private long lastAttempt=0,fetched=0; private ScrollView scroll; private LinearLayout root; private HorizontalScrollView placesScroll; private int placesOffset=0; private boolean revealPlace=false; private Snow snowOverlay;
 @Override public void onCreate(Bundle state){prefs=getSharedPreferences("lampa",MODE_PRIVATE);theme=new LampoTheme(this,prefs);if(light())setTheme(android.R.style.Theme_Material_Light_NoActionBar);super.onCreate(state);if(getResources().getConfiguration().smallestScreenWidthDp<600)setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);if(state!=null){tab=state.getInt("tab",0);addressDetail=state.getBoolean("addressDetail",false);}group=prefs.getString("group","");source=prefs.getString("source","");try{addresses=new JSONArray(prefs.getString("addresses","[]"));}catch(Exception ignored){} selected=prefs.getInt("selectedAddress",-1);for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&p.optBoolean("pinned",false)){selected=i;break;}}JSONObject initial=addresses.optJSONObject(selected);if(initial!=null)group=initial.optString("group","");else if(addresses.length()>0){selected=0;initial=addresses.optJSONObject(0);if(initial!=null)group=initial.optString("group","");}fetched=prefs.getLong("fetched",0);try{data=new JSONObject(prefs.getString("data","{}"));}catch(Exception ignored){}JSONObject e=addresses.optJSONObject(selected);region=e==null?"kyiv-region":e.optString("region","kyiv-region");if(!prefs.contains("data_kyiv-region")&&data!=null&&"kyiv-region".equals(data.optString("regionId"))){storeCache("kyiv-region",data,source,fetched);}loadCache(region);render();if(state==null)launchBulb();handler.post(()->{if(!isDestroyed()){Alerts.configure(this,true);refresh(false,false);refreshOverview(false);if(!handleWidget(getIntent()))handleShared(getIntent());}});}
 @Override public void onResume(){super.onResume();foreground=true;updateMetadata();if(snowOverlay!=null)snowOverlay.invalidate();watchNetwork();handler.removeCallbacks(ticker);handler.postDelayed(ticker,30000);if(prefs!=null){loadCache(region);refreshHome();Alerts.configure(this,false);ScheduleWidget.refresh(this);Alerts.status(this);Alerts.scan(this);explainUsage();sendUsage();long now=System.currentTimeMillis();if(prefs.getBoolean("autoUpdates",true)&&now-prefs.getLong("lastUpdateCheck",0)>21600000){prefs.edit().putLong("lastUpdateCheck",now).apply();Updates.check(this,executor,false);}}if(prefs!=null&&System.currentTimeMillis()-lastAttempt>Reliability.poll(this))refresh(false,false);}
 @Override public void onPause(){foreground=false;showRefreshProgress=false;handler.removeCallbacks(progressTimeout);updateMetadata();handler.removeCallbacks(ticker);stopNetwork();super.onPause();}
 @Override public void onDestroy(){handler.removeCallbacks(ticker);stopNetwork();if(locationDialog!=null)locationDialog.dismiss();geocodeExecutor.shutdownNow();executor.shutdownNow();scheduleExecutor.shutdownNow();handler.removeCallbacks(progressTimeout);addressExecutor.shutdownNow();reportsWorker.shutdownNow();addressSchedules.close();super.onDestroy();}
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
 private Dialog sheet(String title,String subtitle,java.util.function.Consumer<LinearLayout> content){
  Dialog d=new Dialog(this);LinearLayout body=column();body.setPadding(dp(18),dp(10),dp(18),dp(20));body.setBackground(shape(0xff202126,26));
  View handle=new View(this);handle.setBackground(shape(0xff55565f,4));centerAdd(body,handle,36,4,0);
  LinearLayout head=row();weighted(head,text(title,24,TEXT,true),0);TextView close=text("×",27,DIM,true);close.setGravity(Gravity.CENTER);close.setBackground(shape(0xff34353b,12));close.setContentDescription("Закрити");close.setOnClickListener(v->d.dismiss());fixed(head,close,48,48,6);add(body,head,10);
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
   if(search)query.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence q,int a,int c,int f){}public void onTextChanged(CharSequence q,int a,int before,int count){String k=q.toString().toLowerCase(Locale.ROOT).trim();visible.clear();for(String x:items)if(x.toLowerCase(Locale.ROOT).contains(k))visible.add(x);adapter.notifyDataSetChanged();empty.setVisibility(visible.isEmpty()?View.VISIBLE:View.GONE);}public void afterTextChanged(android.text.Editable e){}});
   list.setOnItemClickListener((parent,v,pos,id)->{String value=adapter.getItem(pos);if(value!=null){ref[0].dismiss();chosen.accept(value);}});
  });
 }
 private List<String> knownGroups(String id){List<String> known=new ArrayList<>();try{JSONObject cached=new JSONObject(prefs.getString("data_"+id,"{}"));JSONObject fact=cached.optJSONObject("fact"),days=fact==null?null:fact.optJSONObject("data");if(days!=null)for(String day:keys(days)){JSONObject dayObj=days.optJSONObject(day);for(String g:keys(dayObj))if(g.matches("GPV[0-9]+(?:\\.[0-9]+)?")&&!known.contains(g.substring(3)))known.add(g.substring(3));}}catch(Exception ignored){}
 if(known.isEmpty()&&id.equals("chernivtsi-oe")){for(int n=1;n<=12;n++)known.add(""+n);}if(known.isEmpty()){int count=id.equals("kyiv")?60:id.equals("dnipro")?18:6;for(int i=1;i<=count;i++){known.add(i+".1");if(count==6)known.add(i+".2");}}
 known.sort((a,b)->{int c=Integer.compare(Integer.parseInt(a.split("\\.")[0]),Integer.parseInt(b.split("\\.")[0]));return c==0?a.compareTo(b):c;});return known;}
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
 private void resolveEnteredAddress(String id,String city,String street,String house){
  lookupRegion=id;String base=LAMPO_API;
  if(base.isEmpty()||id.equals("kyiv-region")){addressFallback(id,city,street,house,"Автоматичний довідник цього оператора наразі недоступний.");return;}
  Dialog progress=sheet("Пошук підчерги",city+", "+street+", "+house,l->{ProgressBar p=new ProgressBar(this);centerAdd(l,p,38,38,16);});
  addressExecutor.execute(()->{List<String> found=new ArrayList<>();try{
   JSONArray path=new JSONArray();String[] values={city,street,house};
   for(int step=0;step<3;step++){String url=base+"/address?region="+id+"&path="+encodeSafe(path.toString())+"&q="+encodeSafe(values[step]);JSONObject res=new JSONObject(download(url,256*1024));
    if(res.has("error"))throw new IOException("Directory unavailable");JSONArray options=res.optJSONArray("options");if(options==null)throw new IOException("Unexpected directory");String match=null;
    for(int i=0;i<options.length();i++){JSONObject o=options.optJSONObject(i);if(o==null)continue;if(o.optString("label").trim().equalsIgnoreCase(values[step])){if(match!=null)throw new IOException("Ambiguous address");match=o.optString("id");}}
    if(match==null||match.isEmpty())throw new IOException("No exact match");path.put(match);
   }
   JSONObject res=new JSONObject(download(base+"/address?region="+id+"&path="+encodeSafe(path.toString()),256*1024));for(String g:arrayStrings(res.optJSONArray("groups"))){String value=g.startsWith("GPV")?g:"GPV"+g;if(value.matches("GPV[0-9]+(?:\\.[0-9]+)?")&&!found.contains(value))found.add(value);}
  }catch(Exception ignored){}
  runOnUiThread(()->{if(isDestroyed()||!progress.isShowing())return;progress.dismiss();if(found.isEmpty()){addressFallback(id,city,street,house,"Довідник не підтвердив підчергу цієї адреси.");return;}String label=city+", "+street+", "+house;lookupRegion=id;if(found.size()==1)confirmLocation(label,found.get(0),city,street,house,null);else pick("Обери свою підчергу",label,found,false,g->confirmLocation(label,g,city,street,house,null));});
  });
 }
 private void addressFallback(String id,String city,String street,String house,String detail){
  final Dialog[] d=new Dialog[1];d[0]=sheet("Підчергу не підтверджено",detail,l->{
   add(l,text(city+", "+street+", "+house,16,TEXT,true),12);
   add(l,sheetButton("Вказати підчергу вручну",true,()->{d[0].dismiss();lookupRegion=id;chooseForAddress(city,street,house);}),12);
   add(l,sheetButton("Перевірити на сайті оператора",false,()->openLink(site(id))),8);
   add(l,sheetButton("Виправити адресу",false,()->{d[0].dismiss();addressForm(id,city,street,house);}),8);
  });
 }
 private void chooseForAddress(String city,String street,String house){
  String id=lookupRegion;pick("Обери підчергу",city+", "+street+", "+house,knownGroups(id),true,g->{lookupRegion=id;final Dialog[] d=new Dialog[1];d[0]=sheet("Підтвердити адресу",city+", "+street+", "+house,l->{add(l,text("Підчерга "+g,22,AMBER,true),14);add(l,text("Обрано вручну, оператором не підтверджено.",13,DIM,false),8);add(l,sheetButton("Зберегти адресу",true,()->{d[0].dismiss();saveLocation(city+", "+street+", "+house,"GPV"+g,false,city,street,house,null);}),12);});});
 }
 private static final int LOCATION_REQUEST=702;
 private void askLocation(){
  final Dialog[] d=new Dialog[1];d[0]=sheet("Визначити адресу","Лампо одноразово використовує місцезнаходження для підказки адреси. Системний геокодер може обробити координати. Лампо не зберігає координати.",l->{
   add(l,sheetButton("Дозволити та визначити",true,()->{d[0].dismiss();if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED||checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED)locateAddress();else requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,android.Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_REQUEST);}),14);
   add(l,sheetButton("Ввести вручну",false,()->{d[0].dismiss();regionPicker(id->addressForm(id,"","",""));}),8);
  });
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
  super.onRequestPermissionsResult(request,permissions,results);if(request==703){Alerts.configure(this,true);Alerts.scan(this);render();return;}if(request!=LOCATION_REQUEST)return;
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
   String city="",street="",admin="";
   if(list!=null&&!list.isEmpty()){android.location.Address addr=list.get(0);if(addr.getCountryCode()==null||"UA".equalsIgnoreCase(addr.getCountryCode())){city=addr.getLocality();if(city==null)city=addr.getSubAdminArea();street=addr.getThoroughfare();admin=addr.getAdminArea();}}
   final String c=city==null?"":city,st=street==null?"":street,area=admin==null?"":admin;
   ref[0].dismiss();String match=null;
   for(int i=0;i<REGION_NAMES.length;i++)if(REGION_NAMES[i].equalsIgnoreCase(area)){match=REGION_IDS[i];break;}
   if(match!=null)addressForm(match,c,st,"");else regionPicker(id->addressForm(id,c,st,""));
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
 private void selectAddress(int i){JSONObject a=addresses.optJSONObject(i);if(a==null)return;selected=i;group=a.optString("group","");String next=a.optString("region","kyiv-region");boolean changed=!next.equals(region);if(changed){region=next;loadCache(region);lastAttempt=0;message="";}persist();render();if(changed||fetched==0)refresh(false,false);}
 private class LeadPicker extends LinearLayout {
  final TreeSet<Integer> chosen=new TreeSet<>();final ArrayList<TextView> chips=new ArrayList<>();final LinearLayout extra;
  LeadPicker(int[] initial){super(MainActivity.this);setOrientation(VERTICAL);for(int n:initial)chosen.add(n);
   LinearLayout line=row();for(int n:new int[]{5,10,15,30,60}){TextView chip=text(n+" хв",13,TEXT,true);chip.setTag(n);chip.setGravity(Gravity.CENTER);chip.setMinHeight(dp(48));chip.setOnClickListener(v->{if(chosen.contains(n)){chosen.remove(n);}else if(chosen.size()<ReminderRules.MAX_LEADS)chosen.add(n);else {Toast.makeText(MainActivity.this,"До 5 нагадувань",Toast.LENGTH_SHORT).show();return;}update();});chips.add(chip);weighted(line,chip,chips.size()==1?0:4);}add(this,line,5);
   LinearLayout custom=row();EditText value=numberField("1–180",0);weighted(custom,value,0);TextView plus=sheetButton("+ Додати",false,()->{try{int n=Integer.parseInt(value.getText().toString());if(n<1||n>180||(!chosen.contains(n)&&chosen.size()>=5))throw new Exception();chosen.add(n);value.setText("");update();}catch(Exception e){value.setError("1–180 хв, до 5 значень");}});LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-2,-2);ap.leftMargin=dp(8);custom.addView(plus,ap);add(this,custom,5);extra=column();add(this,extra,2);update();
  }
  void update(){for(TextView v:chips){boolean yes=chosen.contains((Integer)v.getTag());v.setSelected(yes);v.setBackground(shape(yes?AMBER:0xff303137,12));v.setTextColor(fg(yes?BG:TEXT));v.setContentDescription(v.getText()+ (yes?", обрано":", не обрано"));}extra.removeAllViews();for(int n:chosen)if(n!=5&&n!=10&&n!=15&&n!=30&&n!=60){TextView chip=sheetButton(n+" хв  ×",false,()->{chosen.remove(n);update();});add(extra,chip,4);}Motion.wire(extra);}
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
   Toggle changes=alertSwitch("Зміни графіка",entry.optBoolean("notifyChanges",true)),emergency=alertSwitch("Аварійні відключення",entry.optBoolean("notifyEmergency",true)),cancel=alertSwitch("Скасування відключення",entry.optBoolean("notifyCancel",true)),tomorrow=alertSwitch("Графік на завтра",entry.optBoolean("notifyTomorrow",true)),charge=alertSwitch("Нагадати зарядити пристрої",entry.optBoolean("notifyCharge",false)),quiet=alertSwitch("Тихі години",entry.optBoolean("quiet",false));
   LeadPicker offTimes=new LeadPicker(Alerts.leads(entry,false)),onTimes=new LeadPicker(Alerts.leads(entry,true));
   add(l,master,10);if(!Alerts.allowed(this))add(l,text("Android блокує сповіщення. Налаштування збережуться, але потрібен системний дозвіл.",12,AMBER,true),5);add(l,text("НАГАДУВАННЯ · ДО 5 ЗНАЧЕНЬ",11,DIM,true),16);add(l,before,6);add(l,offTimes,4);add(l,restore,12);add(l,onTimes,4);add(l,text("ПОДІЇ",11,DIM,true),16);for(Toggle t:new Toggle[]{changes,emergency,cancel,tomorrow,charge})add(l,t,6);
   LinearLayout charging=column();EditText threshold=numberField("30–720 хв",entry.optInt("chargeDuration",180)),chargeLead=numberField("1–180 хв",entry.optInt("chargeLead",60));
   add(charging,text("Якщо відключення триває від (хв)",12,DIM,false),4);add(charging,threshold,4);add(charging,text("Нагадати за (хв)",12,DIM,false),6);add(charging,chargeLead,4);add(l,charging,4);
   add(l,quiet,12);LinearLayout quietRow=row();EditText startHour=numberField("0–23",entry.optInt("quietStart",22)),endHour=numberField("0–23",entry.optInt("quietEnd",7));startHour.setText(String.valueOf(entry.optInt("quietStart",22)));endHour.setText(String.valueOf(entry.optInt("quietEnd",7)));weighted(quietRow,text("З",14,DIM,false),0);weighted(quietRow,startHour,0);weighted(quietRow,text("До",14,DIM,false),8);weighted(quietRow,endHour,0);add(l,quietRow,4);
   Runnable update=()->{boolean on=master.isChecked();for(Toggle t:new Toggle[]{before,restore,changes,emergency,cancel,tomorrow,charge,quiet})t.setEnabled(on);offTimes.enabled(on&&before.isChecked());onTimes.enabled(on&&restore.isChecked());enableTree(charging,on&&charge.isChecked());enableTree(quietRow,on&&quiet.isChecked());};
   for(Toggle t:new Toggle[]{master,before,restore,charge,quiet})t.setOnCheckedChangeListener((v,on)->update.run());update.run();
   add(l,text("Сповіщення за графіком оператора. Android може затримувати доставку.",12,DIM,false),10);
   add(l,sheetButton("Зберегти",true,()->{try{int qStart=quiet.isChecked()?number(startHour,0,23):entry.optInt("quietStart",22),qEnd=quiet.isChecked()?number(endHour,0,23):entry.optInt("quietEnd",7);int[] off=master.isChecked()&&before.isChecked()?offTimes.values():Alerts.leads(entry,false),on=master.isChecked()&&restore.isChecked()?onTimes.values():Alerts.leads(entry,true);int duration=master.isChecked()&&charge.isChecked()?number(threshold,30,720):entry.optInt("chargeDuration",180),lead=master.isChecked()&&charge.isChecked()?number(chargeLead,1,180):entry.optInt("chargeLead",60);
    entry.put("quiet",quiet.isChecked()).put("quietStart",qStart).put("quietEnd",qEnd).put("notify",master.isChecked()).put("notifyBefore",before.isChecked()).put("notifyMinutes",off[0]).put("notifyLeads",Alerts.jsonLeads(off)).put("notifyRestore",restore.isChecked()).put("restoreMinutes",on[0]).put("restoreLeads",Alerts.jsonLeads(on)).put("notifyChanges",changes.isChecked()).put("notifyEmergency",emergency.isChecked()).put("notifyCancel",cancel.isChecked()).put("notifyTomorrow",tomorrow.isChecked()).put("notifyCharge",charge.isChecked()).put("chargeDuration",duration).put("chargeLead",lead);persist();}catch(Exception invalid){Toast.makeText(this,"Перевір обраний час та числові значення",Toast.LENGTH_LONG).show();return;}d[0].dismiss();if(master.isChecked()&&Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this))requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);else{Alerts.configure(this,true);Alerts.scan(this);}render();}),12);
   add(l,sheetButton("Перевірити сповіщення",false,this::notificationTest),8);add(l,sheetButton("Звуки й канали Android",false,()->{Alerts.channels(this);startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}),8);
  });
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
 private void placeActions(int index){JSONObject a=addresses.optJSONObject(index);if(a==null)return;final Dialog[] d=new Dialog[1];d[0]=sheet(placeName(a),placeDetail(a),l->{
  add(l,sheetButton(a.optBoolean("pinned",false)?"Відкріпити основну адресу":"Закріпити як основне",true,()->{d[0].dismiss();pinPlace(index);}),12);
  add(l,sheetButton("Редагувати назву та іконку",false,()->{d[0].dismiss();editPlace(index);}),8);
  if(!a.optBoolean("groupOnly",false))add(l,sheetButton("Перевірити підчергу",false,()->{d[0].dismiss();recheckAddress(index,a);}),8);
  if(!addressDetail&&addresses.length()>1)add(l,sheetButton("Сповіщення",false,()->{d[0].dismiss();notificationSettings(index);}),8);
  add(l,sheetButton("Поділитися графіком",false,()->{d[0].dismiss();shareAddress(a);}),8);
  add(l,sheetButton("Знайти час зі світлом",false,()->{d[0].dismiss();planning();}),8);
   add(l,sheetButton("Фактична наявність світла",false,()->{d[0].dismiss();community(a);}),8);
   add(l,sheetButton("Видалити адресу",false,()->{d[0].dismiss();removeAddress(index);}),8);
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
  LinearLayout body=new LinearLayout(this){
   @Override protected void onMeasure(int w,int h){
    int limit=(int)(getResources().getDisplayMetrics().heightPixels*.86f);
    if(View.MeasureSpec.getMode(h)!=View.MeasureSpec.UNSPECIFIED)limit=Math.min(limit,View.MeasureSpec.getSize(h));
    super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(limit,View.MeasureSpec.AT_MOST));
   }
  };
  body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(18),dp(10),dp(18),dp(16));body.setBackground(shape(0xff202126,26));
  body.setFocusableInTouchMode(true);
  View handle=new View(this);handle.setBackground(shape(0xff55565f,4));centerAdd(body,handle,36,4,0);
  LinearLayout head=row();weighted(head,text("Редагувати адресу",24,TEXT,true),0);
  TextView close=text("×",27,DIM,true);close.setGravity(Gravity.CENTER);close.setBackground(shape(0xff34353b,12));close.setContentDescription("Закрити");close.setOnClickListener(v->d.dismiss());fixed(head,close,42,42,6);add(body,head,10);
  ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.setVerticalScrollBarEnabled(false);
  LinearLayout l=column();l.setPadding(0,0,0,dp(8));sc.addView(l,new FrameLayout.LayoutParams(-1,-2));
  LinearLayout.LayoutParams scrollParams=new LinearLayout.LayoutParams(-1,-2,1);scrollParams.topMargin=dp(6);body.addView(sc,scrollParams);
  add(l,text(placeDetail(a),14,DIM,false),0);
  add(l,text("Назва",14,DIM,true),12);
  EditText name=new EditText(this);name.setSingleLine(true);name.setTextColor(fg(TEXT));name.setHintTextColor(DIM);name.setHint("Наприклад, Дім");name.setText(a.optString("name",""));name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});name.setBackground(shape(0xff303137,13));name.setPadding(dp(12),dp(10),dp(12),dp(10));add(l,name,6);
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
    cells[k]=cell;cell.setContentDescription(PLACE_LABELS[k]);cell.setOnClickListener(v->{picked[0]=PLACE_ICONS[k];for(int j=0;j<cells.length;j++)if(cells[j]!=null)cells[j].setBackground(placeBackground(PLACE_ICONS[j].equals(picked[0])));});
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
    swatch.setContentDescription(COLOR_LABELS[k]);swatch.setOnClickListener(v->{selectedColor[0]=PLACE_COLORS[k];for(int j=0;j<swatches.length;j++)if(swatches[j]!=null)swatches[j].setBackground(placeBackground(PLACE_COLORS[j]==selectedColor[0]));for(Glyph g:previews)if(g!=null){g.ink=selectedColor[0];g.invalidate();}});
   }
   add(l,line,6);
  }
  add(body,sheetButton("Зберегти зміни",true,()->{try{a.put("name",name.getText().toString().trim());a.put("icon",picked[0]);a.put("iconColor",selectedColor[0]);}catch(JSONException ignored){}persist();d.dismiss();render();}),10);
  d.setContentView(body);Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
  Motion.wire(body);if(w!=null)w.setWindowAnimations(Motion.enabled(this)?R.style.LampoSheetAnimation:0);if(pendingOnboarding==index){pendingOnboarding=-1;d.setOnDismissListener(dialog->notificationHint(index));}body.requestFocus();d.show();if(w!=null){w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels,dp(560)),-2);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams attrs=w.getAttributes();attrs.dimAmount=.62f;w.setAttributes(attrs);}
 }
 private GradientDrawable placeBackground(boolean chosen){GradientDrawable b=shape(chosen?0xff393324:0xff25262c,16);b.setStroke(dp(chosen?2:1),chosen?fg(AMBER):surface(0xff393a42));return b;}
 private void manageAddresses(){final Dialog[] d=new Dialog[1];d[0]=sheet("Збережені адреси","Натисни, щоб обрати · затисни для налаштувань",l->{
  ScrollView sc=new ScrollView(this){@Override protected void onMeasure(int w,int h){int cap=Math.min(dp(460),(int)(getResources().getDisplayMetrics().heightPixels*.48f));super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(cap,View.MeasureSpec.AT_MOST));}};sc.setFillViewport(false);sc.setVerticalScrollBarEnabled(false);LinearLayout items=column();sc.addView(items);
  for(int i=0;i<addresses.length();i++){final int n=i;JSONObject a=addresses.optJSONObject(i);if(a==null)continue;LinearLayout item=row();item.setPadding(dp(12),dp(12),dp(8),dp(12));item.setMinimumHeight(dp(86));item.setBackground(placeBackground(i==selected));fixed(item,new Glyph(this,theme,placeIcon(a),placeColor(a)),30,34,0);LinearLayout labels=column();add(labels,text(placeName(a)+(a.optBoolean("pinned",false)?" · Основне":""),16,TEXT,true),0);add(labels,text(placeDetail(a),13,DIM,false),4);weighted(item,labels,10);TextView more=text("⋯",24,AMBER,true);more.setGravity(Gravity.CENTER);more.setContentDescription("Налаштування місця");fixed(item,more,44,44,4);more.setOnClickListener(v->{d[0].dismiss();placeActions(n);});item.setOnClickListener(v->{d[0].dismiss();selectAddress(n);});item.setOnLongClickListener(v->{d[0].dismiss();placeActions(n);return true;});add(items,item,8);}
  if(addresses.length()>0)add(l,sc,6);else add(l,text("Немає збережених місць",14,DIM,false),14);
  add(l,sheetButton("+  Додати адресу",true,()->{d[0].dismiss();addLocation();}),14);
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
   JSONObject added=new JSONObject().put("address",label).put("group",g).put("groupOnly",groupOnly).put("region",lookupRegion).put("city",city).put("street",street).put("house",house);if(!groupOnly&&lookupPath!=null)added.put("lookupPath",lookupPath).put("addressChecked",System.currentTimeMillis());applyNewAddressDefaults(added);addresses.put(added);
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
 private void about(){sheet("Про застосунок","ЛампоСвіт · "+versionName(),l->{add(l,text("Розробник: mufi4ek",16,TEXT,true),12);add(l,text("Неофіційні графіки операторів. Фактична наявність світла може відрізнятися. Адреси зберігаються локально; пошукові запити передаються джерелу або налаштованому серверу.",14,DIM,false),8);add(l,text("Джерело: "+(source.isEmpty()?"ще не завантажено":source),13,DIM,false),8);Toggle snow=alertSwitch("Зимове оформлення",prefs.getBoolean("snow",true));snow.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("snow",on).apply();renderAfterToggle();});add(l,snow,12);add(l,sheetButton("GitHub ↗",false,()->openLink("https://github.com/mufi4ek/lampo")),12);add(l,sheetButton("ДТЕК · outage-data-ua ↗",false,()->openLink("https://github.com/uapowerguardkit/outage-data-ua")),8);add(l,sheetButton("Обленерго · OE_OUTAGE_DATA ↗",false,()->openLink("https://github.com/yaroslav2901/OE_OUTAGE_DATA")),8);add(l,sheetButton("Повідомити про помилку ↗",false,()->openLink("https://t.me/OUTAGE_CHAT")),8);add(l,sheetButton("Вінницяобленерго · джерело ↗",false,()->openLink("https://github.com/vn-progr/gpv-voe-vinnytsia")),8);add(l,sheetButton("ЦЕК · джерело ↗",false,()->openLink("https://github.com/szheliab/DNIPRO_CEK_PARSER")),8);add(l,sheetButton("Чернівці · svitlyachok-data ↗",false,()->openLink("https://github.com/ABovsh/svitlyachok-data")),8);add(l,sheetButton("Офіційний сайт ДТЕК ↗",false,this::openOfficial),8);add(l,sheetButton("Ukraine Energy Monitor ↗",false,()->openLink("https://github.com/fastiuk/ukraine-energy-monitor")),8);add(l,sheetButton("Сервер кешу",false,this::cacheSettings),8);});}
 private String versionName(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "";}}
 private void cacheSettings(){final Dialog[] d=new Dialog[1];d[0]=sheet("Доступ до Lampo API","Ключ тестового доступу видає розробник. Він передається лише на api.lampo.pp.ua через HTTPS.",l->{
  EditText token=new EditText(this);token.setSingleLine(true);token.setTextColor(fg(TEXT));token.setHintTextColor(DIM);token.setHint("Ключ доступу");token.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);token.setText(prefs.getString("apiToken",""));add(l,token,12);
  add(l,sheetButton("Зберегти",true,()->{String value=token.getText().toString().trim();if(!value.isEmpty()&&!value.matches("[A-Za-z0-9_-]{32,128}")){token.setError("Некоректний ключ");return;}prefs.edit().putString("apiToken",value).putString("cacheBase",LAMPO_API).apply();Alerts.configure(this,true);d[0].dismiss();lastAttempt=0;refresh(false,false);}),12);
 });}
 private boolean tomorrowExpanded=false,todayExpanded=true;
 private String tomorrowKey="",todayKey="";
 private TextView liveCountdown,liveIntervalClock,livePublication,liveVerified,liveReload;
 private String lastVisualKey="";
 private int[] tabOffsets=new int[3];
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
  if(!"current".equals(freshness))add(card,text("suspended".equals(freshness)?"Плановий графік може не діяти":"Збережені планові дані",12,AMBER,true),5);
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
   LinearLayout band=row();TextView title=text(state==Schedule.ON?"Є":state==Schedule.OFF?"Немає":shortState(state),14,TEXT,true);weighted(band,title,0);TextView times=text(Schedule.time(k)+"–"+Schedule.time(end),14,DIM,false);times.setGravity(Gravity.END);band.addView(times,new LinearLayout.LayoutParams(-2,-2));add(item,band,0);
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
 private FrameLayout pageFrame;private LinearLayout shellFrame,navFrame;private ProgressBar progressStrip;private final LinearLayout[] navItems=new LinearLayout[3];private final Glyph[] navIcons=new Glyph[3];private final TextView[] navLabels=new TextView[3];private int renderedTab=-1,renderedAddress=-2;private String navAppearance="";
 private String visualKey(){if(overview())return overviewKey();if(group.isEmpty())return "empty";ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);LocalDate date=now.toLocalDate();int[] a=slots(date),b=slots(date.plusDays(1));int at=now.getHour()*2+now.getMinute()/30;String fresh=Reliability.freshness(data,region,fetched,System.currentTimeMillis());int[] previous=HistoryStore.previous(this,region,group,date,a),nextPrevious=HistoryStore.previous(this,region,group,date.plusDays(1),b);int active="current".equals(fresh)?a[at]:Schedule.UNKNOWN,begin=at,end=at+1;while(begin>0&&a[begin-1]==active&&previous[begin-1]==previous[at])begin--;while(end<48&&a[end]==active&&previous[end]==previous[at])end++;JSONObject attention=data==null?null:data.optJSONObject("attention"),st=data==null?null:data.optJSONObject("lastUpdateStatus");return region+"|"+group+"|"+selected+"|"+date+"|"+fresh+"|"+Arrays.toString(a)+"|"+Arrays.toString(b)+"|"+Arrays.toString(previous)+"|"+Arrays.toString(nextPrevious)+"|"+active+"|"+("current".equals(fresh)?begin+":"+end:"")+"|"+(attention==null?"":attention.optString("text"))+"|"+(st==null?"":st.optString("status"))+"|"+message;}
 private void setTextIfDifferent(TextView v,String value){if(v!=null&&!value.contentEquals(v.getText()))v.setText(value);}
 private void updateMetadata(){JSONObject f=fact();String updated=f==null?"":f.optString("update","");setTextIfDifferent(livePublication,"Оператор оновив: "+(updated.isEmpty()?"невідомо":updated));setTextIfDifferent(liveVerified,"Остання успішна перевірка: "+(fetched==0?"ще немає даних":Instant.ofEpochMilli(fetched).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))));setTextIfDifferent(liveReload,busy&&showRefreshProgress?"Оновлення…":"Оновити ↻");if(progressStrip!=null){progressStrip.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent()));progressStrip.setVisibility(busy&&showRefreshProgress&&foreground&&tab==0?View.VISIBLE:View.GONE);}}
 private void updateLive(){if(root==null||tab!=0)return;if(overview()){if(!visualKey().equals(lastVisualKey))render();return;}if(group.isEmpty())return;if(!visualKey().equals(lastVisualKey)){render();return;}ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int at=now.getHour()*2+now.getMinute()/30;
  if(liveIntervalClock!=null){String value="Зараз · "+now.format(DateTimeFormatter.ofPattern("HH:mm"));if(!value.contentEquals(liveIntervalClock.getText()))liveIntervalClock.setText(value);}
  if(liveCountdown!=null){ScheduleWindow w=new ScheduleWindow(slots(now.toLocalDate()),slots(now.toLocalDate().plusDays(1)),at);long target=w.target(now);if(target>0){String value=(w.state==Schedule.ON?"До вимкнення: ":"До увімкнення: ")+ScheduleWindow.duration(target-System.currentTimeMillis());if(!value.contentEquals(liveCountdown.getText()))liveCountdown.setText(value);}}
  updateMetadata();if(!reportCardKey.isEmpty()&&visibleBlock("community")&&!simpleHome())loadReports(region,group,"read",false);
 }
 private void refreshHome(){if(tab!=0)return;if(root==null||!visualKey().equals(lastVisualKey))render();else updateLive();}
 private void createShell(){
  pageFrame=new FrameLayout(this);shellFrame=column();shellFrame.setBackgroundColor(surface(BG));scroll=new PullScroll();scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);scroll.setBackgroundColor(surface(BG));shellFrame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  navFrame=row();navFrame.setBackground(shape(PANEL,0));LinearLayout.LayoutParams navParams=new LinearLayout.LayoutParams(-1,-2);navParams.setMargins(dp(12),dp(4),dp(12),dp(5));shellFrame.addView(navFrame,navParams);pageFrame.addView(shellFrame,new FrameLayout.LayoutParams(-1,-1));progressStrip=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progressStrip.setIndeterminate(true);progressStrip.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(accent()));progressStrip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);progressStrip.setVisibility(View.GONE);pageFrame.addView(progressStrip,new FrameLayout.LayoutParams(-1,dp(3),Gravity.TOP));setContentView(pageFrame);
  shellFrame.setOnApplyWindowInsetsListener((v,in)->{shellFrame.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)progressStrip.getLayoutParams();if(p.topMargin!=in.getSystemWindowInsetTop()){p.topMargin=in.getSystemWindowInsetTop();progressStrip.setLayoutParams(p);}return in.consumeSystemWindowInsets();});shellFrame.requestApplyInsets();
 }
 private void updateNav(){String appearance=homeMode()+"|"+accent();boolean rebuild=navItems[0]==null;boolean styleChanged=!appearance.equals(navAppearance);navAppearance=appearance;int active=tab==0?0:1;String[] tabs={"Головна","Налаштування"};
  navFrame.setBackground(theme.shape(PANEL,24));navFrame.setPadding(dp(8),dp(4),dp(8),dp(4));
  for(int k=0;k<2;k++){final int n=k;if(rebuild){LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setMinimumHeight(dp(54));item.setPadding(dp(4),dp(8),dp(4),dp(8));Glyph icon=new Glyph(this,theme,k==0?"home":"settings",DIM);centerAdd(item,icon,27,27,0);TextView label=text(tabs[k],12,DIM,true);label.setVisibility(View.GONE);item.setOnClickListener(v->{int next=n==0?0:2;if(tab!=next||addressDetail){addressDetail=false;tab=next;render();refreshOverview(false);}});weighted(navFrame,item,0);navItems[k]=item;navIcons[k]=icon;navLabels[k]=label;}
   LinearLayout item=navItems[k];Glyph icon=navIcons[k];TextView label=navLabels[k];int ink=active==k?AMBER:DIM;icon.ink=ink;icon.invalidate();label.setTextColor(fg(ink));label.setTextSize(simpleHome()?14:12);item.setSelected(active==k);item.setBackground(active==k?shape(0xff393324,18):null);item.setContentDescription(tabs[k]+(active==k?", обрано":""));Motion.press(item);
  }
 }
 private void syncSnow(){if(snowEnabled()){if(snowOverlay==null)snowOverlay=new Snow(this,theme,this::snowEnabled,()->foreground,snowEpoch);if(snowOverlay.getParent()==null)pageFrame.addView(snowOverlay,new FrameLayout.LayoutParams(-1,-1));snowOverlay.bringToFront();snowOverlay.invalidate();}else if(snowOverlay!=null&&snowOverlay.getParent()==pageFrame)pageFrame.removeView(snowOverlay);}
 private void launchBulb(){if(pageFrame==null||!Motion.enabled(this))return;FrameLayout overlay=new FrameLayout(this);overlay.setBackgroundColor(surface(BG));overlay.setClickable(true);overlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);ImageView bulb=new ImageView(this);bulb.setImageResource(R.drawable.ic_brand_bulb);bulb.setScaleType(ImageView.ScaleType.FIT_CENTER);FrameLayout.LayoutParams bp=new FrameLayout.LayoutParams(dp(76),dp(76),Gravity.CENTER);overlay.addView(bulb,bp);pageFrame.addView(overlay,new FrameLayout.LayoutParams(-1,-1));bulb.setAlpha(0f);bulb.setScaleX(.76f);bulb.setScaleY(.76f);
  Runnable remove=()->{if(overlay.getParent()==pageFrame)pageFrame.removeView(overlay);};overlay.setOnClickListener(v->remove.run());bulb.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(210).setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f)).withEndAction(()->overlay.animate().alpha(0f).setStartDelay(100).setDuration(180).withEndAction(remove).start()).start();handler.postDelayed(remove,650);
 }
 private void finishRender(int old,boolean animated){final LinearLayout current=root;final ScrollView sc=scroll;Motion.wire(current);updateMetadata();current.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){public boolean onPreDraw(){android.view.ViewTreeObserver observer=current.getViewTreeObserver();if(observer.isAlive())observer.removeOnPreDrawListener(this);if(root==current&&scroll==sc){sc.scrollTo(0,old);if(animated)Motion.enter(current,dp(5));}return true;}});}
 private void render(){
  if(prefs==null||isFinishing())return;boolean newShell=pageFrame==null;boolean tabChanged=renderedTab!=tab;boolean addressChanged=renderedAddress!=selected&&tab==0;if(tabChanged&&renderedTab>=0&&scroll!=null)tabOffsets[renderedTab]=scroll.getScrollY();int old=scroll==null?0:tabChanged?tabOffsets[tab]:scroll.getScrollY();if(placesScroll!=null)placesOffset=placesScroll.getScrollX();placesScroll=null;
  liveCountdown=null;liveIntervalClock=null;livePublication=null;liveVerified=null;liveReload=null;homeParts.clear();reportCardKey="";reportSummary=null;
  if(newShell)createShell();applyGlassBackground();if(newShell||tabChanged||!navAppearance.equals(homeMode()+"|"+accent()))updateNav();renderedTab=tab;renderedAddress=selected;
  if(root!=null){android.transition.TransitionManager.endTransitions(root);root.animate().cancel();}scroll.removeAllViews();root=column();int side=Math.max(dp(20),(getResources().getDisplayMetrics().widthPixels-dp(720))/2);root.setPadding(side,dp(14),side,dp(26));scroll.addView(root,new FrameLayout.LayoutParams(-1,-2));syncSnow();
  boolean animatePage=!newShell&&(tabChanged||addressChanged||renderedOverview!=overview());renderedOverview=overview();
  LinearLayout header=row();LinearLayout brand=row();ImageView bulb=new ImageView(this);bulb.setImageResource(R.drawable.ic_brand_bulb);bulb.setScaleType(ImageView.ScaleType.FIT_CENTER);TextView word=text("Ламп",26,TEXT,true);brand.addView(word,new LinearLayout.LayoutParams(-2,-2));fixed(brand,bulb,22,29,0);bulb.setTranslationY(dp(5));brand.addView(text("Світ",26,AMBER,true),new LinearLayout.LayoutParams(-2,-2));brand.setContentDescription("ЛампоСвіт");brand.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);weighted(header,brand,0);if(tab==0){if(overview()||group.isEmpty())headerAction(header,"plus","Додати адресу",this::addLocation);else{if(addresses.length()==1)headerAction(header,"plus","Додати адресу",this::addLocation);if(selected>=0)headerAction(header,"bell","Сповіщення",()->notificationSettings(selected));}}header.setMinimumHeight(dp(44));add(root,header,0);if(snowEnabled()){Garland garland=new Garland(this,theme);root.addView(garland,new LinearLayout.LayoutParams(-1,dp(27)));}
  if(tab==1){statistics();finishRender(old,animatePage);return;}if(tab==2){settingsPage();finishRender(old,animatePage);return;}
   if(overview()){renderOverview();lastVisualKey=visualKey();finishRender(old,animatePage);return;}
  if(group.isEmpty()){
   LinearLayout empty=column();empty.setGravity(Gravity.CENTER);empty.setPadding(dp(20),dp(28),dp(20),dp(28));empty.setBackground(shape(PANEL,22));centerAdd(empty,new Glyph(this,theme,"pin",DIM),60,60,0);TextView title=text("Додати адресу\nабо підчергу",25,TEXT,true);title.setGravity(Gravity.CENTER);centerAdd(empty,title,-1,-2,18);TextView hint=text("Обери, для кого показувати графік",14,DIM,false);hint.setGravity(Gravity.CENTER);centerAdd(empty,hint,-1,-2,10);TextView plus=action("+  Додати",this::addLocation);plus.setTextColor(BG);plus.setBackground(shape(AMBER,15));centerAdd(empty,plus,-1,-2,22);LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,0,1);ep.topMargin=dp(20);root.addView(empty,ep);lastVisualKey=visualKey();finishRender(old,animatePage);return;
  }
  JSONObject entry=addresses.optJSONObject(selected);
  {LinearLayout addr=row();addr.setPadding(dp(12),dp(10),dp(12),dp(10));addr.setBackground(shape(PANEL,16));fixed(addr,new Glyph(this,theme,entry==null?"pin":placeIcon(entry),entry==null?DIM:placeColor(entry)),28,30,0);LinearLayout at=column();String name=entry==null?regionName(region):placeName(entry);add(at,text(name,16,TEXT,true),0);add(at,text(entry==null?"Підчерга "+group.replace("GPV",""):placeDetail(entry),12,DIM,false),3);weighted(addr,at,9);Glyph sw=new Glyph(this,theme,"swap",DIM);fixed(addr,sw,34,34,6);addr.setContentDescription(name+", змінити адресу");addr.setOnClickListener(v->{if(addresses.length()>1){addressDetail=false;render();}else manageAddresses();});if(entry!=null)addr.setOnLongClickListener(v->{placeActions(selected);return true;});add(root,addr,18);}
  if(entry!=null&&!entry.optBoolean("groupOnly",false)&&entry.optLong("addressChecked",0)>0&&System.currentTimeMillis()-entry.optLong("addressChecked",0)>30L*86400000){final int n=selected;TextView recheck=text("Давно не перевіряли підчергу · Перевірити ›",12,AMBER,true);recheck.setPadding(0,dp(8),0,dp(8));recheck.setOnClickListener(v->recheckAddress(n,entry));add(root,recheck,6);}
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int idx=now.getHour()*2+now.getMinute()/30;int[] a=new int[96];System.arraycopy(slots(now.toLocalDate()),0,a,0,48);System.arraycopy(slots(now.toLocalDate().plusDays(1)),0,a,48,48);String freshness=Reliability.freshness(data,region,fetched,System.currentTimeMillis());lastVisualKey=visualKey();int state="current".equals(freshness)?a[idx]:Schedule.UNKNOWN;int from=idx,to=idx+1;while(from>0&&a[from-1]==state)from--;while(to<96&&a[to]==state)to++;
   String headline="suspended".equals(freshness)?"Графік не діє":"stale".equals(freshness)?"Графік застарів":state==Schedule.ON?"Зараз світло є":state==Schedule.OFF?"Зараз світла немає":state==Schedule.MAYBE?"Можливе відключення":"Графік недоступний";
   LinearLayout hero=row();hero.setPadding(dp(14),dp(14),dp(14),dp(14));hero.setBackground(state==Schedule.ON?gradient(0xff244c32,0xff13241c,18):state==Schedule.OFF?gradient(0xff54272b,0xff28191d,18):shape(PANEL,18));fixed(hero,new Glyph(this,theme,state==Schedule.OFF?"off":state==Schedule.UNKNOWN?"info":"bulb",color(state)),42,42,0);LinearLayout heroText=column();weighted(hero,heroText,12);add(heroText,text(headline,21,TEXT,true),0);
   ScheduleWindow window=new ScheduleWindow(Arrays.copyOf(a,48),Arrays.copyOfRange(a,48,96),idx);long target="current".equals(freshness)?window.target(now):0;
   if(state!=Schedule.UNKNOWN&&window.next!=Schedule.UNKNOWN&&window.end<96)add(heroText,text("Потім: "+shortState(window.next).toLowerCase(Locale.ROOT)+" · "+range(window.end,window.nextEnd),13,DIM,false),5);
   else add(heroText,text("current".equals(freshness)?"Далі невідомо":"Немає підтверджених даних",12,DIM,false),5);
   if(target>0){liveCountdown=text((state==Schedule.ON?"До вимкнення: ":"До увімкнення: ")+ScheduleWindow.duration(target-System.currentTimeMillis()),12,color(state),true);add(heroText,liveCountdown,4);}add(heroText,text("За графіком оператора",10,DIM,false),3);add(root,hero,12);
   if(!"current".equals(freshness))add(root,text("suspended".equals(freshness)?"Планові інтервали нижче можуть не діяти.":"Збережений графік · перевір актуальність",13,AMBER,true),8);
   int blockStart=root.getChildCount();
  if(entry!=null&&!simpleHome()&&visibleBlock("community"))communityCard(entry);
  captureBlock("community",blockStart);blockStart=root.getChildCount();
  todaySchedule(now.toLocalDate(),Arrays.copyOf(a,48),idx);captureBlock("today",blockStart);blockStart=root.getChildCount();
  tomorrowSchedule(now.toLocalDate().plusDays(1),Arrays.copyOfRange(a,48,96),freshness);captureBlock("tomorrow",blockStart);blockStart=root.getChildCount();
  JSONObject f=fact();String updated=f==null?"":f.optString("update","");livePublication=meta("cloud","Оператор оновив: "+(updated.isEmpty()?"невідомо":updated),14);liveVerified=meta("phone","Остання успішна перевірка: "+(fetched==0?"ще немає даних":Instant.ofEpochMilli(fetched).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))),4);captureBlock("source",blockStart);
  applyHomeBlocks();
  if(fetched>0&&((System.currentTimeMillis()-fetched)>1800000||providerOld(updated)))add(root,text("Дані можуть бути застарілими",12,AMBER,false),5);JSONObject st=data==null?null:data.optJSONObject("lastUpdateStatus");if(st!=null&&"error".equalsIgnoreCase(st.optString("status")))add(root,text("Джерело повідомляє про помилку оновлення",12,AMBER,false),5);if(!message.isEmpty())add(root,text(message,12,AMBER,false),5);JSONObject notice=data==null?null:data.optJSONObject("attention");if(notice!=null&&!notice.optString("text","").trim().isEmpty()){TextView warn=text("Повідомлення оператора ›",12,AMBER,true);warn.setPadding(0,dp(7),0,dp(7));warn.setOnClickListener(v->sheet("Повідомлення оператора",notice.optString("text"),l->{}));add(root,warn,4);}
  finishRender(old,animatePage);
 }
 private void shareAddress(JSONObject entry){
  String r=entry.optString("region"),g=entry.optString("group");if(!Arrays.asList(REGION_IDS).contains(r)||!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))return;
  String link="https://lampo-svit.pp.ua/share/"+r+"/"+g;
  sheet("Поділитися графіком","За замовчуванням — без адреси",l->{add(l,text(link,13,DIM,false),12);add(l,sheetButton("Копіювати посилання",true,()->copyLink(link)),10);add(l,sheetButton("Поділитися",false,()->sendLink(link)),8);add(l,sheetButton("Кілька графіків або з адресою",false,()->shareSelection(entry)),8);});
 }
 private void copyLink(String link){((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("ЛампоСвіт",link));Toast.makeText(this,"Скопійовано",Toast.LENGTH_SHORT).show();}
 private void sendLink(String link){startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,link),"Поділитися графіком"));}
 private void shareSelection(JSONObject initial){final Dialog[] d=new Dialog[1];d[0]=sheet("Обрати адреси","До 10 графіків · посилання дійсне 7 днів",l->{ScrollView sc=new ScrollView(this);LinearLayout list=column();sc.addView(list);ArrayList<CheckBox> choices=new ArrayList<>();ArrayList<JSONObject> entries=new ArrayList<>();for(int i=0;i<addresses.length();i++){JSONObject e=addresses.optJSONObject(i);if(e==null)continue;CheckBox c=new CheckBox(this);c.setText(placeName(e));c.setTextColor(fg(TEXT));c.setChecked(e==initial);add(list,c,4);entries.add(e);choices.add(c);}l.addView(sc,new LinearLayout.LayoutParams(-1,dp(Math.min(260,Math.max(48,entries.size()*48)))));Toggle include=alertSwitch("Включити адресу й назву",false);add(l,include,8);add(l,text("Лише люди з посиланням зможуть переглянути ці дані, але вони можуть переслати його іншим. Можна відкликати посилання.",13,DIM,false),8);add(l,sheetButton("Створити посилання",true,()->{JSONArray payload=new JSONArray();StringBuilder preview=new StringBuilder();try{for(int i=0;i<choices.size();i++)if(choices.get(i).isChecked()){JSONObject e=entries.get(i),row=new JSONObject().put("region",e.optString("region")).put("group",e.optString("group"));if(include.isChecked()){row.put("address",e.optString("address")).put("name",e.optString("name"));preview.append(e.optString("address")).append("\n");}else preview.append(regionName(e.optString("region"))).append(" · ").append(e.optString("group")).append("\n");payload.put(row);}}catch(Exception ignored){return;}if(payload.length()<1||payload.length()>10){Toast.makeText(this,"Обери від 1 до 10 адрес",Toast.LENGTH_SHORT).show();return;}new AlertDialog.Builder(this).setTitle("Підтвердити поширення").setMessage(preview.toString()+"\nПосилання можна переслати.").setNegativeButton("Скасувати",null).setPositiveButton("Створити",(x,y)->{d[0].dismiss();createShare(payload);}).show();}),10);});}
 private void createShare(JSONArray entries){executor.execute(()->{try{JSONObject result=apiPost("/shares",new JSONObject().put("entries",entries));String token=result.getString("token"),revoke=result.getString("revoke");if(!token.matches("[A-Za-z0-9_-]{43}")||!revoke.matches("[A-Za-z0-9_-]{43}"))throw new IOException();runOnUiThread(()->{if(isDestroyed())return;getSharedPreferences("lampo_shares",MODE_PRIVATE).edit().putString(token,revoke).apply();String link="https://lampo-svit.pp.ua/share/"+token;sheet("Посилання готове","Дійсне 7 днів",l->{add(l,text(link,13,DIM,false),8);add(l,sheetButton("Копіювати",true,()->copyLink(link)),10);add(l,sheetButton("Поділитися",false,()->sendLink(link)),8);});});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Не вдалося створити посилання",Toast.LENGTH_LONG).show());}});}
 private void manageShares(){SharedPreferences p=getSharedPreferences("lampo_shares",MODE_PRIVATE);sheet("Мої посилання","Відкликання припиняє доступ за посиланням.",l->{if(p.getAll().isEmpty())add(l,text("Немає посилань",15,DIM,false),12);for(String token:p.getAll().keySet()){if(!token.matches("[A-Za-z0-9_-]{43}"))continue;LinearLayout card=panel();String link="https://lampo-svit.pp.ua/share/"+token;add(card,text(link,12,DIM,false),0);add(card,sheetButton("Копіювати",false,()->copyLink(link)),4);add(card,sheetButton("Відкликати",false,()->executor.execute(()->{try{apiPost("/shares/revoke",new JSONObject().put("token",token).put("revoke",p.getString(token,"")));p.edit().remove(token).apply();runOnUiThread(()->{card.setVisibility(View.GONE);Toast.makeText(this,"Відкликано",Toast.LENGTH_SHORT).show();});}catch(Exception ex){runOnUiThread(()->Toast.makeText(this,"Не вдалося відкликати",Toast.LENGTH_SHORT).show());}})),4);add(l,card,8);}});}
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(!handleWidget(intent))handleShared(intent);}
 private void handleShared(Intent intent){Uri u=intent==null?null:intent.getData();if(u==null||!"https".equals(u.getScheme())||!"lampo-svit.pp.ua".equals(u.getHost()))return;List<String> p=u.getPathSegments();if(p.size()==2&&"share".equals(p.get(0))&&p.get(1).matches("[A-Za-z0-9_-]{43}")){setIntent(new Intent(this,MainActivity.class));readShare(p.get(1));return;}if(p.size()!=3||!"share".equals(p.get(0))||!Arrays.asList(REGION_IDS).contains(p.get(1))||!p.get(2).matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))return;String r=p.get(1),g=p.get(2);setIntent(new Intent(this,MainActivity.class));new AlertDialog.Builder(this).setTitle("Спільний графік").setMessage(regionName(r)+" · "+g.substring(3)+"\nДодати до своїх адрес?").setNegativeButton("Скасувати",null).setNeutralButton("Переглянути",(d,w)->previewShared(r,g)).setPositiveButton("Додати",(d,w)->{lookupRegion=r;tab=0;saveLocation(regionName(r)+" · "+g.substring(3),g,true,"","","",null);}).show();}
 private void readShare(String token){executor.execute(()->{try{JSONObject j=new JSONObject(download(LAMPO_API+"/shares/"+token,65536));JSONArray rows=j.getJSONArray("entries");if(rows.length()>10)throw new IOException();runOnUiThread(()->{if(isDestroyed())return;sheet("Спільні графіки","Переглянь або підтвердь додавання кожної адреси.",l->{for(int i=0;i<rows.length();i++){JSONObject item=rows.optJSONObject(i);if(item==null)continue;String r=item.optString("region"),g=item.optString("group");if(!Arrays.asList(REGION_IDS).contains(r)||!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))continue;String address=item.optString("address",regionName(r)+" · "+g.substring(3));LinearLayout box=panel();add(box,text(address,16,TEXT,true),0);add(box,text(regionName(r)+" · "+g.substring(3),13,DIM,false),4);add(box,sheetButton("Переглянути графік",false,()->previewShared(r,g)),6);add(box,sheetButton("Додати адресу",true,()->importShared(item)),6);add(l,box,8);}});});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Посилання недійсне або прострочене",Toast.LENGTH_LONG).show());}});}
 private void importShared(JSONObject item){String r=item.optString("region"),g=item.optString("group"),address=item.optString("address",regionName(r)+" · "+g.substring(3));new AlertDialog.Builder(this).setTitle("Додати адресу?").setMessage(address+" · "+g.substring(3)).setNegativeButton("Скасувати",null).setPositiveButton("Додати",(d,w)->{try{for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&address.equals(p.optString("address"))&&r.equals(p.optString("region"))&&g.equals(p.optString("group"))){tab=0;selectAddress(i);return;}}addresses.put(applyNewAddressDefaults(new JSONObject().put("address",address).put("name",item.optString("name")).put("region",r).put("group",g).put("groupOnly",!item.has("address"))));tab=0;revealPlace=true;selectAddress(addresses.length()-1);notificationHint(addresses.length()-1);refreshOverview(false);}catch(Exception ignored){}}).show();}
 private void previewShared(String r,String g){final Dialog[] ref=new Dialog[1];ref[0]=sheet("Спільний графік",regionName(r)+" · "+g.substring(3),l->{TextView result=text("Завантаження…",15,TEXT,false);add(l,result,12);executor.execute(()->{String out;try{JSONObject j=new JSONObject(download(LAMPO_API+"/"+r+".json",2*1024*1024));JSONObject days=j.getJSONObject("fact").getJSONObject("data");String key=String.valueOf(LocalDate.now(Schedule.ZONE).atStartOfDay(Schedule.ZONE).toEpochSecond());JSONObject hours=days.getJSONObject(key).getJSONObject(g);StringBuilder b=new StringBuilder("За графіком оператора\n");int[] values=new int[48];for(int i=0;i<48;i++)values[i]=Schedule.half(hours.optString(String.valueOf(i/2+1)),i%2);for(int i=0;i<48;){int end=i+1;while(end<48&&values[end]==values[i])end++;b.append(Schedule.time(i)).append("–").append(Schedule.time(end)).append("  ").append(Schedule.name(values[i])).append("\n");i=end;}out=b.toString();}catch(Exception e){out="Не вдалося отримати графік.";}final String value=out;runOnUiThread(()->{if(!isDestroyed())result.setText(value);});});add(l,sheetButton("Додати адресу",true,()->{ref[0].dismiss();lookupRegion=r;tab=0;saveLocation(regionName(r)+" · "+g.substring(3),g,true,"","","",null);}),8);});}
 private void historyPage(){sheet("Історія змін графіка","Локально зафіксовані оновлення · "+group.replace("GPV",""),l->{try{JSONArray log=new JSONArray(prefs.getString("changes_"+region,"[]"));int shown=0;for(int i=log.length()-1;i>=0&&shown<20;i--){JSONObject e=log.optJSONObject(i);if(e==null||!group.equals(e.optString("group")))continue;shown++;LinearLayout box=panel();add(box,text(e.optString("updated",e.optString("date")),16,TEXT,true),0);add(box,text(e.optString("diff"),13,DIM,false),5);add(l,box,8);}if(shown==0)add(l,text("Зафіксованих змін ще немає.",14,DIM,false),12);}catch(Exception ignored){}});}
 private void statistics(){add(root,text("Статистика",25,TEXT,true),18);if(group.isEmpty()){add(root,text("Спочатку додай адресу.",15,DIM,false),12);return;}add(root,text(regionName(region)+" · "+group.substring(3),15,DIM,false),6);for(int period:new int[]{1,7,30}){int on=0,off=0,unknown=0,maybe=0;try{JSONObject history=new JSONObject(prefs.getString("history_"+region,"{}"));for(int d=0;d<period;d++){LocalDate date=LocalDate.now(Schedule.ZONE).minusDays(d);JSONObject day=history.optJSONObject(date.toString()),hours=day==null?null:day.optJSONObject(group);int[] cells=d==0?slots(date):new int[48];if(d!=0&&hours!=null)for(int i=0;i<48;i++)cells[i]=Schedule.half(hours.optString(String.valueOf(i/2+1)),i%2);for(int cell:cells){if(cell==Schedule.ON)on++;else if(cell==Schedule.OFF)off++;else if(cell==Schedule.MAYBE)maybe++;else unknown++;}}}catch(Exception ignored){}LinearLayout box=panel();add(box,text(period==1?"Сьогодні":period+" днів",19,TEXT,true),0);add(box,text("Зі світлом: "+(on/2.0)+" год",16,GREEN,true),10);add(box,text("Без світла: "+(off/2.0)+" год",16,RED,true),5);add(box,text("Можливе: "+(maybe/2.0)+" год · Невідомо: "+(unknown/2.0)+" год",13,DIM,false),5);add(root,box,12);}add(root,text("За збереженими графіками, не фактичними вимірюваннями.",13,DIM,false),12);add(root,action("Історія змін графіка",this::historyPage),8);}
 private void settingsPage(){add(root,text("Налаштування",25,TEXT,true),12);add(root,action("Статистика",()->{tab=1;render();}),8);add(root,action("Планування зі світлом",this::planning),8);if(Build.VERSION.SDK_INT>=31)add(root,action("Точні нагадування Android",this::exactReminderSettings),8);Toggle glass=alertSwitch("Скляний ефект (Beta)",prefs.getBoolean("glassEffectBeta",false));glass.setOnCheckedChangeListener((v,on)->{if(on){confirmGlass(glass);}else if(prefs.getBoolean("glassEffectBeta",false)){prefs.edit().putBoolean("glassEffectBeta",false).apply();renderAfterToggle();}});add(root,glass,8);add(root,action("З’єднання та економія",this::reliabilitySettings),10);add(root,action("Перевірити сповіщення",this::notificationTest),8);add(root,action("Історія сповіщень",this::notificationHistory),8);add(root,action("Вигляд головного екрана",this::homeSettings),10);add(root,action("Тема оформлення",this::themePicker),8);add(root,action("Колір акценту",this::accentPicker),8);add(root,action("Резервна копія",this::backupMenu),8);add(root,action("Віджети Android",this::widgetSettings),8);Toggle ongoing=alertSwitch("Постійний статус у сповіщеннях",prefs.getBoolean("ongoing",false));ongoing.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("ongoing",on).apply();if(on&&Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this))requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);Alerts.configure(this,true);Alerts.scan(this);});add(root,ongoing,10);Toggle snow=alertSwitch("Зимове оформлення",prefs.getBoolean("snow",true));snow.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("snow",on).apply();renderAfterToggle();});add(root,snow,12);if(snowEnabled()&&(Reliability.saver(this)||simpleHome()))add(root,text("Анімацію призупинено в режимі економії або спрощеному режимі; прикраси залишаються.",12,DIM,false),4);add(root,action("Мої адреси",this::manageAddresses),10);add(root,action("Мої посилання",this::manageShares),8);add(root,action("Перевірити оновлення",this::checkUpdate),10);Toggle auto=alertSwitch("Автоматична перевірка оновлень",prefs.getBoolean("autoUpdates",true));auto.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("autoUpdates",on).apply());add(root,auto,8);Toggle consent=alertSwitch("Статистика використання",prefs.getBoolean("telemetry",true));consent.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("telemetry",on).putBoolean("telemetryNoticeSeen",true).apply();if(on)sendUsage();else withdrawUsage();});add(root,consent,12);add(root,text("Випадковий ідентифікатор установки та версія застосунку. Без адрес, координат та історії дій. Можна вимкнути будь-коли.",13,DIM,false),4);add(root,action("Про застосунок",this::about),10);add(root,action("Підтримка",()->openLink("https://lampo-svit.pp.ua/support")),8);}
 private final String[] HOME_DEFAULT={"community","today","tomorrow","source"};
 private final Map<String,List<View>> homeParts=new LinkedHashMap<>();
 private String homeMode(){return prefs==null?"compact":prefs.getString("homeMode","compact");}
 private boolean simpleHome(){return "simple".equals(homeMode());}
 private String blockLabel(String id){switch(id){case "intervals":return "Поточний і наступний інтервали";case "today":return "Графік на сьогодні";case "tomorrow":return "Графік на завтра";case "community":return "Фактична наявність світла";default:return "Джерело й час перевірки";}}
 private List<String> blockOrder(){ArrayList<String> order=new ArrayList<>();for(String k:prefs.getString("homeOrder",String.join(",",HOME_DEFAULT)).split(","))if(Arrays.asList(HOME_DEFAULT).contains(k)&&!order.contains(k))order.add(k);for(String k:HOME_DEFAULT)if(!order.contains(k))order.add(k);return order;}
 private boolean visibleBlock(String id){return id.equals("today")||prefs.getBoolean("homeShow_"+id,true);}
 private void captureBlock(String id,int start){ArrayList<View> parts=new ArrayList<>();while(root.getChildCount()>start){View v=root.getChildAt(start);root.removeViewAt(start);parts.add(v);}homeParts.put(id,parts);}
 private void applyHomeBlocks(){for(String id:new String[]{"community","today","tomorrow","source"}){if(!visibleBlock(id)||(simpleHome()&&(id.equals("community")||id.equals("intervals"))))continue;List<View> views=homeParts.get(id);if(views==null)continue;for(View v:views){ViewGroup.LayoutParams p=v.getLayoutParams();if(p==null)add(root,v,10);else root.addView(v,p);}}}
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
  list.removeAllViews();for(String id:HOME_DEFAULT){LinearLayout card=column();card.setPadding(dp(8),dp(7),dp(8),dp(7));card.setBackground(shape(0xff292b32,13));add(card,text(blockLabel(id),13,TEXT,true),0);
   if(!id.equals("today")){Toggle toggle=alertSwitch("Показувати",visibleBlock(id));toggle.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("homeShow_"+id,on).apply());add(card,toggle,4);}else add(card,text("Завжди показується",12,DIM,false),4);add(list,card,7);}Motion.wire(list);
 }
 private void themePicker(){String[] values={"dark","light","amoled","system"},labels={"Темна","Світла","AMOLED","Системна"};final Dialog[] ref=new Dialog[1];ref[0]=sheet("Тема оформлення","Обери вигляд застосунку",l->{for(int i=0;i<values.length;i++){String value=values[i];boolean chosen=value.equals(prefs.getString("theme","dark"));add(l,sheetButton(labels[i]+(chosen?" · Обрано":""),chosen,()->{prefs.edit().putString("theme",value).apply();ref[0].dismiss();recreate();}),8);}});}
 private void accentPicker(){String[] names={"Жовтий","Помаранчевий","Блакитний","Зелений","Фіолетовий"};int[] colors={AMBER,0xffffa26d,0xff83b9ff,0xff70ef8e,0xffb5a1ff};final Dialog[] ref=new Dialog[1];ref[0]=sheet("Колір акценту","Обери фірмовий колір",l->{for(int i=0;i<colors.length;i++){int c=colors[i];boolean selected=accent()==c;LinearLayout r=row();r.setMinimumHeight(dp(48));r.setPadding(dp(12),dp(6),dp(12),dp(6));r.setBackground(shape(0xff292b32,12));View dot=new View(this);GradientDrawable swatch=new GradientDrawable();swatch.setColor(c);swatch.setCornerRadius(dp(12));dot.setBackground(swatch);fixed(r,dot,24,24,0);weighted(r,text(names[i]+(selected?" · Обрано":""),15,TEXT,true),10);r.setFocusable(true);r.setSelected(selected);r.setOnClickListener(v->{prefs.edit().putInt("accent",c).apply();ref[0].dismiss();render();});add(l,r,8);}});}
 private static final int EXPORT_BACKUP=801,IMPORT_BACKUP=802;
 private void backupMenu(){sheet("Резервна копія","Файл може містити твої адреси. Зберігай його в безпечному місці.",l->{add(l,sheetButton("Експортувати",true,()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Lamposvit-backup.json"),EXPORT_BACKUP)),12);add(l,sheetButton("Імпортувати",false,()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE),IMPORT_BACKUP)),8);});}
 private JSONObject safeAddress(JSONObject a)throws JSONException{String r=a.getString("region"),g=a.getString("group");if(!Arrays.asList(REGION_IDS).contains(r)||!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))throw new JSONException("Invalid group");JSONObject b=new JSONObject().put("region",r).put("group",g);for(String k:new String[]{"address","name","city","street","house","icon"}){String v=a.optString(k,"");if(v.length()>250)throw new JSONException("Long text");b.put(k,v);}for(String k:new String[]{"groupOnly","notify","notifyBefore","notifyRestore","notifyChanges","notifyEmergency","quiet","pinned"})b.put(k,a.optBoolean(k,k.equals("notifyBefore")||k.equals("notifyChanges")||k.equals("notifyEmergency")));for(String k:new String[]{"notifyMinutes","restoreMinutes"})b.put(k,ReminderRules.clamp(a.optInt(k,15),15));b.put("notifyLeads",Alerts.jsonLeads(Alerts.leads(a,false))).put("restoreLeads",Alerts.jsonLeads(Alerts.leads(a,true))).put("notifyCancel",a.optBoolean("notifyCancel",true)).put("notifyTomorrow",a.optBoolean("notifyTomorrow",true)).put("notifyCharge",a.optBoolean("notifyCharge",false)).put("chargeDuration",Math.max(30,Math.min(720,a.optInt("chargeDuration",180)))).put("chargeLead",ReminderRules.clamp(a.optInt("chargeLead",60),60));JSONArray lp=a.optJSONArray("lookupPath");if(lp!=null&&lp.length()<=8&&lp.toString().length()<=2000)b.put("lookupPath",lp);b.put("addressChecked",Math.max(0,a.optLong("addressChecked",0)));b.put("iconColor",placeColor(a));b.put("quietStart",Math.max(0,Math.min(23,a.optInt("quietStart",22))));b.put("quietEnd",Math.max(0,Math.min(23,a.optInt("quietEnd",7))));return b;}
 @Override protected void onActivityResult(int request,int result,Intent intent){super.onActivityResult(request,result,intent);if(result!=RESULT_OK||intent==null||intent.getData()==null)return;Uri uri=intent.getData();if(request==EXPORT_BACKUP){try{JSONArray rows=new JSONArray();for(int i=0;i<addresses.length();i++)rows.put(safeAddress(addresses.getJSONObject(i)));JSONObject copy=new JSONObject().put("format",1).put("addresses",rows).put("theme",prefs.getString("theme","dark")).put("accent",accent()).put("snow",prefs.getBoolean("snow",true)).put("autoUpdates",prefs.getBoolean("autoUpdates",true));try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException();out.write(copy.toString().getBytes(StandardCharsets.UTF_8));}Toast.makeText(this,"Копію збережено",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Не вдалося зберегти копію",Toast.LENGTH_LONG).show();}}else if(request==IMPORT_BACKUP){try{JSONObject copy;try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){if(in==null)throw new IOException();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>262144)throw new IOException();out.write(b,0,n);}copy=new JSONObject(out.toString("UTF-8"));}if(copy.getInt("format")!=1)throw new JSONException("Format");JSONArray a=copy.getJSONArray("addresses");if(a.length()>100)throw new JSONException("Too many addresses");JSONArray validated=new JSONArray();for(int i=0;i<a.length();i++)validated.put(safeAddress(a.getJSONObject(i)));new AlertDialog.Builder(this).setTitle("Імпорт резервної копії").setMessage("Адрес: "+validated.length()+". Дублікати пропустимо, наявні адреси не буде видалено. Налаштування оформлення буде відновлено.").setNegativeButton("Скасувати",null).setPositiveButton("Імпортувати",(d,w)->mergeBackup(copy,validated)).show();}catch(Exception e){Toast.makeText(this,"Некоректна резервна копія",Toast.LENGTH_LONG).show();}}}
 private void mergeBackup(JSONObject copy,JSONArray rows){try{for(int i=0;i<rows.length();i++){JSONObject item=rows.getJSONObject(i);boolean duplicate=false;for(int j=0;j<addresses.length();j++){JSONObject a=addresses.optJSONObject(j);if(a!=null&&a.optString("region").equals(item.optString("region"))&&a.optString("group").equals(item.optString("group"))&&a.optString("address").equals(item.optString("address"))){duplicate=true;break;}}if(!duplicate&&addresses.length()<100){item.put("pinned",false);addresses.put(item);}}String theme=copy.optString("theme","dark");if(!Arrays.asList("dark","light","amoled","system").contains(theme))theme="dark";int a=copy.optInt("accent",AMBER);if(!Arrays.asList(AMBER,0xffffa26d,0xff83b9ff,0xff70ef8e,0xffb5a1ff).contains(a))a=AMBER;prefs.edit().putString("theme",theme).putInt("accent",a).putBoolean("snow",copy.optBoolean("snow",true)).putBoolean("autoUpdates",copy.optBoolean("autoUpdates",true)).apply();if(selected<0&&addresses.length()>0)selectAddress(0);else persist();recreate();}catch(Exception ignored){}}
 private void reliabilitySettings(){sheet("З’єднання та економія","Налаштування фонових запитів і діагностика",l->{
  add(l,text("Економія мобільного інтернету",17,TEXT,true),8);add(l,text("Рідші перевірки, резервні джерела та великі оновлення лише через Wi-Fi.",13,DIM,false),4);Toggle traffic=alertSwitch("Економія трафіку",Reliability.dataSaver(this));traffic.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("dataSaver",on).apply();Alerts.configure(this,true);});add(l,traffic,6);
  add(l,text("Економія батареї",17,TEXT,true),14);add(l,text("Менше фонових запитів, статичне зимове оформлення. Сповіщення можуть затримуватися.",13,DIM,false),4);Toggle battery=alertSwitch("Економія заряду",prefs.getBoolean("batterySaver",false));battery.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("batterySaver",on).apply();Alerts.configure(this,true);PushSync.schedule(this,true);if(snowOverlay!=null)snowOverlay.invalidate();});add(l,battery,6);
  Toggle fast=alertSwitch("Швидке оновлення графіків",prefs.getBoolean("fastRevision",true));fast.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("fastRevision",on).apply();PushSync.schedule(this,true);});add(l,fast,8);add(l,text("Для сигналів Firebase передаються регіони, підчерги та токен доставки; без точних адрес. Можна вимкнути.",12,DIM,false),5);
  add(l,text("Діагностика API",17,TEXT,true),14);TextView status=text(Reliability.describe(prefs.getString("apiDiagnostic","")),14,DIM,false);add(l,status,6);add(l,sheetButton("Перевірити з’єднання",true,()->{status.setText("Перевіряємо…");executor.execute(()->{String code;try{Reliability.fetch(this,region);code="ok";}catch(Exception e){code=Reliability.reason(e);}Reliability.diagnostic(this,code);final String value=code;runOnUiThread(()->{if(!isDestroyed())status.setText(Reliability.describe(value));});});}),8);
  add(l,text("Резервне джерело: "+(mirrorInfo(region)==null?"не налаштовано для цього оператора":mirrorInfo(region)[2]),13,DIM,false),10);
 });}
 private void checkUpdate(){Updates.check(this,executor,true);}
 private String installation(String key){String value=prefs.getString(key,"");if(!value.matches("[a-f0-9]{32}")){value=UUID.randomUUID().toString().replace("-","");prefs.edit().putString(key,value).apply();}return value;}
 private JSONObject apiPost(String path,JSONObject body)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(LAMPO_API+path).openConnection();try{ApiAuth.apply(this,c);c.setConnectTimeout(8000);c.setReadTimeout(12000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}if(c.getResponseCode()!=200)throw new Reliability.HttpError(c.getResponseCode());try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>65536)throw new IOException("Large response");out.write(buf,0,n);}return new JSONObject(out.toString("UTF-8"));}}finally{c.disconnect();}}
 private boolean usageNoticeOpen=false;
 private boolean usageEnabled(){return prefs.getBoolean("telemetryNoticeSeen",false)&&prefs.getBoolean("telemetry",true);}
 private void explainUsage(){if(prefs.getBoolean("telemetryNoticeSeen",false)||usageNoticeOpen||isFinishing()||isDestroyed())return;if(prefs.contains("telemetry")){prefs.edit().putBoolean("telemetryNoticeSeen",true).apply();return;}usageNoticeOpen=true;AlertDialog d=new AlertDialog.Builder(this).setTitle("Статистика використання").setMessage("Щоб покращувати ЛампоСвіт, ми підраховуємо активні установки. За замовчуванням увімкнено передачу випадкового ідентифікатора установки та версії застосунку. Адреси, координати й історію дій не збираємо. Вимкнути статистику можна зараз або в налаштуваннях.").setNegativeButton("Вимкнути",(dialog,w)->{prefs.edit().putBoolean("telemetry",false).putBoolean("telemetryNoticeSeen",true).apply();if(tab==2)render();}).setPositiveButton("Продовжити",(dialog,w)->{prefs.edit().putBoolean("telemetry",true).putBoolean("telemetryNoticeSeen",true).apply();sendUsage();if(tab==2)render();}).create();d.setOnDismissListener(dialog->usageNoticeOpen=false);d.show();}
 private void withdrawUsage(){String id=prefs.getString("telemetryId","");if(id.isEmpty())return;executor.execute(()->{try{apiPost("/usage/remove",new JSONObject().put("id",id));if(!usageEnabled())prefs.edit().remove("telemetryId").apply();}catch(Exception ignored){}});}
 private void sendUsage(){if(!usageEnabled()){if(prefs.getBoolean("telemetryNoticeSeen",false)&&prefs.contains("telemetryId"))withdrawUsage();return;}String id=installation("telemetryId");executor.execute(()->{try{if(usageEnabled())apiPost("/usage",new JSONObject().put("id",id).put("version",versionName()));}catch(Exception ignored){}});}
 private final ExecutorService reportsWorker=Executors.newSingleThreadExecutor();
 private final Map<String,JSONObject> reportCache=new HashMap<>();
 private final Map<String,Long> reportChecked=new HashMap<>();
 private final Set<String> reportPending=new HashSet<>();
 private LinearLayout reportCardView;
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
 private void paintVote(TextView view,String title,int state,boolean selected,boolean pending){String signature=title+"|"+selected+"|"+pending;if(signature.equals(view.getTag()))return;view.setTag(signature);GradientDrawable bg=shape(selected?tint(state):0xff292b32,12);if(selected)bg.setStroke(dp(1),scheduleInk(state));view.setBackground(bg);view.setText(title);view.setTextColor(fg(color(state)));view.setSelected(selected);view.setEnabled(!pending);view.setContentDescription(title+(selected?", твій голос. Повторне натискання скасовує":""));view.animate().cancel();if(Motion.enabled(this))view.animate().alpha(pending?.55f:1f).setDuration(140).start();else view.setAlpha(pending?.55f:1f);}
 private void updateReportCard(String key){
  JSONObject j=reportCache.get(key);boolean ok=j!=null&&!j.optBoolean("failed")&&j.optBoolean("enough");String own=j==null?"":j.optString("myState");boolean pending=reportPending.contains(key);
  if(key.equals(reportCardKey)&&reportSummary!=null){
   paintVote(reportOn,"Є світло"+(ok?" · "+j.optInt("on"):""),Schedule.ON,"on".equals(own),pending);paintVote(reportOff,"Немає"+(ok?" · "+j.optInt("off"):""),Schedule.OFF,"off".equals(own),pending);
   setTextIfDifferent(reportSummary,compactReport(j));
  }
  if(key.equals(reportDetailKey)&&reportDetailSummary!=null){
   paintVote(reportDetailOn,"Є світло"+(ok?" · "+j.optInt("on"):""),Schedule.ON,"on".equals(own),pending);paintVote(reportDetailOff,"Немає"+(ok?" · "+j.optInt("off"):""),Schedule.OFF,"off".equals(own),pending);
   setTextIfDifferent(reportDetailSummary,reportMessage(j));reportDetailClear.setEnabled(!pending&&!own.isEmpty());reportDetailClear.setAlpha(reportDetailClear.isEnabled()?1f:.4f);
  }
 }
 private void vote(String r,String g,String state){JSONObject previous=reportCache.get(reportKey(r,g));loadReports(r,g,previous!=null&&!previous.optBoolean("failed")&&state.equals(previous.optString("myState"))?"clear":state,true);}
 private void loadReports(String r,String g,String state,boolean force){
  String key=reportKey(r,g);long now=SystemClock.elapsedRealtime();if(reportPending.contains(key)||(!force&&now-reportChecked.getOrDefault(key,-120000L)<(Reliability.saver(this)||Reliability.dataSaver(this)?180000:60000)))return;
  reportPending.add(key);updateReportCard(key);String token=installation("reportId");
  reportsWorker.execute(()->{JSONObject result;try{result=apiPost("/reports",new JSONObject().put("region",r).put("group",g).put("token",token).put("state",state));}catch(Exception e){result=new JSONObject();try{result.put("failed",true).put("reason",Reliability.reason(e));}catch(Exception ignored){}}final JSONObject value=result;runOnUiThread(()->{if(isDestroyed())return;reportPending.remove(key);reportChecked.put(key,SystemClock.elapsedRealtime());if(reportCache.size()>100){reportCache.clear();reportChecked.clear();}reportCache.put(key,value);updateReportCard(key);if(!state.equals("read"))Toast.makeText(this,value.optBoolean("failed")?"Не вдалося надіслати повідомлення":state.equals("clear")?"Голос скасовано":"Повідомлення враховано",Toast.LENGTH_SHORT).show();});});
 }
 private void communityCard(JSONObject entry){
  String r=entry.optString("region"),g=entry.optString("group"),key=reportKey(r,g);reportCardKey=key;reportCardView=panel();reportCardView.setPadding(dp(12),dp(9),dp(12),dp(10));
  LinearLayout head=row();weighted(head,text("Є світло зараз?",15,TEXT,true),0);TextView detail=text("Деталі ›",12,AMBER,true);detail.setGravity(Gravity.CENTER);detail.setMinHeight(dp(48));detail.setPadding(dp(8),0,0,0);detail.setOnClickListener(v->community(entry));head.addView(detail,new LinearLayout.LayoutParams(-2,-2));add(reportCardView,head,0);
  LinearLayout controls=row();reportOn=action("Є світло",()->vote(r,g,"on"));reportOff=action("Немає",()->vote(r,g,"off"));for(TextView v:new TextView[]{reportOn,reportOff}){v.setMinHeight(dp(48));v.setPadding(dp(7),dp(8),dp(7),dp(8));v.setTextSize(13);}
  weighted(controls,reportOn,0);weighted(controls,reportOff,6);add(reportCardView,controls,0);reportSummary=text("",11,DIM,false);reportSummary.setMaxLines(1);reportSummary.setEllipsize(android.text.TextUtils.TruncateAt.END);add(reportCardView,reportSummary,6);add(root,reportCardView,9);
  if(SystemClock.elapsedRealtime()-reportChecked.getOrDefault(key,-120000L)>120000)reportCache.remove(key);updateReportCard(key);loadReports(r,g,"read",false);
 }
 private void community(JSONObject entry){
  String r=entry.optString("region"),g=entry.optString("group"),key=reportKey(r,g);reportDetailKey=key;
  Dialog dialog=sheet("Є світло зараз?","За повідомленнями спільноти · підчерга "+g.replace("GPV",""),l->{
   reportDetailSummary=text("Завантаження…",14,DIM,false);add(l,reportDetailSummary,12);
   LinearLayout controls=row();reportDetailOn=action("Є світло",()->vote(r,g,"on"));reportDetailOff=action("Немає",()->vote(r,g,"off"));weighted(controls,reportDetailOn,0);weighted(controls,reportDetailOff,8);add(l,controls,12);
   reportDetailClear=sheetButton("Скасувати мій голос",false,()->loadReports(r,g,"clear",true));add(l,reportDetailClear,8);
   add(l,text("Голоси стосуються підчерги, а не окремого будинку. Вони не змінюють офіційний графік.",12,DIM,false),10);
   updateReportCard(key);loadReports(r,g,"read",false);
  });dialog.setOnDismissListener(d->{if(key.equals(reportDetailKey)){reportDetailKey="";reportDetailSummary=null;reportDetailOn=null;reportDetailOff=null;reportDetailClear=null;}});
 }
 private final BroadcastReceiver cacheEvents=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){String id=i.getStringExtra("region");if(id!=null&&!busy){if(id.equals(region))loadCache(id);if(id.equals(region)||overview())refreshHome();}}};
 private android.net.ConnectivityManager.NetworkCallback networkCallback;
 private boolean watchingNetwork=false,offlineSeen=false;private long lastReconnect=0;
 private final Runnable networkRefresh=()->{if(!isDestroyed()&&!isFinishing()&&watchingNetwork&&Reliability.online(this)){long now=SystemClock.elapsedRealtime();if(now-lastReconnect<30000&&lastReconnect>0){handler.postDelayed(networkRefreshSafe(),30000-(now-lastReconnect));return;}lastReconnect=now;lastAttempt=0;offlineSeen=false;refresh(false,false);Alerts.configure(this,true);}};
 private Runnable networkRefreshSafe(){return networkRefresh;}
 private void watchNetwork(){if(watchingNetwork)return;try{if(Build.VERSION.SDK_INT>=33)registerReceiver(cacheEvents,new IntentFilter(Reliability.ACTION),Context.RECEIVER_NOT_EXPORTED);else registerReceiver(cacheEvents,new IntentFilter(Reliability.ACTION));watchingNetwork=true;offlineSeen=!Reliability.online(this);android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);if(cm!=null){networkCallback=new android.net.ConnectivityManager.NetworkCallback(){@Override public void onLost(android.net.Network n){handler.post(()->{if(watchingNetwork)offlineSeen=true;});}@Override public void onAvailable(android.net.Network n){handler.post(()->{if(watchingNetwork&&offlineSeen){handler.removeCallbacks(networkRefresh);handler.postDelayed(networkRefresh,2500);}});}};cm.registerDefaultNetworkCallback(networkCallback);}}catch(Exception ignored){}}
 private void stopNetwork(){handler.removeCallbacks(networkRefresh);if(watchingNetwork){try{unregisterReceiver(cacheEvents);}catch(Exception ignored){}watchingNetwork=false;}if(networkCallback!=null){try{getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(networkCallback);}catch(Exception ignored){}networkCallback=null;}}
 private void refresh(boolean manual,boolean direct){
  if(group.isEmpty()||busy||System.currentTimeMillis()-lastAttempt<(manual?15000:Reliability.poll(this)))return;
  if(overview())refreshOverview(manual);
  if(!Reliability.online(this)){offlineSeen=true;lastAttempt=System.currentTimeMillis();message="Немає інтернету. Збережений графік може бути застарілим.";Reliability.diagnostic(this,"network");refreshHome();return;}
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
   runOnUiThread(()->{if(isDestroyed())return;busy=false;showRefreshProgress=false;handler.removeCallbacks(progressTimeout);updateMetadata();if(r!=null){storeCache(id,r,o,at);ScheduleWidget.refresh(this);}if(region.equals(id)){message=m;refreshHome();}else{lastAttempt=0;refresh(false,false);}});}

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
 private String overviewKey(){ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);StringBuilder k=new StringBuilder(now.toLocalDate().toString()).append('|').append(now.getHour()*2+now.getMinute()/30);for(int i:placeOrder()){JSONObject p=addresses.optJSONObject(i);String r=p.optString("region","kyiv-region"),g=p.optString("group");AddressSchedules.Snapshot s=AddressSchedules.read(this,r);k.append('|').append(p.toString()).append('|').append(Reliability.freshness(s.data,r,s.checked,System.currentTimeMillis())).append('|').append(Arrays.toString(ScheduleData.slots(s.data,g,now.toLocalDate()))).append('|').append(Arrays.toString(ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1))));}return k.toString();}
 private void renderOverview(){ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int at=now.getHour()*2+now.getMinute()/30;Map<String,AddressSchedules.Snapshot> snapshots=new HashMap<>();for(int index:placeOrder()){JSONObject p=addresses.optJSONObject(index);if(p==null)continue;String r=p.optString("region","kyiv-region"),g=p.optString("group");AddressSchedules.Snapshot s=snapshots.get(r);if(s==null){s=AddressSchedules.read(this,r);snapshots.put(r,s);}String f=Reliability.freshness(s.data,r,s.checked,System.currentTimeMillis());int[] today=ScheduleData.slots(s.data,g,now.toLocalDate()),tomorrow=ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1));boolean current="current".equals(f);int state=current?today[at]:Schedule.UNKNOWN;AddressCard card=new AddressCard(this,theme,placeName(p),g.replace("GPV",""),placeIcon(p),placeColor(p),state,f,AddressPreview.intervals(today,tomorrow,at,current),()->{addressDetail=true;selectAddress(index);scroll.scrollTo(0,0);},()->placeActions(index));add(root,card,10);}
  add(root,text("За графіками операторів",11,DIM,false),9);add(root,action("Спільні години зі світлом",this::planning),9);
 }
 private void notificationHint(int index){int count=addresses.length();JSONObject place=addresses.optJSONObject(index);if(place==null||isDestroyed()||isFinishing())return;String key="notificationHint"+count;if((count!=1&&count!=2)||prefs.getBoolean(key,false)){requestDefaultPermission();return;}prefs.edit().putBoolean(key,true).apply();String msg="Для нової адреси увімкнено нагадування за 30 хв до планового відключення. "+(count==1?"Налаштуй їх через дзвіночок.":"Для кожної адреси налаштування окремі. Відкрий потрібну адресу й натисни дзвіночок.")+(Alerts.allowed(this)?"":" Потрібен дозвіл Android.");AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Сповіщення").setMessage(msg).setNegativeButton("Зрозуміло",(d,w)->requestDefaultPermission()).setPositiveButton("Налаштувати",(d,w)->notificationSettings(index)).create();dialog.setOnCancelListener(d->requestDefaultPermission());dialog.show();}
 @Override public void onBackPressed(){if(tab==1){tab=2;render();return;}if(tab==2||addressDetail&&addresses.length()>1){tab=0;addressDetail=false;render();refreshOverview(false);return;}super.onBackPressed();}

 private void applyGlassBackground(){if(glassBackdrop!=null&&glassBackdrop.getParent()==pageFrame)pageFrame.removeView(glassBackdrop);shellFrame.setBackgroundColor(surface(BG));scroll.setBackgroundColor(surface(BG));}
 private void renderAfterToggle(){final LinearLayout shown=root;handler.postDelayed(()->{if(!isDestroyed()&&!isFinishing()&&root==shown){navAppearance="";render();}},Motion.enabled(this)?260:0);}
 private void glassLink(LinearLayout parent,String icon,String name,String url){LinearLayout link=row();link.setMinimumHeight(dp(48));link.setPadding(dp(9),dp(4),dp(9),dp(4));fixed(link,new Glyph(this,theme,icon,0xff83b9ff),23,23,0);TextView label=text(name,14,0xff83b9ff,true);label.setPaintFlags(label.getPaintFlags()|android.graphics.Paint.UNDERLINE_TEXT_FLAG);weighted(link,label,9);link.addView(text("↗",16,0xff83b9ff,true));link.setContentDescription(name+", зовнішнє посилання");link.setOnClickListener(v->openLink(url));add(parent,link,4);}
 private void confirmGlass(Toggle toggle){
  Dialog d=new Dialog(this);LinearLayout body=column();body.setPadding(dp(20),dp(18),dp(20),dp(18));body.setBackground(theme.glassSurface(25));LinearLayout head=row();fixed(head,new Glyph(this,theme,"layers",AMBER),32,32,0);weighted(head,text("Скляний ефект (Beta)",21,TEXT,true),10);add(body,head,0);
  add(body,text("Це експериментальне непрозоре оформлення з об’ємними відблисками та світлими краями. Можливі візуальні помилки.",14,TEXT,false),12);
  add(body,text("Знайшли помилку? Повідомте нас у Telegram або на сайті.",14,TEXT,false),10);
  glassLink(body,"telegram","Написати у Telegram","https://t.me/lamposvit?direct");glassLink(body,"globe","Перейти на сайт","https://lampo-svit.pp.ua/support");
  boolean[] accepted={false};LinearLayout buttons=row();TextView cancel=sheetButton("Скасувати",false,d::dismiss);TextView confirm=sheetButton("Я зрозумів (3 с)",true,()->{accepted[0]=true;prefs.edit().putBoolean("glassEffectBeta",true).apply();d.dismiss();renderAfterToggle();});confirm.setEnabled(false);confirm.setAlpha(.5f);weighted(buttons,cancel,0);weighted(buttons,confirm,8);add(body,buttons,14);
  ScrollView wrap=new ScrollView(this);wrap.addView(body,new FrameLayout.LayoutParams(-1,-2));d.setContentView(wrap);Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.CENTER);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams attrs=w.getAttributes();attrs.dimAmount=.55f;w.setAttributes(attrs);w.setWindowAnimations(Motion.enabled(this)?R.style.LampoSheetAnimation:0);}
  d.setOnDismissListener(dialog->{if(!accepted[0])toggle.setChecked(false);});Motion.wire(body);d.show();if(w!=null)w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(480)),-2);
  final long deadline=SystemClock.elapsedRealtime()+3000;handler.post(new Runnable(){public void run(){if(!d.isShowing()||isDestroyed())return;long left=deadline-SystemClock.elapsedRealtime();if(left<=0){confirm.setText("Я зрозумів");confirm.setEnabled(true);confirm.setAlpha(1f);}else{confirm.setText("Я зрозумів ("+((left+999)/1000)+" с)");handler.postDelayed(this,Math.min(left,250));}}});
 }

 private JSONObject applyNewAddressDefaults(JSONObject place)throws JSONException{
  // New addresses only. Do not overwrite a user's earlier choices or restored backup.
  return place.put("notify",true).put("notifyBefore",true).put("notifyMinutes",30).put("notifyLeads",new JSONArray().put(30)).put("notifyRestore",false).put("notifyChanges",false).put("notifyEmergency",false).put("notifyCancel",false).put("notifyTomorrow",false).put("notifyCharge",false).put("quiet",false);
 }
 private void requestDefaultPermission(){
  if(Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this)&&!prefs.getBoolean("defaultPermissionAsked093",false)){prefs.edit().putBoolean("defaultPermissionAsked093",true).apply();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);}
  else{Alerts.configure(this,true);Alerts.scan(this);}
 }
 private boolean handleWidget(Intent intent){
  String action=intent==null?null:intent.getAction();if(!ScheduleWidget.OPEN.equals(action)&&!ScheduleWidget.BELL.equals(action))return false;
  int id=intent.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,-1);int index=ScheduleWidget.index(this,id,addresses);setIntent(new Intent(this,MainActivity.class));
  if(index<0){Toast.makeText(this,"Адреса віджета недоступна. Налаштуй віджет повторно.",Toast.LENGTH_LONG).show();return true;}
  tab=0;addressDetail=true;selectAddress(index);scroll.scrollTo(0,0);if(ScheduleWidget.BELL.equals(action))notificationSettings(index);return true;
 }
 private void widgetSettings(){
  sheet("Віджети Android","Затисни вільне місце робочого столу → Віджети → ЛампоСвіт. Обери 1×1, 2×2, 3×2, 2×3 або 3×3. Розміри залежать від лаунчера.",l->{
   add(l,text("Кожен віджет має власну адресу. Натискання відкриває її графік. Якщо місця достатньо — показано оновлення, дзвіночок та налаштування.",14,DIM,false),10);
   for(int id:ScheduleWidget.ids(this)){int index=ScheduleWidget.index(this,id,addresses);JSONObject place=addresses.optJSONObject(index);add(l,sheetButton(place==null?"Обрати адресу віджета":placeName(place)+" · віджет "+id,false,()->startActivity(new Intent(this,WidgetConfig.class).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,id))),8);}
   add(l,text("Графік плановий, не фактичний стан. Android може відкладати фонові оновлення.",12,DIM,false),10);
  });
 }
 private void exactReminderSettings(){
  if(Build.VERSION.SDK_INT<31)return;android.app.AlarmManager m=getSystemService(android.app.AlarmManager.class);
  if(m!=null&&m.canScheduleExactAlarms()){new AlertDialog.Builder(this).setTitle("Точні нагадування").setMessage("Android дозволяє точні будильники. Доставка все одно залежить від актуальності графіка, дозволу сповіщень та системних обмежень.").setPositiveButton("Зрозуміло",null).show();return;}
  new AlertDialog.Builder(this).setTitle("Точні нагадування").setMessage("За бажанням дозволь точні будильники для нагадувань за графіком. Без цього Android може затримати сповіщення.").setNegativeButton("Скасувати",null).setPositiveButton("Налаштування",(dialog,w)->{try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){Toast.makeText(this,"Налаштування недоступні на цьому пристрої",Toast.LENGTH_LONG).show();}}).show();
 }
 private void planning(){
  if(addresses.length()==0){Toast.makeText(this,"Спочатку додай адресу",Toast.LENGTH_SHORT).show();return;}
  sheet("Планування зі світлом","Знайди спільний безперервний плановий проміжок сьогодні або завтра.",l->{
   ArrayList<JSONObject> places=new ArrayList<>();ArrayList<Toggle> checks=new ArrayList<>();for(int i:placeOrder()){JSONObject p=addresses.optJSONObject(i);if(p==null)continue;Toggle t=alertSwitch(placeName(p)+" · "+p.optString("group").replace("GPV",""),i==selected);add(l,t,6);places.add(p);checks.add(t);}
   add(l,text("Мінімальна тривалість (хв)",14,TEXT,true),12);EditText minutes=numberField("15–1440",60);minutes.setText("60");add(l,minutes,6);
   LinearLayout result=column();add(l,sheetButton("Знайти проміжки",true,()->{
    result.removeAllViews();int need;try{need=number(minutes,15,1440);}catch(Exception e){minutes.setError("15–1440 хв");return;}
    ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);ArrayList<int[]> schedules=new ArrayList<>();ArrayList<String> unavailable=new ArrayList<>();int count=0;for(int i=0;i<places.size();i++)if(checks.get(i).isChecked()){count++;JSONObject p=places.get(i);String region=p.optString("region"),g=p.optString("group");AddressSchedules.Snapshot s=AddressSchedules.read(this,region);if(!"current".equals(Reliability.freshness(s.data,region,s.checked,now.toInstant().toEpochMilli()))){unavailable.add(placeName(p));continue;}int[] today=ScheduleData.slots(s.data,g,now.toLocalDate()),tomorrow=ScheduleData.slots(s.data,g,now.toLocalDate().plusDays(1));if(!ScheduleWindow.hasData(today)&&!ScheduleWindow.hasData(tomorrow)){unavailable.add(placeName(p));continue;}int[] all=Arrays.copyOf(today,96);System.arraycopy(tomorrow,0,all,48,48);schedules.add(all);}
    if(count==0){add(result,text("Обери хоча б одну адресу.",14,AMBER,true),6);return;}
    if(!unavailable.isEmpty()){add(result,text("Немає підтверджених графіків: "+String.join(", ",unavailable)+". Спільний час не можна визначити.",14,AMBER,true),6);return;}
    List<PowerPlanner.Window> windows=PowerPlanner.find(schedules,now,need);if(windows.isEmpty())add(result,text("Немає підтвердженого спільного проміжку потрібної тривалості.",14,DIM,false),8);
    PowerPlanner.Window longest=null;for(PowerPlanner.Window window:windows){if(longest==null||Duration.between(window.start,window.end).compareTo(Duration.between(longest.start,longest.end))>0)longest=window;}if(longest!=null)add(result,text("Найдовший доступний проміжок: "+ScheduleWindow.duration(Duration.between(longest.start,longest.end).toMillis()),15,GREEN,true),8);
    for(PowerPlanner.Window window:windows){LinearLayout box=panel();String start=window.start.format(DateTimeFormatter.ofPattern("dd.MM HH:mm")),end=window.end.format(DateTimeFormatter.ofPattern("dd.MM HH:mm"));add(box,text(start+" – "+end,15,GREEN,true),0);add(box,text(ScheduleWindow.duration(Duration.between(window.start,window.end).toMillis()),13,DIM,false),4);add(result,box,7);}
    add(result,text("Лише опубліковані планові ON-інтервали. Можливі й невідомі години не враховано. Це не гарантія фактичного світла.",12,DIM,false),8);Motion.wire(result);Motion.enter(result,dp(5));
   }),10);add(l,result,8);
  });
 }
}
