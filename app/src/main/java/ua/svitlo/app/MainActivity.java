package ua.svitlo.app;
import android.app.*; import android.os.*; import android.content.*; import android.net.Uri;
import android.graphics.Typeface; import android.graphics.drawable.GradientDrawable;
import android.view.*; import android.widget.*;
import org.json.*; import java.net.*; import java.io.*; import java.nio.charset.StandardCharsets;
import java.time.*; import java.time.format.DateTimeFormatter; import java.util.*; import java.util.concurrent.*; import java.util.zip.GZIPInputStream;

public class MainActivity extends Activity {
 private static final String LAMPO_API="https://api.lampo.pp.ua";
 private static final String SITE="https://www.dtek-krem.com.ua/ua/shutdowns";
 private static final String MIRROR="https://raw.githubusercontent.com/uapowerguardkit/outage-data-ua/main/data/";
 private static final String[] REGION_IDS={"kyiv-region","kyiv","odesa","dnipro","cek","vinnytsia-oe","volyn-oe","zhytomyr-oe","zakarpattia-oe","zaporizhzhia-oe","prykarpattia-oe","kirovohrad-oe","lviv-oe","mykolaiv-oe","poltava-oe","rivne-oe","sumy-oe","ternopil-oe","kharkiv-oe","khmelnytskyi-oe","cherkasy-oe","chernivtsi-oe","chernihiv-oe","dtek-dem","luhansk-leo","kherson-oe","crimea","sevastopol"};
 private static final String[] REGION_NAMES={"Київська область","м. Київ","Одеська область","Дніпропетровська область (ДТЕК)","Дніпропетровська область (ЦЕК)","Вінницька область","Волинська область","Житомирська область","Закарпатська область","Запорізька область","Івано-Франківська область","Кіровоградська область","Львівська область","Миколаївська область","Полтавська область","Рівненська область","Сумська область","Тернопільська область","Харківська область","Хмельницька область","Черкаська область","Чернівецька область","Чернігівська область","Донецька область","Луганська область","Херсонська область","АР Крим","м. Севастополь"};
 private static final String[] REGION_HOSTS={"krem","kem","oem","dnem"};
 private String region="kyiv-region",lookupRegion="kyiv-region",streetRegion="";
 private int regionIndex(String id){for(int i=0;i<REGION_IDS.length;i++)if(REGION_IDS[i].equals(id))return i;return 0;}
 private String regionName(String id){return REGION_NAMES[regionIndex(id)];}
 private String site(String id){int n=regionIndex(id);return n<4?"https://www.dtek-"+REGION_HOSTS[n]+".com.ua/ua/shutdowns":"https://github.com/fastiuk/ukraine-energy-monitor";}
 private String ajax(String id){int n=regionIndex(id);if(n>=4)throw new IllegalArgumentException("No DTEK directory");return "https://www.dtek-"+REGION_HOSTS[n]+".com.ua/ua/ajax";}
 private void regionPicker(java.util.function.Consumer<String> done){List<String> names=new ArrayList<>(Arrays.asList(REGION_NAMES));names.sort(java.text.Collator.getInstance(Locale.forLanguageTag("uk")));pick("Область","Обери область та оператора",names,true,name->done.accept(REGION_IDS[Arrays.asList(REGION_NAMES).indexOf(name)]));}
 private void loadCache(String id){data=null;source=prefs.getString("source_"+id,"");fetched=prefs.getLong("fetched_"+id,0);try{data=new JSONObject(prefs.getString("data_"+id,"{}"));JSONObject background=Alerts.read(this,id);long checked=Alerts.cache(this).getLong("checked_"+id,0);if(Alerts.publication(background)>0&&(stamp(background)>stamp(data)||(stamp(background)==stamp(data)&&checked>=fetched))){data=background;fetched=checked;source=background.optString("source","Lampo API");}}catch(Exception ignored){}}
 private void storeCache(String id,JSONObject j,String origin,long at){prefs.edit().putString("data_"+id,j.toString()).putString("source_"+id,origin).putLong("fetched_"+id,at).apply();if(region.equals(id)){data=j;source=origin;fetched=at;}}
 private boolean snowEnabled(){return prefs.getBoolean("snow",true)&&LocalDate.now(Schedule.ZONE).getMonthValue()==12;}
 private final long snowEpoch=SystemClock.uptimeMillis();
 private class Snow extends View {
  final android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  final float[] x=new float[48],y=new float[48],speed=new float[48],radius=new float[48],phase=new float[48];
  Snow(){super(MainActivity.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);setClickable(false);setFocusable(false);Random rand=new Random(3719);for(int i=0;i<x.length;i++){x[i]=rand.nextFloat();y[i]=rand.nextFloat();speed[i]=9+rand.nextFloat()*20;radius[i]=.65f+rand.nextFloat()*1.5f;phase[i]=rand.nextFloat()*6.28318f;}}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);if(!snowEnabled()||getWidth()<1||getHeight()<1)return;
   boolean animated=!Reliability.saver(MainActivity.this);double t=animated?(SystemClock.uptimeMillis()-snowEpoch)/1000.0:0;float w=getWidth(),h=getHeight(),density=getResources().getDisplayMetrics().density;
   p.setColor(light()?0xff7993ad:0xfff1f5ff);for(int i=0;i<(animated?x.length:18);i++){double yy=(y[i]*h+t*speed[i]*density)%(h+24*density)-12*density;double xx=x[i]*w+Math.sin(t*(.25+i%4*.07)+phase[i])*(6+i%5*3)*density;p.setAlpha(35+i%6*18);c.drawCircle((float)xx,(float)yy,radius[i]*density,p);}
   if(animated&&isShown()&&hasWindowFocus())postInvalidateDelayed(33);
  }
  @Override protected void onAttachedToWindow(){super.onAttachedToWindow();invalidate();}
  @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)invalidate();}
 }
 private class Garland extends View {
 final android.graphics.Paint p=new android.graphics.Paint(3);final int[] inks={0xffff737c,0xffffd45e,0xff70ef8e,0xff79baff};
 Garland(){super(MainActivity.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
 @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float w=getWidth();android.graphics.Path wire=new android.graphics.Path();wire.moveTo(0,dp(3));wire.quadTo(w/2,dp(21),w,dp(3));p.setColor(0xff46574d);p.setStrokeWidth(dp(1));p.setStyle(android.graphics.Paint.Style.STROKE);c.drawPath(wire,p);p.setStyle(android.graphics.Paint.Style.FILL);for(int i=0;i<15;i++){float t=(i+.5f)/15f,x=w*t,y=dp(3+36*t*(1-t));p.setColor(0xff4b5752);c.drawRoundRect(x-dp(2),y,x+dp(2),y+dp(4),dp(1),dp(1),p);p.setColor(inks[i%4]);p.setAlpha(30);c.drawCircle(x,y+dp(7),dp(6),p);p.setAlpha(255);c.drawOval(x-dp(3),y+dp(3),x+dp(3),y+dp(10),p);}}
 }
 private void decorateHero(LinearLayout hero){add(root,hero,14);}
 private static final int BG=0xff101114,PANEL=0xff202126,TEXT=0xfff7f7f9,DIM=0xffafb0b9,GREEN=0xff70ef8e,RED=0xffff777c,AMBER=0xffffd45e;
 private final ExecutorService executor=Executors.newSingleThreadExecutor();
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable ticker=new Runnable(){public void run(){if(!isFinishing()){if(System.currentTimeMillis()-lastAttempt>=Reliability.poll(MainActivity.this))refresh(false,false);else if(tab==0)render();ScheduleWidget.refresh(MainActivity.this);Alerts.status(MainActivity.this);if(SystemClock.elapsedRealtime()-lastUsage>=240000){lastUsage=SystemClock.elapsedRealtime();sendUsage();}handler.postDelayed(this,60000);}}};
 private SharedPreferences prefs; private JSONArray addresses=new JSONArray(); private int selected=-1,offset=0; private JSONObject data;
 private String group="",message="",source=""; private boolean busy=false;
 private long lastAttempt=0,fetched=0; private ScrollView scroll; private LinearLayout root; private HorizontalScrollView placesScroll; private int placesOffset=0; private boolean revealPlace=false; private Snow snowOverlay;
 @Override public void onCreate(Bundle state){prefs=getSharedPreferences("lampa",MODE_PRIVATE);if(light())setTheme(android.R.style.Theme_Material_Light_NoActionBar);super.onCreate(state);if(state!=null)tab=state.getInt("tab",0);group=prefs.getString("group","");source=prefs.getString("source","");try{addresses=new JSONArray(prefs.getString("addresses","[]"));}catch(Exception ignored){} selected=prefs.getInt("selectedAddress",-1);for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&p.optBoolean("pinned",false)){selected=i;break;}}JSONObject initial=addresses.optJSONObject(selected);if(initial!=null)group=initial.optString("group","");else if(addresses.length()>0){selected=0;initial=addresses.optJSONObject(0);if(initial!=null)group=initial.optString("group","");}fetched=prefs.getLong("fetched",0);try{data=new JSONObject(prefs.getString("data","{}"));}catch(Exception ignored){}JSONObject e=addresses.optJSONObject(selected);region=e==null?"kyiv-region":e.optString("region","kyiv-region");if(!prefs.contains("data_kyiv-region")&&data!=null&&"kyiv-region".equals(data.optString("regionId"))){storeCache("kyiv-region",data,source,fetched);}loadCache(region);render();handler.post(()->{if(!isDestroyed()){Alerts.configure(this,true);refresh(false,false);handleShared(getIntent());}});}
 @Override public void onResume(){super.onResume();watchNetwork();handler.removeCallbacks(ticker);handler.postDelayed(ticker,60000);if(prefs!=null){loadCache(region);Alerts.configure(this,false);ScheduleWidget.refresh(this);Alerts.status(this);explainUsage();sendUsage();long now=System.currentTimeMillis();if(prefs.getBoolean("autoUpdates",true)&&now-prefs.getLong("lastUpdateCheck",0)>21600000){prefs.edit().putLong("lastUpdateCheck",now).apply();Updates.check(this,executor,false);}}if(prefs!=null&&System.currentTimeMillis()-lastAttempt>Reliability.poll(this))refresh(false,false);}
 @Override public void onPause(){handler.removeCallbacks(ticker);stopNetwork();super.onPause();}
 @Override public void onDestroy(){handler.removeCallbacks(ticker);stopNetwork();if(locationDialog!=null)locationDialog.dismiss();geocodeExecutor.shutdownNow();executor.shutdownNow();addressExecutor.shutdownNow();reportsWorker.shutdownNow();super.onDestroy();}
 private boolean light(){String theme=prefs==null?"dark":prefs.getString("theme","dark");return "light".equals(theme)||("system".equals(theme)&&(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)!=android.content.res.Configuration.UI_MODE_NIGHT_YES);}
 private int accent(){return prefs==null?AMBER:prefs.getInt("accent",AMBER);}
 private int fg(int c){if(c==AMBER)c=accent();if(!light())return c;if(c==TEXT)return 0xff191b20;if(c==DIM)return 0xff555961;if(c==GREEN)return 0xff146535;if(c==RED)return 0xffa52a38;if(c==BG)return BG;if(c==accent()||c==AMBER)return 0xff795711;int r=(c>>16)&255,g=(c>>8)&255,b=c&255;if(r+g+b>450)return android.graphics.Color.rgb(r*55/100,g*55/100,b*55/100);return c;}
 private int surface(int c){if(c==AMBER)return accent();String theme=prefs==null?"dark":prefs.getString("theme","dark");if("amoled".equals(theme)&&(c==BG||c==PANEL))return c==BG?0xff000000:0xff151619;if(!light())return c;if(c==BG)return 0xfff2f3f5;if(c==PANEL)return 0xffffffff;int r=(c>>16)&255,g=(c>>8)&255,b=c&255;if(Math.max(r,Math.max(g,b))<110)return android.graphics.Color.rgb(220+r/4,220+g/4,220+b/4);return c;}
 @Override protected void onSaveInstanceState(Bundle out){out.putInt("tab",tab);super.onSaveInstanceState(out);}
 private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 private GradientDrawable shape(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(surface(c));d.setCornerRadius(dp(r));return d;}
 private TextView text(String s,int z,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(fg(c));if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
 private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private void add(LinearLayout l,View v,int m){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(m);l.addView(v,p);}
 private LinearLayout panel(){LinearLayout l=column();l.setPadding(dp(16),dp(15),dp(16),dp(15));l.setBackground(shape(PANEL,20));return l;}
 private TextView action(String s,Runnable click){TextView b=text(s,14,AMBER,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(8),dp(14),dp(8),dp(14));b.setBackground(shape(PANEL,14));b.setOnClickListener(v->click.run());return b;}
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
  LinearLayout head=row();weighted(head,text(title,24,TEXT,true),0);TextView close=text("×",27,DIM,true);close.setGravity(Gravity.CENTER);close.setBackground(shape(0xff34353b,12));close.setContentDescription("Закрити");close.setOnClickListener(v->d.dismiss());fixed(head,close,42,42,6);add(body,head,10);
  if(!subtitle.isEmpty())add(body,text(subtitle,14,DIM,false),6);
  content.accept(body);ScrollView wrap=new ScrollView(this){@Override protected void onMeasure(int w,int h){int max=(int)(getResources().getDisplayMetrics().heightPixels*.87f);super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(Math.min(max,View.MeasureSpec.getSize(h)>0?View.MeasureSpec.getSize(h):max),View.MeasureSpec.AT_MOST));}};wrap.setFillViewport(false);wrap.addView(body,new FrameLayout.LayoutParams(-1,-2));d.setContentView(wrap);Window w=d.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
  d.show();if(w!=null){w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels,dp(560)),-2);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams a=w.getAttributes();a.dimAmount=.62f;w.setAttributes(a);}return d;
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
 private List<String> keys(JSONObject obj){List<String> out=new ArrayList<>();if(obj!=null){Iterator<String> it=obj.keys();while(it.hasNext())out.add(it.next());}out.sort(java.text.Collator.getInstance(Locale.forLanguageTag("uk")));return out;}
 private List<String> arrayStrings(JSONArray a){List<String> out=new ArrayList<>();if(a!=null)for(int i=0;i<a.length();i++){String x=a.optString(i,"");if(!x.isEmpty())out.add(x);}out.sort(java.text.Collator.getInstance(Locale.forLanguageTag("uk")));return out;}
 private List<String> knownGroups(String id){List<String> known=new ArrayList<>();try{JSONObject cached=new JSONObject(prefs.getString("data_"+id,"{}"));JSONObject fact=cached.optJSONObject("fact"),days=fact==null?null:fact.optJSONObject("data");if(days!=null)for(String day:keys(days)){JSONObject dayObj=days.optJSONObject(day);for(String g:keys(dayObj))if(g.matches("GPV[0-9]+(?:\\.[0-9]+)?")&&!known.contains(g.substring(3)))known.add(g.substring(3));}}catch(Exception ignored){}
 if(known.isEmpty()&&id.equals("chernivtsi-oe")){for(int n=1;n<=12;n++)known.add(""+n);}if(known.isEmpty()){int count=id.equals("kyiv")?60:id.equals("dnipro")?18:6;for(int i=1;i<=count;i++){known.add(i+".1");if(count==6)known.add(i+".2");}}
 known.sort((a,b)->{int c=Integer.compare(Integer.parseInt(a.split("\\.")[0]),Integer.parseInt(b.split("\\.")[0]));return c==0?a.compareTo(b):c;});return known;}
 private void choose(){String id=lookupRegion;pick("Обрати підчергу",regionName(id),knownGroups(id),true,g->{lookupRegion=id;saveLocation("Підчерга "+g,"GPV"+g,true,"","","",null);});}
 private LinearLayout placeOption(String glyph,String title,String hint,boolean primary,Runnable click){
  LinearLayout v=row();v.setPadding(dp(13),dp(12),dp(13),dp(12));v.setMinimumHeight(dp(68));v.setBackground(shape(primary?0xff3a3322:0xff303137,15));
  fixed(v,new Glyph(glyph,primary?AMBER:DIM),32,32,0);LinearLayout labels=column();add(labels,text(title,16,TEXT,true),0);add(labels,text(hint,12,DIM,false),3);weighted(v,labels,12);v.setOnClickListener(w->click.run());return v;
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
 private RadioGroup alertTimes(int minutes){RadioGroup times=new RadioGroup(this);times.setOrientation(LinearLayout.HORIZONTAL);for(int m:new int[]{15,30}){RadioButton r=new RadioButton(this);r.setId(View.generateViewId());r.setTag(m);r.setText("За "+m+" хв");r.setTextColor(fg(TEXT));times.addView(r);if(minutes==m)times.check(r.getId());}if(times.getCheckedRadioButtonId()==-1)times.check(times.getChildAt(0).getId());return times;}
 private int alertMinutes(RadioGroup group){View v=group.findViewById(group.getCheckedRadioButtonId());return v!=null&&Integer.valueOf(30).equals(v.getTag())?30:15;}
 private void enableTimes(RadioGroup g,boolean enabled){for(int i=0;i<g.getChildCount();i++)g.getChildAt(i).setEnabled(enabled);}
 private void notificationSettings(int index){
  JSONObject entry=addresses.optJSONObject(index);if(entry==null)return;
  final Dialog[] d=new Dialog[1];d[0]=sheet("Сповіщення",placeName(entry)+" · Підчерга "+entry.optString("group").replace("GPV",""),l->{
   Toggle master=alertSwitch("Увімкнути сповіщення",entry.optBoolean("notify",false));
   Toggle before=alertSwitch("До відключення світла",entry.optBoolean("notifyBefore",true));
   Toggle restore=alertSwitch("До увімкнення світла",entry.optBoolean("notifyRestore",false));
   Toggle changes=alertSwitch("Зміни графіка",entry.optBoolean("notifyChanges",true));
   Toggle emergency=alertSwitch("Аварійні та екстрені відключення",entry.optBoolean("notifyEmergency",true));
   RadioGroup offTimes=alertTimes(entry.optInt("notifyMinutes",15)),onTimes=alertTimes(entry.optInt("restoreMinutes",15));
   add(l,master,10);add(l,before,10);add(l,offTimes,0);add(l,restore,8);add(l,onTimes,0);add(l,changes,8);add(l,emergency,8);Toggle quiet=alertSwitch("Тихі години",entry.optBoolean("quiet",false));add(l,quiet,8);LinearLayout quietRow=row();EditText startHour=new EditText(this),endHour=new EditText(this);for(EditText e:new EditText[]{startHour,endHour}){e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setTextColor(fg(TEXT));e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2)});}startHour.setText(String.valueOf(entry.optInt("quietStart",22)));endHour.setText(String.valueOf(entry.optInt("quietEnd",7)));weighted(quietRow,text("З",14,DIM,false),0);weighted(quietRow,startHour,0);weighted(quietRow,text("До",14,DIM,false),0);weighted(quietRow,endHour,0);add(l,quietRow,4);add(l,sheetButton("Звуки сповіщень Android",false,()->{Alerts.channels(this);startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}),8);
   Runnable update=()->{boolean on=master.isChecked();before.setEnabled(on);restore.setEnabled(on);changes.setEnabled(on);emergency.setEnabled(on);enableTimes(offTimes,on&&before.isChecked());enableTimes(onTimes,on&&restore.isChecked());};
   master.setOnCheckedChangeListener((v,on)->update.run());before.setOnCheckedChangeListener((v,on)->update.run());restore.setOnCheckedChangeListener((v,on)->update.run());update.run();
   add(l,text("Час за графіком оператора. Доставка залежить від інтернету та налаштувань Android.",12,DIM,false),10);
   add(l,sheetButton("Зберегти",true,()->{try{int qStart=Integer.parseInt(startHour.getText().toString()),qEnd=Integer.parseInt(endHour.getText().toString());if(qStart<0||qStart>23||qEnd<0||qEnd>23){Toast.makeText(this,"Введи години від 0 до 23",Toast.LENGTH_SHORT).show();return;}entry.put("quiet",quiet.isChecked()).put("quietStart",qStart).put("quietEnd",qEnd).put("notify",master.isChecked()).put("notifyBefore",before.isChecked()).put("notifyMinutes",alertMinutes(offTimes)).put("notifyRestore",restore.isChecked()).put("restoreMinutes",alertMinutes(onTimes)).put("notifyChanges",changes.isChecked()).put("notifyEmergency",emergency.isChecked());persist();}catch(Exception invalid){Toast.makeText(this,"Перевір тихі години",Toast.LENGTH_SHORT).show();return;}d[0].dismiss();if(master.isChecked()&&android.os.Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this)){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);}else{Alerts.configure(this,true);Alerts.scan(this);}render();}),10);
  });
 }
 private String notificationSummary(JSONObject p){List<String> parts=new ArrayList<>();if(p.optBoolean("notifyBefore",true))parts.add("вимкнення "+p.optInt("notifyMinutes",15)+" хв");if(p.optBoolean("notifyRestore",false))parts.add("увімкнення "+p.optInt("restoreMinutes",15)+" хв");return parts.isEmpty()?"Увімкнено":"Увімкнено · "+String.join(" · ",parts);}
 private Toggle alertSwitch(String label,boolean value){return new Toggle(label,value);}
 private class Toggle extends CompoundButton {
  final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
  Toggle(String label,boolean value){super(MainActivity.this);setButtonDrawable((android.graphics.drawable.Drawable)null);setBackground(shape(PANEL,14));setText(label);setTextColor(fg(TEXT));setTextSize(14);setPadding(dp(12),dp(6),dp(100),dp(6));setMinHeight(dp(48));setGravity(Gravity.CENTER_VERTICAL|Gravity.START);setClickable(true);setFocusable(true);setChecked(value);}
  @Override public CharSequence getAccessibilityClassName(){return "android.widget.Switch";}
  @Override public void setChecked(boolean checked){super.setChecked(checked);if(android.os.Build.VERSION.SDK_INT>=30)setStateDescription(checked?"Увімкнено":"Вимкнено");invalidate();}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float right=getWidth()-dp(8),left=right-dp(82),top=(getHeight()-dp(30))/2f;paint.setColor(isChecked()?surface(AMBER):surface(0xff34353b));paint.setAlpha(isEnabled()?255:110);c.drawRoundRect(left,top,right,top+dp(30),dp(9),dp(9),paint);paint.setColor(isChecked()?0xff101114:fg(DIM));paint.setAlpha(isEnabled()?255:135);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));paint.setTextSize(dp(11));paint.setTextAlign(android.graphics.Paint.Align.CENTER);c.drawText(isChecked()?"Увімк.":"Вимк.",(left+right)/2,(getHeight()-paint.ascent()-paint.descent())/2,paint);}
 }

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
  add(l,sheetButton("Сповіщення",false,()->{d[0].dismiss();notificationSettings(index);}),8);
  add(l,sheetButton("Поділитися графіком",false,()->{d[0].dismiss();shareAddress(a);}),8);
   add(l,sheetButton("Фактична наявність світла",false,()->{d[0].dismiss();community(a);}),8);
   add(l,sheetButton("Видалити адресу",false,()->{d[0].dismiss();removeAddress(index);}),8);
 });}
 private void recheckAddress(int index,JSONObject existing){String id=existing.optString("region");JSONArray path=existing.optJSONArray("lookupPath");
  if(path==null){new AlertDialog.Builder(this).setTitle("Повторна перевірка адреси").setMessage("Для адреси зі старої версії потрібно один раз обрати точну адресу в довіднику оператора. Поточну підчергу не буде змінено без підтвердження.").setNegativeButton("Скасувати",null).setPositiveButton("Перевірити",(d,w)->{recheckIndex=index;lookupRegion=id;addAddress();}).show();return;}
  new AlertDialog.Builder(this).setTitle("Перевірити підчергу?").setMessage("Надішлемо ідентифікатори збереженої адреси довіднику цього оператора.").setNegativeButton("Скасувати",null).setPositiveButton("Перевірити",(d,w)->{
    String endpoint=LAMPO_API+"/address?region="+id+"&path="+encodeSafe(path.toString());
    loadAddress("Перевірка підчерги",()->new JSONObject(download(endpoint,256*1024)),res->{List<String> gs=arrayStrings(res.optJSONArray("groups"));if(gs.isEmpty()){sheet("Не вдалося перевірити",res.optString("error","Оператор не підтвердив підчергу. Попередні дані збережено."),l->{});return;}if(gs.size()==1)confirmRecheck(index,existing,existing.optString("address"),"GPV"+gs.get(0).replaceFirst("^GPV",""),path);else pick("Підчерги оператора","Обери підтверджену підчергу",gs,false,g->confirmRecheck(index,existing,existing.optString("address"),"GPV"+g.replaceFirst("^GPV",""),path));},()->recheckAddress(index,existing));}).show();
 }
 private void confirmRecheck(int index,JSONObject existing,String label,String proposed,JSONArray path){if(addresses.optJSONObject(index)!=existing||!proposed.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))return;String old=existing.optString("group");new AlertDialog.Builder(this).setTitle("Результат перевірки").setMessage(label+"\nПоточна: "+old.replace("GPV","")+"\nПідтверджена оператором: "+proposed.replace("GPV","")).setNegativeButton("Залишити без змін",null).setPositiveButton("Підтвердити",(d,w)->{if(addresses.optJSONObject(index)!=existing)return;try{existing.put("address",label).put("group",proposed).put("lookupPath",path).put("addressChecked",System.currentTimeMillis());if(index==selected){group=proposed;loadCache(region);}persist();PushSync.schedule(this,true);render();}catch(Exception ignored){}}).show();}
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
    previews[k]=new Glyph(PLACE_ICONS[k],selectedColor[0]);cell.addView(previews[k],new FrameLayout.LayoutParams(dp(30),dp(30),Gravity.CENTER));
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
  body.requestFocus();d.show();if(w!=null){w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels,dp(560)),-2);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams attrs=w.getAttributes();attrs.dimAmount=.62f;w.setAttributes(attrs);}
 }
 private GradientDrawable placeBackground(boolean chosen){GradientDrawable b=shape(chosen?0xff393324:0xff25262c,16);b.setStroke(dp(chosen?2:1),chosen?fg(AMBER):surface(0xff393a42));return b;}
 private void manageAddresses(){final Dialog[] d=new Dialog[1];d[0]=sheet("Збережені адреси","Натисни, щоб обрати · затисни для налаштувань",l->{
  ScrollView sc=new ScrollView(this){@Override protected void onMeasure(int w,int h){int cap=Math.min(dp(460),(int)(getResources().getDisplayMetrics().heightPixels*.48f));super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(cap,View.MeasureSpec.AT_MOST));}};sc.setFillViewport(false);sc.setVerticalScrollBarEnabled(false);LinearLayout items=column();sc.addView(items);
  for(int i=0;i<addresses.length();i++){final int n=i;JSONObject a=addresses.optJSONObject(i);if(a==null)continue;LinearLayout item=row();item.setPadding(dp(12),dp(12),dp(8),dp(12));item.setMinimumHeight(dp(86));item.setBackground(placeBackground(i==selected));fixed(item,new Glyph(placeIcon(a),placeColor(a)),30,34,0);LinearLayout labels=column();add(labels,text(placeName(a)+(a.optBoolean("pinned",false)?" · Основне":""),16,TEXT,true),0);add(labels,text(placeDetail(a),13,DIM,false),4);weighted(item,labels,10);TextView more=text("⋯",24,AMBER,true);more.setGravity(Gravity.CENTER);more.setContentDescription("Налаштування місця");fixed(item,more,44,44,4);more.setOnClickListener(v->{d[0].dismiss();placeActions(n);});item.setOnClickListener(v->{d[0].dismiss();selectAddress(n);});item.setOnLongClickListener(v->{d[0].dismiss();placeActions(n);return true;});add(items,item,8);}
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
   fixed(content,new Glyph(placeIcon(a),placeColor(a)),25,25,0);
   LinearLayout labels=column();
   TextView title=text(compactPlaceName(a),14,TEXT,true);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);add(labels,title,0);
   TextView sub=text(compactPlaceDetail(a),11,DIM,false);sub.setMaxLines(2);sub.setEllipsize(android.text.TextUtils.TruncateAt.END);add(labels,sub,2);
   weighted(content,labels,7);card.addView(content,new FrameLayout.LayoutParams(-1,-1));
   if(a.optBoolean("pinned",false)){
    Glyph pin=new Glyph("pushpin",AMBER);FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(dp(15),dp(15),Gravity.TOP|Gravity.RIGHT);pp.topMargin=dp(6);pp.rightMargin=dp(6);card.addView(pin,pp);
   }
   card.setContentDescription(placeName(a)+", "+placeDetail(a)+(a.optBoolean("pinned",false)?", основне":"")+(chosen?", обрано":""));
   card.setOnClickListener(v->{if(n!=selected)selectAddress(n);});card.setOnLongClickListener(v->{placeActions(n);return true;});
   fixed(cards,card,getResources().getConfiguration().screenWidthDp>=600?180:156,66,cards.getChildCount()==0?0:7);if(chosen)active[0]=card;
  }
  LinearLayout plus=column();plus.setGravity(Gravity.CENTER);plus.setBackground(placeBackground(false));centerAdd(plus,new Glyph("plus",AMBER),23,23,0);TextView label=text("Додати",11,AMBER,true);label.setGravity(Gravity.CENTER);centerAdd(plus,label,-1,-2,2);plus.setOnClickListener(v->addLocation());fixed(cards,plus,62,66,7);
  add(root,sc,4);final int offset=placesOffset;final boolean reveal=revealPlace;revealPlace=false;sc.post(()->{if(placesScroll!=sc)return;int x=offset;if(reveal&&active[0]!=null){if(active[0].getLeft()<x)x=active[0].getLeft();else if(active[0].getRight()>x+sc.getWidth())x=active[0].getRight()-sc.getWidth();}sc.scrollTo(Math.max(0,x),0);});
 }
 private void removeAddress(int i){JSONObject a=addresses.optJSONObject(i);if(a==null)return;final Dialog[] d=new Dialog[1];d[0]=sheet("Видалити адресу?",a.optString("address"),l->{add(l,sheetButton("Видалити",false,()->{d[0].dismiss();addresses.remove(i);if(addresses.length()==0){selected=-1;group="";persist();render();}else selectAddress(i==selected?Math.min(i,addresses.length()-1):Math.max(0,selected-(i<selected?1:0)));}),14);add(l,sheetButton("Скасувати",false,()->d[0].dismiss()),8);});}
 private void saveLocation(String label,String g,boolean groupOnly,String city,String street,String house,JSONObject response){
  try{JSONArray lookupPath=pendingLookupPath;pendingLookupPath=null;if(recheckIndex>=0){int target=recheckIndex;recheckIndex=-1;JSONObject existing=addresses.optJSONObject(target);if(existing!=null&&lookupRegion.equals(existing.optString("region"))&&!groupOnly&&lookupPath!=null){confirmRecheck(target,existing,label,g,lookupPath);return;}}for(int i=0;i<addresses.length();i++){JSONObject old=addresses.optJSONObject(i);if(old!=null&&label.equals(old.optString("address"))&&g.equals(old.optString("group"))&&lookupRegion.equals(old.optString("region","kyiv-region"))){selectAddress(i);return;}}
   JSONObject added=new JSONObject().put("address",label).put("group",g).put("groupOnly",groupOnly).put("region",lookupRegion).put("city",city).put("street",street).put("house",house);if(!groupOnly&&lookupPath!=null)added.put("lookupPath",lookupPath).put("addressChecked",System.currentTimeMillis());addresses.put(added);
   revealPlace=true;selectAddress(addresses.length()-1);editPlace(addresses.length()-1);if(fetched==0)refresh(false,false);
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
 private void confirmLocation(String label,String g,String city,String street,String house,JSONObject result){final Dialog[] d=new Dialog[1];d[0]=sheet("Підтвердити адресу",label,l->{LinearLayout card=row();card.setBackground(shape(0xff22362e,15));card.setPadding(dp(14),dp(14),dp(14),dp(14));fixed(card,new Glyph("zap",GREEN),34,34,0);LinearLayout labels=column();add(labels,text("Підчерга "+g.replace("GPV",""),22,GREEN,true),0);add(labels,text("Знайдено у довіднику оператора",13,DIM,false),4);weighted(card,labels,12);add(l,card,16);add(l,sheetButton("Зберегти адресу",true,()->{d[0].dismiss();saveLocation(label,g,false,city,street,house,result);}),14);});}
 private String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
 private String pageToken(String html){java.util.regex.Matcher tags=java.util.regex.Pattern.compile("<meta\\b[^>]*>",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(html);while(tags.find()){String tag=tags.group();if(!java.util.regex.Pattern.compile("name\\s*=\\s*['\"]csrf-token['\"]",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(tag).find())continue;java.util.regex.Matcher value=java.util.regex.Pattern.compile("content\\s*=\\s*['\"]([^'\"]+)['\"]",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(tag);if(value.find())return value.group(1);}return "";}
 private String addressHttp(String url,String form,int cap)throws Exception{URI uri=URI.create(url);HttpURLConnection c=(HttpURLConnection)uri.toURL().openConnection();c.setConnectTimeout(8000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","Lampa-Android/0.3");c.setRequestProperty("Accept-Language","uk");c.setRequestProperty("Accept-Encoding","gzip");for(Map.Entry<String,List<String>> h:addressCookies.get(uri,Collections.emptyMap()).entrySet())for(String v:h.getValue())c.addRequestProperty(h.getKey(),v);try{if(form!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");c.setRequestProperty("Accept","application/json");c.setRequestProperty("X-Requested-With","XMLHttpRequest");c.setRequestProperty("Origin",URI.create(site(lookupRegion)).getScheme()+"://"+URI.create(site(lookupRegion)).getHost());c.setRequestProperty("Referer",site(lookupRegion));if(!csrf.isEmpty())c.setRequestProperty("X-CSRF-Token",csrf);byte[] b=form.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);try(OutputStream out=c.getOutputStream()){out.write(b);}}int code=c.getResponseCode();addressCookies.put(uri,c.getHeaderFields());if(code!=200)throw new IOException("HTTP "+code);try(InputStream raw=c.getInputStream();InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>cap)throw new IOException("Response too large");out.write(b,0,n);}return out.toString("UTF-8");}}finally{c.disconnect();}}
 private String csrfRegion="";
 private JSONObject addressPost(String form)throws Exception{if(csrf.isEmpty()||!lookupRegion.equals(csrfRegion)){csrf=pageToken(addressHttp(site(lookupRegion),null,3*1024*1024));csrfRegion=lookupRegion;}try{JSONObject r=new JSONObject(addressHttp(ajax(lookupRegion),form,8*1024*1024));if(!r.optBoolean("result",false))throw new IOException("DTEK returned no result");return r;}catch(Exception e){csrf="";throw e;}}
 private JSONObject fact(){return data==null?null:data.optJSONObject("fact");}
 private int[] slots(LocalDate day){int[] a=new int[48];JSONObject f=fact(),days=f==null?null:f.optJSONObject("data");if(days==null)return a;Iterator<String> keys=days.keys();while(keys.hasNext()){String k=keys.next();try{if(!Schedule.day(k).equals(day))continue;JSONObject d=days.optJSONObject(k),g=d==null?null:d.optJSONObject(group);if(g==null)continue;for(int i=0;i<24;i++){String s=g.optString(""+(i+1),"");a[i*2]=Schedule.half(s,0);a[i*2+1]=Schedule.half(s,1);}break;}catch(Exception ignored){}}return a;}
 private boolean hasSlots(int[] a){for(int v:a)if(v!=Schedule.UNKNOWN)return true;return false;}
 private int color(int s){return s==Schedule.ON?GREEN:s==Schedule.OFF?RED:s==Schedule.MAYBE?AMBER:DIM;}
 private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 private void weighted(LinearLayout l,View v,int gap){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.leftMargin=dp(gap);l.addView(v,p);}
 private void fixed(LinearLayout l,View v,int w,int h,int gap){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(w),dp(h));p.leftMargin=dp(gap);l.addView(v,p);}
 private void centerAdd(LinearLayout l,View v,int w,int h,int gap){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.topMargin=dp(gap);p.gravity=Gravity.CENTER_HORIZONTAL;l.addView(v,p);}
 private GradientDrawable gradient(int a,int b,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{surface(a),surface(b)});d.setCornerRadius(dp(radius));return d;}
 private int tint(int s){return s==Schedule.ON?0xff1b3629:s==Schedule.OFF?0xff42252b:s==Schedule.MAYBE?0xff3c3322:0xff292b32;}
 private String shortState(int s){return s==Schedule.ON?"Є":s==Schedule.OFF?"Немає":s==Schedule.MAYBE?"Можливо":"Невідомо";}
 private String range(int start,int end){if(start>=48)return Schedule.time(start-48)+"–"+Schedule.time(end-48)+" (завтра)";return Schedule.time(start)+"–"+(end<=48?Schedule.time(end):Schedule.time(end-48)+" (завтра)");}
 private String until(int end){return end==48?"00:00":Schedule.time(end%48)+(end>48?" завтра":"");}
 private class Glyph extends View{
  final String kind;int ink;final android.graphics.Paint p=new android.graphics.Paint(3);
  Glyph(String kind,int ink){super(MainActivity.this);this.kind=kind;this.ink=ink;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
  void line(android.graphics.Canvas c,float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
  void path(android.graphics.Canvas c,float... a){android.graphics.Path q=new android.graphics.Path();q.moveTo(a[0],a[1]);for(int i=2;i<a.length;i+=2)q.lineTo(a[i],a[i+1]);c.drawPath(q,p);}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float z=Math.min(getWidth(),getHeight())/48f;c.save();c.translate((getWidth()-48*z)/2,(getHeight()-48*z)/2);c.scale(z,z);p.setColor(fg(ink));p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(2.8f);p.setStrokeCap(android.graphics.Paint.Cap.ROUND);p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
   switch(kind){
    case "bulb":case "off":{android.graphics.Path q=new android.graphics.Path();q.moveTo(17,33);q.cubicTo(17,26,10,26,10,17);q.cubicTo(10,0,38,0,38,17);q.cubicTo(38,26,31,26,31,33);q.close();c.drawPath(q,p);line(c,18,38,30,38);line(c,20,43,28,43);if(kind.equals("off")){p.setStrokeWidth(4);line(c,7,39,41,5);}else{line(c,24,1,24,3);line(c,3,17,5,17);line(c,43,17,45,17);line(c,7,5,9,7);line(c,39,5,41,3);}break;}
    case "info":c.drawCircle(24,24,17,p);line(c,24,22,24,33);c.drawCircle(24,15,1,p);break;
    case "bell":{android.graphics.Path q=new android.graphics.Path();q.moveTo(8,33);q.lineTo(12,27);q.lineTo(12,18);q.cubicTo(12,3,36,3,36,18);q.lineTo(36,27);q.lineTo(40,33);q.close();c.drawPath(q,p);c.drawArc(19,33,29,42,0,180,false,p);break;}
    case "pin":{android.graphics.Path q=new android.graphics.Path();q.moveTo(24,43);q.cubicTo(18,34,9,26,9,18);q.cubicTo(9,-1,39,-1,39,18);q.cubicTo(39,26,30,34,24,43);q.close();c.drawPath(q,p);c.drawCircle(24,18,6,p);break;}
    case "home":path(c,5,22,24,6,43,22);path(c,10,19,10,42,38,42,38,19);path(c,20,42,20,29,28,29,28,42);break;
    case "work":c.drawRoundRect(5,15,43,40,4,4,p);c.drawRoundRect(16,7,32,15,3,3,p);line(c,5,25,43,25);c.drawRoundRect(20,22,28,28,1,1,p);break;
    case "village":path(c,3,22,15,11,27,22);path(c,7,20,7,40,23,40,23,20);path(c,14,40,14,30,19,30,19,40);path(c,25,19,35,7,45,19);path(c,28,18,28,40,42,40,42,18);line(c,34,26,37,26);break;
    case "person":c.drawCircle(24,12,8,p);c.drawRoundRect(8,25,40,43,9,9,p);break;
    case "hospital":c.drawRoundRect(7,7,41,41,6,6,p);path(c,20,13,28,13,28,20,35,20,35,28,28,28,28,35,20,35,20,28,13,28,13,20,20,20,20,13);break;
    case "dog":{c.drawRoundRect(13,10,35,37,9,9,p);c.drawOval(5,8,15,28,p);c.drawOval(33,8,43,28,p);c.drawCircle(19,21,1,p);c.drawCircle(29,21,1,p);c.drawOval(21,26,27,30,p);line(c,24,30,24,33);break;}
    case "cat":{path(c,9,23,8,6,20,14,28,14,40,6,39,23);c.drawArc(9,13,39,40,0,180,false,p);c.drawCircle(18,25,1,p);c.drawCircle(30,25,1,p);path(c,21,29,24,32,27,29);line(c,4,27,13,29);line(c,35,29,44,27);line(c,4,34,13,33);line(c,35,33,44,34);break;}
    case "shop":path(c,7,21,11,7,37,7,41,21);c.drawRoundRect(7,19,41,26,3,3,p);path(c,10,26,10,42,38,42,38,26);path(c,20,42,20,31,28,31,28,42);line(c,19,7,17,19);line(c,29,7,31,19);break;
    case "heart":{android.graphics.Path q=new android.graphics.Path();q.moveTo(24,42);q.cubicTo(20,37,4,26,4,16);q.cubicTo(4,4,19,3,24,14);q.cubicTo(29,3,44,4,44,16);q.cubicTo(44,26,28,37,24,42);q.close();c.drawPath(q,p);break;}
    case "family":c.drawCircle(12,13,5,p);c.drawCircle(36,13,5,p);c.drawCircle(24,23,4,p);path(c,3,36,3,28,8,22,16,22,19,27);path(c,45,36,45,28,40,22,32,22,29,27);path(c,15,42,15,34,20,30,28,30,33,34,33,42);break;
    case "school":path(c,4,18,24,7,44,18,24,29,4,18);path(c,12,24,12,35,24,41,36,35,36,24);line(c,44,18,44,34);break;
    case "car":c.drawRoundRect(5,21,43,36,5,5,p);path(c,10,21,15,10,33,10,38,21);c.drawCircle(13,38,4,p);c.drawCircle(35,38,4,p);line(c,10,27,15,27);line(c,33,27,38,27);break;
    case "star":path(c,24,4,30,17,44,19,34,29,36,43,24,36,12,43,14,29,4,19,18,17,24,4);break;
    case "bookmark":path(c,13,6,35,6,35,42,24,34,13,42,13,6);break;
    case "pushpin":{c.save();c.rotate(40,24,24);path(c,15,5,33,5,33,9,29,12,29,24,35,29,35,32,13,32,13,29,19,24,19,12,15,9,15,5);line(c,24,32,24,45);c.restore();break;}
    case "swap":path(c,6,16,39,16,31,8);path(c,39,32,6,32,14,40);break;
    case "chart":path(c,8,8,8,40,43,40);path(c,13,31,22,23,29,27,40,12);break;
    case "settings":c.drawCircle(24,24,14,p);c.drawCircle(24,24,5,p);for(int n=0;n<8;n++){double a=n*Math.PI/4;line(c,(float)(24+14*Math.cos(a)),(float)(24+14*Math.sin(a)),(float)(24+19*Math.cos(a)),(float)(24+19*Math.sin(a)));}break;
    case "clock":c.drawCircle(24,24,18,p);path(c,24,12,24,24,32,29);break;
    case "zap":path(c,27,4,9,27,23,27,20,44,39,20,25,20,27,4);break;
    case "phone":c.drawRoundRect(13,4,35,44,4,4,p);line(c,20,10,28,10);line(c,22,38,26,38);break;
    case "cloud":{android.graphics.Path q=new android.graphics.Path();q.moveTo(11,35);q.cubicTo(0,35,2,20,12,19);q.cubicTo(12,5,31,3,36,17);q.cubicTo(51,17,49,35,37,35);q.close();c.drawPath(q,p);path(c,16,25,22,31,32,21);break;}
    case "plus":line(c,24,9,24,39);line(c,9,24,39,24);break;
    case "refresh":c.drawArc(8,8,40,40,35,300,false,p);path(c,40,9,40,23,27,23);break;
    case "dot":p.setStyle(android.graphics.Paint.Style.FILL);c.drawCircle(24,24,9,p);break;
   }c.restore();
  }
 }
 private void openLink(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception ignored){}}
 private void about(){sheet("Про застосунок","ЛампоСвіт · "+versionName(),l->{add(l,text("Розробник: mufi4ek",16,TEXT,true),12);add(l,text("Неофіційні графіки операторів. Фактична наявність світла може відрізнятися. Адреси зберігаються локально; пошукові запити передаються джерелу або налаштованому серверу.",14,DIM,false),8);add(l,text("Джерело: "+(source.isEmpty()?"ще не завантажено":source),13,DIM,false),8);Toggle snow=alertSwitch("Зимове оформлення",prefs.getBoolean("snow",true));snow.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("snow",on).apply();render();});add(l,snow,12);add(l,sheetButton("GitHub ↗",false,()->openLink("https://github.com/mufi4ek/lampo")),12);add(l,sheetButton("ДТЕК · outage-data-ua ↗",false,()->openLink("https://github.com/uapowerguardkit/outage-data-ua")),8);add(l,sheetButton("Обленерго · OE_OUTAGE_DATA ↗",false,()->openLink("https://github.com/yaroslav2901/OE_OUTAGE_DATA")),8);add(l,sheetButton("Повідомити про помилку ↗",false,()->openLink("https://t.me/OUTAGE_CHAT")),8);add(l,sheetButton("Вінницяобленерго · джерело ↗",false,()->openLink("https://github.com/vn-progr/gpv-voe-vinnytsia")),8);add(l,sheetButton("ЦЕК · джерело ↗",false,()->openLink("https://github.com/szheliab/DNIPRO_CEK_PARSER")),8);add(l,sheetButton("Чернівці · svitlyachok-data ↗",false,()->openLink("https://github.com/ABovsh/svitlyachok-data")),8);add(l,sheetButton("Офіційний сайт ДТЕК ↗",false,this::openOfficial),8);add(l,sheetButton("Ukraine Energy Monitor ↗",false,()->openLink("https://github.com/fastiuk/ukraine-energy-monitor")),8);add(l,sheetButton("Сервер кешу",false,this::cacheSettings),8);});}
 private String versionName(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "";}}
 private void cacheSettings(){final Dialog[] d=new Dialog[1];d[0]=sheet("Доступ до Lampo API","Ключ тестового доступу видає розробник. Він передається лише на api.lampo.pp.ua через HTTPS.",l->{
  EditText token=new EditText(this);token.setSingleLine(true);token.setTextColor(fg(TEXT));token.setHintTextColor(DIM);token.setHint("Ключ доступу");token.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);token.setText(prefs.getString("apiToken",""));add(l,token,12);
  add(l,sheetButton("Зберегти",true,()->{String value=token.getText().toString().trim();if(!value.isEmpty()&&!value.matches("[A-Za-z0-9_-]{32,128}")){token.setError("Некоректний ключ");return;}prefs.edit().putString("apiToken",value).putString("cacheBase",LAMPO_API).apply();Alerts.configure(this,true);d[0].dismiss();lastAttempt=0;refresh(false,false);}),12);
 });}
 private void todaySchedule(LocalDate day,int[] values,int current){
  LinearLayout timeline=panel();timeline.setPadding(dp(12),dp(10),dp(12),dp(10));
  LinearLayout heading=row();weighted(heading,text("Сьогодні · "+day.format(DateTimeFormatter.ofPattern("dd.MM")),16,TEXT,true),0);
  TextView reload=text(busy?"Оновлення…":"↻ Оновити",13,AMBER,true);reload.setPadding(dp(8),dp(6),0,dp(6));reload.setOnClickListener(v->refresh(true,false));heading.addView(reload,new LinearLayout.LayoutParams(-2,-2));add(timeline,heading,0);
  if(!hasSlots(values)){add(timeline,text("Графік недоступний",14,DIM,false),9);add(root,timeline,12);return;}
  for(int i=0;i<48;){
   int j=i+1;while(j<48&&values[j]==values[i])j++;
   boolean active=i<=current&&current<j;LinearLayout item=row();fixed(item,new Glyph("dot",color(values[i])),22,28,0);
   LinearLayout band=row();band.setPadding(dp(9),dp(8),dp(9),dp(8));
   GradientDrawable bg=shape(values[i]==Schedule.ON?0xff22362e:values[i]==Schedule.MAYBE?0xff373021:values[i]==Schedule.OFF?0xff39262a:0xff292a30,11);
   if(active)bg.setStroke(dp(1),color(values[i]));band.setBackground(bg);
   TextView label=text(shortState(values[i]),14,TEXT,true);band.addView(label,new LinearLayout.LayoutParams(-2,-2));
   TextView times=text(Schedule.time(i)+"–"+Schedule.time(j),14,DIM,false);times.setGravity(Gravity.END);weighted(band,times,5);weighted(item,band,4);
   item.setContentDescription(shortState(values[i])+", "+Schedule.time(i)+"–"+Schedule.time(j)+(active?", зараз":""));add(timeline,item,6);i=j;
  }
  add(root,timeline,12);
 }
 private boolean tomorrowExpanded=false;
 private String tomorrowKey="";
 private void tomorrowSchedule(LocalDate date,int[] values,String freshness){
  if(!ScheduleWindow.hasData(values))return;
  String key=region+"|"+group+"|"+date;if(!key.equals(tomorrowKey)){tomorrowKey=key;tomorrowExpanded=false;}
  LinearLayout card=panel();card.setPadding(dp(16),dp(14),dp(16),dp(14));
  LinearLayout heading=row();LinearLayout titles=column();add(titles,text("Завтра",19,TEXT,true),0);add(titles,text(date.format(DateTimeFormatter.ofPattern("d MMMM",new Locale("uk","UA"))),12,DIM,false),3);weighted(heading,titles,0);
  if(!"current".equals(freshness)){TextView badge=text("suspended".equals(freshness)?"Може не діяти":"Збережений",11,AMBER,false);heading.addView(badge,new LinearLayout.LayoutParams(-2,-2));}
  add(card,heading,0);
  int on=ScheduleWindow.count(values,Schedule.ON),off=ScheduleWindow.count(values,Schedule.OFF),maybe=ScheduleWindow.count(values,Schedule.MAYBE),unknown=ScheduleWindow.count(values,Schedule.UNKNOWN);
  LinearLayout totals=row();weighted(totals,scheduleTotal("Зі світлом",on,Schedule.ON),0);weighted(totals,scheduleTotal("Без світла",off,Schedule.OFF),8);add(card,totals,14);
  if(maybe+unknown>0)add(card,text((maybe>0?"Можливе: "+hoursLabel(maybe):"")+(maybe>0&&unknown>0?" · ":"")+(unknown>0?"Невідомо: "+hoursLabel(unknown):""),12,DIM,false),9);
  View scale=new View(this){
   final android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
   @Override protected void onDraw(android.graphics.Canvas c){
    super.onDraw(c);float w=getWidth()/48f,h=dp(12),radius=dp(5);
    p.setColor(surface(0xff34353b));c.drawRoundRect(0,0,getWidth(),h,radius,radius,p);
    for(int i=0;i<48;){int j=i+1;while(j<48&&values[j]==values[i])j++;float left=i*w+(i==0?0:dp(1)),right=j*w-(j==48?0:dp(1));p.setColor(values[i]==Schedule.UNKNOWN?(light()?0xffa1a5ad:0xff646771):fg(color(values[i])));if(right>left)c.drawRoundRect(left,0,right,h,Math.min(radius,(right-left)/2f),radius,p);i=j;}
    p.setColor(fg(DIM));p.setTextSize(10*getResources().getDisplayMetrics().scaledDensity);p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));float baseline=h+dp(7)-p.ascent();
    for(int k=0;k<=4;k++){p.setTextAlign(k==0?android.graphics.Paint.Align.LEFT:k==4?android.graphics.Paint.Align.RIGHT:android.graphics.Paint.Align.CENTER);c.drawText(String.format(Locale.ROOT,"%02d",k*6),getWidth()*k/4f,baseline,p);}
   }
  };
  scale.setContentDescription("Графік на завтра. Зі світлом "+hoursLabel(on)+", без світла "+hoursLabel(off)+", можливе "+hoursLabel(maybe)+", невідомо "+hoursLabel(unknown));
  LinearLayout.LayoutParams scaleParams=new LinearLayout.LayoutParams(-1,dp(32)+Math.round(10*getResources().getDisplayMetrics().scaledDensity));scaleParams.topMargin=dp(14);card.addView(scale,scaleParams);
  LinearLayout detail=row();detail.setMinimumHeight(dp(48));detail.setPadding(dp(10),dp(6),dp(10),dp(6));detail.setBackground(shape(0xff292b32,12));TextView detailLabel=text(tomorrowExpanded?"Згорнути графік":"Усі інтервали",14,TEXT,true);weighted(detail,detailLabel,0);TextView arrow=text(tomorrowExpanded?"⌃":"⌄",20,AMBER,true);arrow.setGravity(Gravity.CENTER);fixed(detail,arrow,26,30,6);detail.setContentDescription(tomorrowExpanded?"Згорнути графік на завтра":"Розгорнути графік на завтра");detail.setFocusable(true);detail.setOnClickListener(v->{tomorrowExpanded=!tomorrowExpanded;render();});add(card,detail,6);
  if(tomorrowExpanded)for(int i=0;i<48;){int j=i+1;while(j<48&&values[j]==values[i])j++;int status=values[i];LinearLayout line=row();line.setMinimumHeight(dp(40));line.setPadding(dp(10),dp(6),dp(10),dp(6));line.setBackground(shape(tint(status),10));fixed(line,new Glyph("dot",fg(color(status))),18,20,0);weighted(line,text(status==Schedule.ON?"Світло є":status==Schedule.OFF?"Світла немає":shortState(status),13,TEXT,true),5);TextView times=text(Schedule.time(i)+"–"+Schedule.time(j),13,DIM,false);times.setGravity(Gravity.END);line.addView(times,new LinearLayout.LayoutParams(-2,-2));add(card,line,5);i=j;}
  add(root,card,12);
 }
 private LinearLayout scheduleTotal(String label,int halves,int state){
  LinearLayout tile=column();tile.setPadding(dp(12),dp(10),dp(12),dp(10));tile.setBackground(shape(tint(state),13));
  add(tile,text(label,12,DIM,false),0);add(tile,text(hoursLabel(halves),19,color(state),true),4);return tile;
 }
 private String hoursLabel(int halves){int hours=halves/2;return halves==0?"0 год":(hours>0?hours+" год":"")+(halves%2==1?(hours>0?" ":"")+"30 хв":"");}
 private LinearLayout mini(String icon,String title,String subtitle,int state){LinearLayout l=row();l.setPadding(dp(10),dp(12),dp(10),dp(12));l.setMinimumHeight(dp(84));l.setBackground(shape(tint(state),18));fixed(l,new Glyph(icon,color(state)),29,29,0);LinearLayout t=column();add(t,text(title,17,TEXT,true),0);if(!subtitle.isEmpty())add(t,text(subtitle,13,DIM,false),4);weighted(l,t,8);return l;}
 private void meta(String kind,String value,int gap){LinearLayout r=row();fixed(r,new Glyph(kind,DIM),19,19,0);TextView t=text(value,12,DIM,false);weighted(r,t,9);add(root,r,gap);}
 private int tab=0; private long lastUsage=0;
 private void render(){
  if(prefs==null||isFinishing())return;reportCardKey="";reportSummary=null;int old=scroll==null?0:scroll.getScrollY();if(placesScroll!=null)placesOffset=placesScroll.getScrollX();placesScroll=null;
  scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);scroll.setBackgroundColor(surface(BG));root=column();final int side=Math.max(dp(20),(getResources().getDisplayMetrics().widthPixels-dp(720))/2);root.setPadding(side,dp(14),side,dp(26));scroll.addView(root,new FrameLayout.LayoutParams(-1,-2));FrameLayout page=new FrameLayout(this);LinearLayout shell=column();shell.setBackgroundColor(surface(BG));shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout nav=row();nav.setBackground(shape(PANEL,0));String[] tabs={"Головна","Статистика","Налаштування"};for(int k=0;k<3;k++){final int n=k;LinearLayout item=column();item.setGravity(Gravity.CENTER);item.setPadding(dp(4),dp(8),dp(4),dp(8));int ink=tab==k?AMBER:DIM;centerAdd(item,new Glyph(k==0?"home":k==1?"chart":"settings",ink),25,25,0);TextView title=text(tabs[k],12,ink,true);title.setGravity(Gravity.CENTER);centerAdd(item,title,-1,-2,3);item.setContentDescription(tabs[k]);item.setOnClickListener(v->{if(tab!=n){tab=n;scroll=null;render();}});weighted(nav,item,0);}shell.addView(nav,new LinearLayout.LayoutParams(-1,-2));page.addView(shell,new FrameLayout.LayoutParams(-1,-1));if(snowEnabled()){if(snowOverlay==null)snowOverlay=new Snow();if(snowOverlay.getParent() instanceof ViewGroup)((ViewGroup)snowOverlay.getParent()).removeView(snowOverlay);page.addView(snowOverlay,new FrameLayout.LayoutParams(-1,-1));}setContentView(page);
  shell.setOnApplyWindowInsetsListener((v,in)->{shell.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());return in.consumeSystemWindowInsets();});shell.requestApplyInsets();
  LinearLayout header=row();LinearLayout brand=row();ImageView bulb=new ImageView(this);bulb.setImageResource(R.drawable.ic_brand_bulb);bulb.setScaleType(ImageView.ScaleType.FIT_CENTER);TextView word=text("Ламп",26,TEXT,true);brand.addView(word,new LinearLayout.LayoutParams(-2,-2));fixed(brand,bulb,22,29,0);bulb.setTranslationY(dp(5));brand.addView(text("Світ",26,AMBER,true),new LinearLayout.LayoutParams(-2,-2));brand.setContentDescription("ЛампоСвіт");brand.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);weighted(header,brand,0);header.setMinimumHeight(dp(44));add(root,header,0);if(snowEnabled()){Garland garland=new Garland();root.addView(garland,new LinearLayout.LayoutParams(-1,dp(27)));}
  if(tab==1){statistics();scroll.post(()->{if(scroll!=null)scroll.scrollTo(0,old);});return;}if(tab==2){settingsPage();scroll.post(()->{if(scroll!=null)scroll.scrollTo(0,old);});return;}
  if(group.isEmpty()){
   LinearLayout empty=column();empty.setGravity(Gravity.CENTER);empty.setPadding(dp(20),dp(28),dp(20),dp(28));empty.setBackground(shape(PANEL,22));centerAdd(empty,new Glyph("pin",DIM),60,60,0);TextView title=text("Додати адресу\nабо підчергу",25,TEXT,true);title.setGravity(Gravity.CENTER);centerAdd(empty,title,-1,-2,18);TextView hint=text("Обери, для кого показувати графік",14,DIM,false);hint.setGravity(Gravity.CENTER);centerAdd(empty,hint,-1,-2,10);TextView plus=action("+  Додати",this::addLocation);plus.setTextColor(BG);plus.setBackground(shape(AMBER,15));centerAdd(empty,plus,-1,-2,22);LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,0,1);ep.topMargin=dp(20);root.addView(empty,ep);return;
  }
  JSONObject entry=addresses.optJSONObject(selected);
  if(addresses.length()>1)placeCarousel();
  else {LinearLayout addr=row();addr.setPadding(dp(12),dp(10),dp(12),dp(10));addr.setBackground(shape(PANEL,16));fixed(addr,new Glyph(entry==null?"pin":placeIcon(entry),entry==null?DIM:placeColor(entry)),28,30,0);LinearLayout at=column();String name=entry==null?regionName(region):placeName(entry);add(at,text(name,16,TEXT,true),0);add(at,text(entry==null?"Підчерга "+group.replace("GPV",""):placeDetail(entry),12,DIM,false),3);weighted(addr,at,9);Glyph sw=new Glyph(addresses.length()>1?"swap":"plus",DIM);sw.setBackground(shape(0xff34353b,11));fixed(addr,sw,38,38,6);addr.setContentDescription(name+", змінити адресу");addr.setOnClickListener(v->manageAddresses());if(entry!=null)addr.setOnLongClickListener(v->{placeActions(selected);return true;});add(root,addr,18);}
  if(entry!=null&&!entry.optBoolean("groupOnly",false)&&entry.optLong("addressChecked",0)>0&&System.currentTimeMillis()-entry.optLong("addressChecked",0)>30L*86400000){final int n=selected;TextView recheck=text("Давно не перевіряли підчергу · Перевірити ›",12,AMBER,true);recheck.setPadding(0,dp(8),0,dp(8));recheck.setOnClickListener(v->recheckAddress(n,entry));add(root,recheck,6);}
  if(entry!=null){final int n=selected;LinearLayout shortcuts=row();weighted(shortcuts,action("Сповіщення",()->notificationSettings(n)),0);weighted(shortcuts,action("Ще ›",()->placeActions(n)),8);add(root,shortcuts,8);}
  ZonedDateTime now=ZonedDateTime.now(Schedule.ZONE);int idx=now.getHour()*2+now.getMinute()/30;int[] a=new int[96];System.arraycopy(slots(now.toLocalDate()),0,a,0,48);System.arraycopy(slots(now.toLocalDate().plusDays(1)),0,a,48,48);String freshness=Reliability.freshness(data,region,fetched,System.currentTimeMillis());int state="current".equals(freshness)?a[idx]:Schedule.UNKNOWN;int from=idx,to=idx+1;while(from>0&&a[from-1]==state)from--;while(to<96&&a[to]==state)to++;
  String headline="suspended".equals(freshness)?"Графіки\nне діють":"stale".equals(freshness)?"Графік\nзастарілий":state==Schedule.ON?"Зараз світло є":state==Schedule.OFF?"Зараз немає\nсвітла":state==Schedule.MAYBE?"Можливе\nвідключення":"Графік\nнедоступний";
  LinearLayout hero=column();hero.setGravity(Gravity.CENTER);hero.setPadding(dp(14),dp(18),dp(14),dp(18));hero.setMinimumHeight(dp(172));hero.setBackground(state==Schedule.ON?gradient(0xff244c32,0xff13241c,22):state==Schedule.OFF?gradient(0xff54272b,0xff28191d,22):state==Schedule.MAYBE?gradient(0xff514126,0xff29241b,22):gradient(0xff30323a,0xff1d1f24,22));centerAdd(hero,new Glyph(state==Schedule.OFF?"off":state==Schedule.UNKNOWN?"info":"bulb",color(state)),62,62,0);TextView status=text(headline,30,TEXT,true);status.setGravity(Gravity.CENTER);centerAdd(hero,status,-1,-2,10);TextView qualifier=text("suspended".equals(freshness)?"За повідомленням оператора · регіон":"stale".equals(freshness)?"Збережені дані, не фактичний стан":"current".equals(freshness)?"За графіком оператора":"Немає підтверджених даних",11,DIM,false);qualifier.setGravity(Gravity.CENTER);centerAdd(hero,qualifier,-1,-2,6);if(fetched>0&&System.currentTimeMillis()-fetched<1800000&&(state==Schedule.ON||state==Schedule.OFF)&&to<96&&a[to]!=Schedule.UNKNOWN&&a[to]!=Schedule.MAYBE){long mins=Math.max(0,Duration.between(now,now.toLocalDate().atStartOfDay(Schedule.ZONE).plusMinutes(to*30L)).toMinutes());TextView countdown=text((a[to]==Schedule.ON?"До увімкнення: ":"До вимкнення: ")+(mins/60)+" год "+(mins%60)+" хв",19,color(state),true);countdown.setGravity(Gravity.CENTER);centerAdd(hero,countdown,-1,-2,9);}decorateHero(hero);
  if(state!=Schedule.UNKNOWN){LinearLayout pair=row();int next=to<96?a[to]:Schedule.UNKNOWN;int nextEnd=Math.min(96,to+1);while(nextEnd<96&&a[nextEnd]==next)nextEnd++;String limit=to<96&&next!=Schedule.UNKNOWN?"До "+until(to):"До кінця даних";weighted(pair,mini("clock",limit,range(from,to),state),0);weighted(pair,mini("zap",next==Schedule.UNKNOWN?"Далі невідомо":"Потім "+shortState(next).toLowerCase(java.util.Locale.ROOT),next==Schedule.UNKNOWN?"":range(to,nextEnd),next),9);for(int p=0;p<pair.getChildCount();p++){View v=pair.getChildAt(p);LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();lp.height=-1;v.setLayoutParams(lp);}pair.setGravity(Gravity.TOP);add(root,pair,10);
  }
  if(entry!=null)communityCard(entry);
  if(!"current".equals(freshness))add(root,text("suspended".equals(freshness)?"Планові інтервали нижче можуть не діяти.":"Збережений графік · перевір актуальність",13,AMBER,true),10);
  todaySchedule(now.toLocalDate(),Arrays.copyOf(a,48),idx);
  tomorrowSchedule(now.toLocalDate().plusDays(1),Arrays.copyOfRange(a,48,96),freshness);
  JSONObject f=fact();String updated=f==null?"":f.optString("update","");meta("cloud","Оператор оновив: "+(updated.isEmpty()?"невідомо":updated),14);meta("phone","Остання успішна перевірка: "+(fetched==0?"ще немає даних":Instant.ofEpochMilli(fetched).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM HH:mm"))),4);
  if(fetched>0&&((System.currentTimeMillis()-fetched)>1800000||providerOld(updated)))add(root,text("Дані можуть бути застарілими",12,AMBER,false),5);JSONObject st=data==null?null:data.optJSONObject("lastUpdateStatus");if(st!=null&&"error".equalsIgnoreCase(st.optString("status")))add(root,text("Джерело повідомляє про помилку оновлення",12,AMBER,false),5);if(!message.isEmpty())add(root,text(message,12,AMBER,false),5);JSONObject notice=data==null?null:data.optJSONObject("attention");if(notice!=null&&!notice.optString("text","").trim().isEmpty()){TextView warn=text("Повідомлення оператора ›",12,AMBER,true);warn.setPadding(0,dp(7),0,dp(7));warn.setOnClickListener(v->sheet("Повідомлення оператора",notice.optString("text"),l->{}));add(root,warn,4);}
  final ScrollView rendered=scroll;rendered.post(()->{if(scroll==rendered)rendered.scrollTo(0,old);});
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
 @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleShared(intent);}
 private void handleShared(Intent intent){Uri u=intent==null?null:intent.getData();if(u==null||!"https".equals(u.getScheme())||!"lampo-svit.pp.ua".equals(u.getHost()))return;List<String> p=u.getPathSegments();if(p.size()==2&&"share".equals(p.get(0))&&p.get(1).matches("[A-Za-z0-9_-]{43}")){setIntent(new Intent(this,MainActivity.class));readShare(p.get(1));return;}if(p.size()!=3||!"share".equals(p.get(0))||!Arrays.asList(REGION_IDS).contains(p.get(1))||!p.get(2).matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))return;String r=p.get(1),g=p.get(2);setIntent(new Intent(this,MainActivity.class));new AlertDialog.Builder(this).setTitle("Спільний графік").setMessage(regionName(r)+" · "+g.substring(3)+"\nДодати до своїх адрес?").setNegativeButton("Скасувати",null).setNeutralButton("Переглянути",(d,w)->previewShared(r,g)).setPositiveButton("Додати",(d,w)->{lookupRegion=r;tab=0;saveLocation(regionName(r)+" · "+g.substring(3),g,true,"","","",null);}).show();}
 private void readShare(String token){executor.execute(()->{try{JSONObject j=new JSONObject(download(LAMPO_API+"/shares/"+token,65536));JSONArray rows=j.getJSONArray("entries");if(rows.length()>10)throw new IOException();runOnUiThread(()->{if(isDestroyed())return;sheet("Спільні графіки","Переглянь або підтвердь додавання кожної адреси.",l->{for(int i=0;i<rows.length();i++){JSONObject item=rows.optJSONObject(i);if(item==null)continue;String r=item.optString("region"),g=item.optString("group");if(!Arrays.asList(REGION_IDS).contains(r)||!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))continue;String address=item.optString("address",regionName(r)+" · "+g.substring(3));LinearLayout box=panel();add(box,text(address,16,TEXT,true),0);add(box,text(regionName(r)+" · "+g.substring(3),13,DIM,false),4);add(box,sheetButton("Переглянути графік",false,()->previewShared(r,g)),6);add(box,sheetButton("Додати адресу",true,()->importShared(item)),6);add(l,box,8);}});});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Посилання недійсне або прострочене",Toast.LENGTH_LONG).show());}});}
 private void importShared(JSONObject item){String r=item.optString("region"),g=item.optString("group"),address=item.optString("address",regionName(r)+" · "+g.substring(3));new AlertDialog.Builder(this).setTitle("Додати адресу?").setMessage(address+" · "+g.substring(3)).setNegativeButton("Скасувати",null).setPositiveButton("Додати",(d,w)->{try{for(int i=0;i<addresses.length();i++){JSONObject p=addresses.optJSONObject(i);if(p!=null&&address.equals(p.optString("address"))&&r.equals(p.optString("region"))&&g.equals(p.optString("group"))){tab=0;selectAddress(i);return;}}addresses.put(new JSONObject().put("address",address).put("name",item.optString("name")).put("region",r).put("group",g).put("groupOnly",!item.has("address")));tab=0;revealPlace=true;selectAddress(addresses.length()-1);}catch(Exception ignored){}}).show();}
 private void previewShared(String r,String g){final Dialog[] ref=new Dialog[1];ref[0]=sheet("Спільний графік",regionName(r)+" · "+g.substring(3),l->{TextView result=text("Завантаження…",15,TEXT,false);add(l,result,12);executor.execute(()->{String out;try{JSONObject j=new JSONObject(download(LAMPO_API+"/"+r+".json",2*1024*1024));JSONObject days=j.getJSONObject("fact").getJSONObject("data");String key=String.valueOf(LocalDate.now(Schedule.ZONE).atStartOfDay(Schedule.ZONE).toEpochSecond());JSONObject hours=days.getJSONObject(key).getJSONObject(g);StringBuilder b=new StringBuilder("За графіком оператора\n");int[] values=new int[48];for(int i=0;i<48;i++)values[i]=Schedule.half(hours.optString(String.valueOf(i/2+1)),i%2);for(int i=0;i<48;){int end=i+1;while(end<48&&values[end]==values[i])end++;b.append(Schedule.time(i)).append("–").append(Schedule.time(end)).append("  ").append(Schedule.name(values[i])).append("\n");i=end;}out=b.toString();}catch(Exception e){out="Не вдалося отримати графік.";}final String value=out;runOnUiThread(()->{if(!isDestroyed())result.setText(value);});});add(l,sheetButton("Додати адресу",true,()->{ref[0].dismiss();lookupRegion=r;tab=0;saveLocation(regionName(r)+" · "+g.substring(3),g,true,"","","",null);}),8);});}
 private void historyPage(){sheet("Історія змін графіка","Локально зафіксовані оновлення · "+group.replace("GPV",""),l->{try{JSONArray log=new JSONArray(prefs.getString("changes_"+region,"[]"));int shown=0;for(int i=log.length()-1;i>=0&&shown<20;i--){JSONObject e=log.optJSONObject(i);if(e==null||!group.equals(e.optString("group")))continue;shown++;LinearLayout box=panel();add(box,text(e.optString("updated",e.optString("date")),16,TEXT,true),0);add(box,text(e.optString("diff"),13,DIM,false),5);add(l,box,8);}if(shown==0)add(l,text("Зафіксованих змін ще немає.",14,DIM,false),12);}catch(Exception ignored){}});}
 private void statistics(){add(root,text("Статистика",25,TEXT,true),18);if(group.isEmpty()){add(root,text("Спочатку додай адресу.",15,DIM,false),12);return;}add(root,text(regionName(region)+" · "+group.substring(3),15,DIM,false),6);for(int period:new int[]{1,7,30}){int on=0,off=0,unknown=0,maybe=0;try{JSONObject history=new JSONObject(prefs.getString("history_"+region,"{}"));for(int d=0;d<period;d++){LocalDate date=LocalDate.now(Schedule.ZONE).minusDays(d);JSONObject day=history.optJSONObject(date.toString()),hours=day==null?null:day.optJSONObject(group);int[] cells=d==0?slots(date):new int[48];if(d!=0&&hours!=null)for(int i=0;i<48;i++)cells[i]=Schedule.half(hours.optString(String.valueOf(i/2+1)),i%2);for(int cell:cells){if(cell==Schedule.ON)on++;else if(cell==Schedule.OFF)off++;else if(cell==Schedule.MAYBE)maybe++;else unknown++;}}}catch(Exception ignored){}LinearLayout box=panel();add(box,text(period==1?"Сьогодні":period+" днів",19,TEXT,true),0);add(box,text("Зі світлом: "+(on/2.0)+" год",16,GREEN,true),10);add(box,text("Без світла: "+(off/2.0)+" год",16,RED,true),5);add(box,text("Можливе: "+(maybe/2.0)+" год · Невідомо: "+(unknown/2.0)+" год",13,DIM,false),5);add(root,box,12);}add(root,text("За збереженими графіками, не фактичними вимірюваннями.",13,DIM,false),12);add(root,action("Історія змін графіка",this::historyPage),8);}
 private void settingsPage(){add(root,text("Налаштування",25,TEXT,true),18);add(root,action("З’єднання та економія",this::reliabilitySettings),10);add(root,action("Тема оформлення",this::themePicker),10);add(root,action("Колір акценту",this::accentPicker),8);add(root,action("Резервна копія",this::backupMenu),8);add(root,action("Віджети Android",()->sheet("Віджети","Затисни вільну ділянку робочого столу Android, обери Віджети → ЛампоСвіт.",l->{})),8);Toggle ongoing=alertSwitch("Постійний статус у сповіщеннях",prefs.getBoolean("ongoing",false));ongoing.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("ongoing",on).apply();if(on&&Build.VERSION.SDK_INT>=33&&!Alerts.allowed(this))requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},703);Alerts.configure(this,true);Alerts.scan(this);});add(root,ongoing,10);Toggle snow=alertSwitch("Зимове оформлення",prefs.getBoolean("snow",true));snow.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("snow",on).apply();render();});add(root,snow,12);add(root,action("Мої адреси",this::manageAddresses),10);add(root,action("Мої посилання",this::manageShares),8);add(root,action("Перевірити оновлення",this::checkUpdate),10);Toggle auto=alertSwitch("Автоматична перевірка оновлень",prefs.getBoolean("autoUpdates",true));auto.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("autoUpdates",on).apply());add(root,auto,8);Toggle consent=alertSwitch("Статистика використання",prefs.getBoolean("telemetry",true));consent.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("telemetry",on).putBoolean("telemetryNoticeSeen",true).apply();if(on)sendUsage();else withdrawUsage();});add(root,consent,12);add(root,text("Випадковий ідентифікатор установки та версія застосунку. Без адрес, координат та історії дій. Можна вимкнути будь-коли.",13,DIM,false),4);add(root,action("Про застосунок",this::about),10);add(root,action("Підтримка",()->openLink("https://lampo-svit.pp.ua/support")),8);}
 private void themePicker(){String[] values={"dark","light","amoled","system"},labels={"Темна","Світла","AMOLED","Системна"};int idx=Arrays.asList(values).indexOf(prefs.getString("theme","dark"));new AlertDialog.Builder(this).setTitle("Тема оформлення").setSingleChoiceItems(labels,Math.max(0,idx),(d,w)->{prefs.edit().putString("theme",values[w]).apply();d.dismiss();recreate();}).setNegativeButton("Скасувати",null).show();}
 private void accentPicker(){String[] names={"Жовтий","Помаранчевий","Блакитний","Зелений","Фіолетовий"};int[] colors={AMBER,0xffffa26d,0xff83b9ff,0xff70ef8e,0xffb5a1ff};new AlertDialog.Builder(this).setTitle("Колір акценту").setItems(names,(d,w)->{prefs.edit().putInt("accent",colors[w]).apply();render();}).show();}
 private static final int EXPORT_BACKUP=801,IMPORT_BACKUP=802;
 private void backupMenu(){sheet("Резервна копія","Файл може містити твої адреси. Зберігай його в безпечному місці.",l->{add(l,sheetButton("Експортувати",true,()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Lamposvit-backup.json"),EXPORT_BACKUP)),12);add(l,sheetButton("Імпортувати",false,()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE),IMPORT_BACKUP)),8);});}
 private JSONObject safeAddress(JSONObject a)throws JSONException{String r=a.getString("region"),g=a.getString("group");if(!Arrays.asList(REGION_IDS).contains(r)||!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?"))throw new JSONException("Invalid group");JSONObject b=new JSONObject().put("region",r).put("group",g);for(String k:new String[]{"address","name","city","street","house","icon"}){String v=a.optString(k,"");if(v.length()>250)throw new JSONException("Long text");b.put(k,v);}for(String k:new String[]{"groupOnly","notify","notifyBefore","notifyRestore","notifyChanges","notifyEmergency","quiet","pinned"})b.put(k,a.optBoolean(k,k.equals("notifyBefore")||k.equals("notifyChanges")||k.equals("notifyEmergency")));for(String k:new String[]{"notifyMinutes","restoreMinutes"})b.put(k,a.optInt(k,15)==30?30:15);JSONArray lp=a.optJSONArray("lookupPath");if(lp!=null&&lp.length()<=8&&lp.toString().length()<=2000)b.put("lookupPath",lp);b.put("addressChecked",Math.max(0,a.optLong("addressChecked",0)));b.put("iconColor",placeColor(a));b.put("quietStart",Math.max(0,Math.min(23,a.optInt("quietStart",22))));b.put("quietEnd",Math.max(0,Math.min(23,a.optInt("quietEnd",7))));return b;}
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
 private TextView reportSummary,reportOn,reportOff;
 private String reportCardKey="";
 private String reportKey(String r,String g){return r+"|"+g;}
 private String reportMessage(JSONObject j){
  if(j==null)return "Завантаження повідомлень…";
  if(j.optBoolean("failed"))return Reliability.describe(j.optString("reason"));
  if(!j.optBoolean("enough"))return "Менше 3 активних повідомлень. Голоси не є офіційними даними.";
  int scheduled=j.optInt("scheduledState");String msg=scheduled==Schedule.OFF?j.optInt("on")+" повідомили, що світло є попри графік.":scheduled==Schedule.ON?j.optInt("off")+" повідомили про відсутність світла попри графік.":"За повідомленнями користувачів.";
  long stamp=j.optLong("lastUpdated",0);if(stamp>0)msg+=" · "+Instant.ofEpochSecond(stamp).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));return msg;
 }
 private void updateReportCard(String key){
  if(!key.equals(reportCardKey)||reportSummary==null)return;JSONObject j=reportCache.get(key);boolean ok=j!=null&&!j.optBoolean("failed")&&j.optBoolean("enough");
  String own=j==null?"":j.optString("myState");reportOn.setText((own.equals("on")?"✓ ":"")+"Світло є"+(ok?" · "+j.optInt("on"):""));reportOff.setText((own.equals("off")?"✓ ":"")+"Світла немає"+(ok?" · "+j.optInt("off"):""));reportSummary.setText(reportMessage(j));boolean pending=reportPending.contains(key);reportOn.setEnabled(!pending);reportOff.setEnabled(!pending);reportOn.setAlpha(pending?.65f:1f);reportOff.setAlpha(pending?.65f:1f);
 }
 private void loadReports(String r,String g,String state,boolean force){
  String key=reportKey(r,g);long now=SystemClock.elapsedRealtime();if(reportPending.contains(key)||(!force&&now-reportChecked.getOrDefault(key,-120000L)<(Reliability.saver(this)||Reliability.dataSaver(this)?180000:60000)))return;
  reportPending.add(key);updateReportCard(key);String token=installation("reportId");
  reportsWorker.execute(()->{JSONObject result;try{result=apiPost("/reports",new JSONObject().put("region",r).put("group",g).put("token",token).put("state",state));}catch(Exception e){result=new JSONObject();try{result.put("failed",true).put("reason",Reliability.reason(e));}catch(Exception ignored){}}final JSONObject value=result;runOnUiThread(()->{if(isDestroyed())return;reportPending.remove(key);reportChecked.put(key,SystemClock.elapsedRealtime());if(reportCache.size()>100){reportCache.clear();reportChecked.clear();}reportCache.put(key,value);updateReportCard(key);if(!state.equals("read"))Toast.makeText(this,value.optBoolean("failed")?"Не вдалося надіслати повідомлення":state.equals("clear")?"Голос скасовано":"Повідомлення враховано",Toast.LENGTH_SHORT).show();});});
 }
 private void communityCard(JSONObject entry){
  String r=entry.optString("region"),g=entry.optString("group"),key=reportKey(r,g);reportCardKey=key;reportCardView=panel();LinearLayout head=row();weighted(head,text("Фактична наявність світла",16,TEXT,true),0);TextView detail=text("Деталі ›",12,AMBER,true);detail.setPadding(dp(8),dp(8),0,dp(8));detail.setOnClickListener(v->community(entry));head.addView(detail,new LinearLayout.LayoutParams(-2,-2));add(reportCardView,head,0);
  add(reportCardView,text("Повідомлення спільноти · підчерга "+g.replace("GPV",""),12,DIM,false),2);LinearLayout controls=row();reportOn=action("Світло є",()->loadReports(r,g,"on",true));reportOff=action("Світла немає",()->loadReports(r,g,"off",true));reportOn.setTextColor(fg(GREEN));reportOff.setTextColor(fg(RED));reportOn.setBackground(shape(tint(Schedule.ON),12));reportOff.setBackground(shape(tint(Schedule.OFF),12));weighted(controls,reportOn,0);weighted(controls,reportOff,8);add(reportCardView,controls,10);reportSummary=text("",12,DIM,false);add(reportCardView,reportSummary,8);add(reportCardView,action("Скасувати голос",()->loadReports(r,g,"clear",true)),4);add(root,reportCardView,12);
  if(SystemClock.elapsedRealtime()-reportChecked.getOrDefault(key,-120000L)>120000)reportCache.remove(key);updateReportCard(key);loadReports(r,g,"read",false);
 }
 private void community(JSONObject entry){String r=entry.optString("region"),g=entry.optString("group"),token=installation("reportId");sheet("Фактична наявність світла","Повідомлення спільноти · "+g.replace("GPV",""),l->{TextView result=text("Завантаження…",16,TEXT,true);add(l,result,12);java.util.function.Consumer<String> send=state->executor.execute(()->{try{JSONObject j=apiPost("/reports",new JSONObject().put("region",r).put("group",g).put("token",token).put("state",state));String value="Поки менше 3 повідомлень";if(j.optBoolean("enough")){int scheduled=j.optInt("scheduledState");value="Світло є: "+j.optInt("on")+" · Немає: "+j.optInt("off");if(scheduled==Schedule.OFF)value+="\nЗа графіком немає світла, але "+j.optInt("on")+" повідомили, що воно є.";else if(scheduled==Schedule.ON)value+="\nЗа графіком світло є, але "+j.optInt("off")+" повідомили про відсутність.";long stamp=j.optLong("lastUpdated",0);if(stamp>0)value+="\nОстаннє повідомлення: "+Instant.ofEpochSecond(stamp).atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));}final String display=value;runOnUiThread(()->{result.setText(display);String key=reportKey(r,g);reportCache.put(key,j);reportChecked.put(key,SystemClock.elapsedRealtime());updateReportCard(key);});}catch(Exception e){runOnUiThread(()->result.setText(Reliability.describe(Reliability.reason(e))));}});add(l,sheetButton("Світло є",true,()->send.accept("on")),12);add(l,sheetButton("Світла немає",false,()->send.accept("off")),8);add(l,sheetButton("Скасувати мій голос",false,()->send.accept("clear")),8);add(l,text("Повідомлення не змінюють офіційний графік. Не вказуй адресу.",13,DIM,false),8);send.accept("read");});}
 private boolean providerOld(String s){try{return Duration.between(LocalDateTime.parse(s,DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm")).atZone(Schedule.ZONE),ZonedDateTime.now(Schedule.ZONE)).toHours()>24;}catch(Exception e){return true;}}
 private static final String OE="https://raw.githubusercontent.com/yaroslav2901/OE_OUTAGE_DATA/main/data/";
 private static final String[][] OE_REGIONS={{"cherkasy-oe","Cherkasyoblenergo","Cherkasy"},{"chernihiv-oe","Chernihivoblenergo","Chernihivoblenergo"},{"kharkiv-oe","Kharkivoblenerho","Kharkiv"},{"khmelnytskyi-oe","Khmelnytskoblenerho","Khmelnytskoblenerho"},{"lviv-oe","Lvivoblenerho","Lviv"},{"poltava-oe","Poltavaoblenergo","Poltava"},{"prykarpattia-oe","Prykarpattiaoblenerho","Ivano-Frankivsk"},{"rivne-oe","Rivneoblenergo","Rivne"},{"ternopil-oe","Ternopiloblenerho","Ternopil"},{"zakarpattia-oe","Zakarpattiaoblenerho","Uzhhorod"},{"zaporizhzhia-oe","Zaporizhzhiaoblenergo","Zaporizhzhia"},{"zhytomyr-oe","Zhytomyroblenergo","Zhytomyr"}};
 private String[] mirrorInfo(String id){
  if(Arrays.asList("kyiv-region","kyiv","odesa","dnipro").contains(id))return new String[]{MIRROR+id+".json",id,"ДТЕК · outage-data-ua"};
  for(String[] row:OE_REGIONS)if(row[0].equals(id))return new String[]{OE+row[1]+".json",row[2],"Обленерго · OE_OUTAGE_DATA"};
  if(id.equals("vinnytsia-oe"))return new String[]{"https://raw.githubusercontent.com/vn-progr/gpv-voe-vinnytsia/main/data/Vinnytsiaoblenerho.json","vinnytsia","Вінницяобленерго · gpv-voe-vinnytsia"};
  if(id.equals("chernivtsi-oe"))return new String[]{"https://raw.githubusercontent.com/ABovsh/svitlyachok-data/main/data/chernivtsi.json","chernivtsi","Чернівціобленерго · svitlyachok-data"};
  if(id.equals("cek"))return new String[]{"https://raw.githubusercontent.com/szheliab/DNIPRO_CEK_PARSER/main/out/cek.json","dnipro","ЦЕК · DNIPRO_CEK_PARSER"};
  return null;
 }
 private JSONObject chernivtsiData(JSONObject raw)throws JSONException{
  if(!"chernivtsi".equals(raw.optString("region")))throw new JSONException("Wrong region");
  JSONObject days=new JSONObject(),published=raw.getJSONObject("days");
  for(String date:keys(published)){LocalDate day=LocalDate.parse(date);JSONObject groups=published.getJSONObject(date),out=new JSONObject();
   for(String groupId:keys(groups)){if(!groupId.matches("(?:[1-9]|1[012])"))continue;String slots=groups.getString(groupId);if(!slots.matches("[013]{48}"))continue;JSONObject hours=new JSONObject();
    for(int h=0;h<24;h++){String pair="s"+chernivtsiHalf(slots.charAt(h*2))+chernivtsiHalf(slots.charAt(h*2+1));hours.put(String.valueOf(h+1),pair);}out.put("GPV"+groupId,hours);
   }if(out.length()>0)days.put(String.valueOf(day.atStartOfDay(Schedule.ZONE).toEpochSecond()),out);
  }
  String stamp=OffsetDateTime.parse(raw.getString("updated")).atZoneSameInstant(Schedule.ZONE).format(DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm"));
  return new JSONObject().put("regionId","chernivtsi").put("fact",new JSONObject().put("data",days).put("update",stamp));
 }
 private int chernivtsiHalf(char c){return c=='1'?Schedule.ON:c=='0'?Schedule.OFF:c=='3'?Schedule.MAYBE:Schedule.UNKNOWN;}
 private boolean usable(JSONObject j,String id){JSONObject f=j.optJSONObject("fact");return id.equals(j.optString("regionId"))&&f!=null&&f.optJSONObject("data")!=null&&f.optJSONObject("data").length()>0;}
 private long stamp(JSONObject j){try{JSONObject f=j.optJSONObject("fact");return LocalDateTime.parse(f.optString("update",f.optString("updateFact")),DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm")).atZone(Schedule.ZONE).toInstant().toEpochMilli();}catch(Exception e){return 0;}}
 private boolean today(JSONObject j){try{JSONObject days=j.getJSONObject("fact").getJSONObject("data");for(String k:keys(days))if(Schedule.day(k).equals(LocalDate.now(Schedule.ZONE)))return true;}catch(Exception ignored){}return false;}
 private JSONObject compact(JSONObject j)throws JSONException{JSONObject f=j.getJSONObject("fact");return new JSONObject().put("regionId",j.getString("regionId")).put("fact",new JSONObject().put("update",f.optString("update",f.optString("updateFact"))).put("data",f.getJSONObject("data"))).put("attention",j.opt("attention")).put("lastUpdateStatus",j.opt("lastUpdateStatus")).put("source",j.optString("source")).put("sourceKind",j.optString("sourceKind")).put("scheduleSuspended",Reliability.suspended(j)).put("revision",j.optString("revision"));}
 private final BroadcastReceiver cacheEvents=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){String id=i.getStringExtra("region");if(id!=null&&id.equals(region)&&!busy){loadCache(id);if(tab==0)render();}}};
 private android.net.ConnectivityManager.NetworkCallback networkCallback;
 private boolean watchingNetwork=false,offlineSeen=false;private long lastReconnect=0;
 private final Runnable networkRefresh=()->{if(!isDestroyed()&&!isFinishing()&&watchingNetwork&&Reliability.online(this)){long now=SystemClock.elapsedRealtime();if(now-lastReconnect<30000&&lastReconnect>0){handler.postDelayed(networkRefreshSafe(),30000-(now-lastReconnect));return;}lastReconnect=now;lastAttempt=0;offlineSeen=false;refresh(false,false);Alerts.configure(this,true);}};
 private Runnable networkRefreshSafe(){return networkRefresh;}
 private void watchNetwork(){if(watchingNetwork)return;try{if(Build.VERSION.SDK_INT>=33)registerReceiver(cacheEvents,new IntentFilter(Reliability.ACTION),Context.RECEIVER_NOT_EXPORTED);else registerReceiver(cacheEvents,new IntentFilter(Reliability.ACTION));watchingNetwork=true;offlineSeen=!Reliability.online(this);android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);if(cm!=null){networkCallback=new android.net.ConnectivityManager.NetworkCallback(){@Override public void onLost(android.net.Network n){handler.post(()->{if(watchingNetwork)offlineSeen=true;});}@Override public void onAvailable(android.net.Network n){handler.post(()->{if(watchingNetwork&&offlineSeen){handler.removeCallbacks(networkRefresh);handler.postDelayed(networkRefresh,2500);}});}};cm.registerDefaultNetworkCallback(networkCallback);}}catch(Exception ignored){}}
 private void stopNetwork(){handler.removeCallbacks(networkRefresh);if(watchingNetwork){try{unregisterReceiver(cacheEvents);}catch(Exception ignored){}watchingNetwork=false;}if(networkCallback!=null){try{getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(networkCallback);}catch(Exception ignored){}networkCallback=null;}}
 private void refresh(boolean manual,boolean direct){
  if(group.isEmpty()||busy||System.currentTimeMillis()-lastAttempt<(manual?15000:Reliability.poll(this)))return;
  if(!Reliability.online(this)){offlineSeen=true;lastAttempt=System.currentTimeMillis();message="Немає інтернету. Збережений графік може бути застарілим.";Reliability.diagnostic(this,"network");if(tab==0)render();return;}
  busy=true;lastAttempt=System.currentTimeMillis();message="";final String id=region;final JSONObject previous=data;
  executor.execute(()->{JSONObject result=null;String origin="",failure="",diagnostic="ok";long verified=0;
   try{Reliability.Result remote=Reliability.fetch(this,id);JSONObject j=remote.data;boolean correct=regionIndex(id)>=4||"dtek-mirror".equals(j.optString("sourceKind"));if(correct&&(previous==null||!today(previous)||stamp(j)>=stamp(previous))){Alerts.accept(this,id,j,remote.checked,remote.etag);result=compact(j);verified=remote.checked;origin=j.optString("source","Lampo API");if(!"current".equals(Reliability.freshness(j,id,verified,System.currentTimeMillis()))&&!Reliability.suspended(j))diagnostic="invalid";}else diagnostic="invalid";
   }catch(Exception e){diagnostic=Reliability.reason(e);}
   // Only the established same-operator mirror is allowed as fallback; never guess another region.
   if((result==null||(!"current".equals(Reliability.freshness(result,id,verified,System.currentTimeMillis()))&&!Reliability.suspended(result)))&&!(Reliability.dataSaver(this)&&Reliability.metered(this))){
    String[] mirror=mirrorInfo(id);
    if(mirror!=null)try{JSONObject j=new JSONObject(download(mirror[0],2*1024*1024));if("chernivtsi".equals(mirror[1]))j=chernivtsiData(j);if(!usable(j,mirror[1])||!today(j)||stamp(j)<=0||stamp(j)>System.currentTimeMillis()+300000)throw new JSONException("Invalid mirror");JSONObject st=j.optJSONObject("lastUpdateStatus");if(st!=null&&(!st.optBoolean("ok",true)||"error".equalsIgnoreCase(st.optString("status"))))throw new JSONException("Failed mirror");if(previous!=null&&today(previous)&&stamp(j)<stamp(previous))throw new JSONException("Older mirror");if(result!=null&&stamp(j)<stamp(result))throw new JSONException("Older mirror");j.put("regionId",id);validateMirror(j,id);result=compact(j);verified=System.currentTimeMillis();origin=mirror[2];}catch(Exception ignored){}
   }
   if(result==null)failure="Не вдалося перевірити графік. Показуємо збережені дані.";else if(!"current".equals(Reliability.freshness(result,id,verified,System.currentTimeMillis()))&&!Reliability.suspended(result))failure="Дані джерела не підтверджені як актуальні.";
   if(result!=null&&"current".equals(Reliability.freshness(result,id,verified,System.currentTimeMillis())))HistoryStore.record(this,id,result);Reliability.diagnostic(this,diagnostic);final JSONObject r=result;final String o=origin,m=failure;final long at=verified;
   runOnUiThread(()->{if(isDestroyed())return;busy=false;if(r!=null){storeCache(id,r,o,at);ScheduleWidget.refresh(this);}if(region.equals(id)){message=m;if(tab==0)render();}else{lastAttempt=0;refresh(false,false);}});
  });
 }
 private void validateMirror(JSONObject j,String id)throws JSONException{
  JSONObject days=j.getJSONObject("fact").getJSONObject("data");for(String date:keys(days)){try{LocalDate d=Schedule.day(date);if(d.isBefore(LocalDate.now(Schedule.ZONE).minusDays(1))||d.isAfter(LocalDate.now(Schedule.ZONE).plusDays(1))){days.remove(date);continue;}}catch(Exception e){days.remove(date);continue;}JSONObject groups=days.optJSONObject(date);if(groups==null){days.remove(date);continue;}for(String g:keys(groups)){if(!g.matches("GPV[0-9]{1,4}(?:\\.[0-9]{1,2})?")||("kyiv".equals(id)&&!g.matches("GPV(?:[1-9]|[1-5][0-9]|60)\\.1"))||("dnipro".equals(id)&&!g.matches("GPV(?:[1-9]|1[0-8])\\.1"))){groups.remove(g);continue;}JSONObject hrs=groups.optJSONObject(g);if(hrs==null){groups.remove(g);continue;}JSONObject normalized=new JSONObject();boolean known=false;for(int h=1;h<=24;h++){String k=String.valueOf(h),v=hrs.optString(k);int a=Schedule.half(v,0),b=Schedule.half(v,1);if(a!=Schedule.UNKNOWN||b!=Schedule.UNKNOWN)known=true;normalized.put(k,"s"+a+b);}if(known)groups.put(g,normalized);else groups.remove(g);}if(groups.length()==0)days.remove(date);}if(!today(j))throw new JSONException("Missing validated schedule");
 }
 private JSONObject directData(String html)throws Exception{java.util.regex.Matcher m=java.util.regex.Pattern.compile("DisconSchedule\\.fact\\s*=\\s*").matcher(html);while(m.find()){int start=m.end();if(start<html.length()&&html.charAt(start)=='{'){try{JSONObject f=(JSONObject)new JSONTokener(html.substring(start)).nextValue();return new JSONObject().put("regionId","kyiv-region").put("fact",f);}catch(Exception ignored){}}}throw new IOException("Графік відсутній у HTML");}
 private String download(String endpoint,int max)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();if(endpoint.startsWith(LAMPO_API+"/")){ApiAuth.apply(this,c);}c.setConnectTimeout(7000);c.setReadTimeout(9000);c.setRequestProperty("Accept-Encoding","gzip");c.setRequestProperty("Accept",endpoint.equals(SITE)?"text/html":"application/json");c.setRequestProperty("User-Agent","Lampo-Android/0.5");try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream raw=c.getInputStream();InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("Response too large");out.write(b,0,n);}return out.toString(StandardCharsets.UTF_8.name());}}finally{c.disconnect();}}
}
