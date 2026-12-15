package ua.svitlo.app;

import android.content.*;
import org.json.*;
import java.util.concurrent.*;
import java.util.*;

/** Shared cache selection and bounded foreground refresh for all saved regions. */
final class AddressSchedules {
 static final class Snapshot {
  final JSONObject data;final long checked;
  Snapshot(JSONObject data,long checked){this.data=data;this.checked=checked;}
 }
 static Snapshot read(Context c,String region){
  SharedPreferences p=Alerts.settings(c);JSONObject local=null;
  try{local=new JSONObject(p.getString("data_"+region,"{}"));}catch(Exception ignored){}
  long checked=p.getLong("fetched_"+region,0);JSONObject bg=Alerts.read(c,region);long b=Alerts.cache(c).getLong("checked_"+region,0);
  if(Alerts.publication(bg)>0&&(Alerts.publication(bg)>Alerts.publication(local)||(Alerts.publication(bg)==Alerts.publication(local)&&b>=checked)))return new Snapshot(bg,b);
  return new Snapshot(local,checked);
 }
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final Map<String,Long> attempts=new HashMap<>();private volatile boolean running=false;
 void refresh(Context c,JSONArray places,String selected,boolean manual,Runnable done){
  if(running||worker.isShutdown()||!Reliability.validatedInternet127(c))return;
  Set<String> regions=new LinkedHashSet<>();
  for(int i=0;i<places.length();i++){JSONObject p=places.optJSONObject(i);if(p!=null){String r=p.optString("region");if(!r.equals(selected)&&Arrays.asList(RegionCatalog.REGION_IDS).contains(r))regions.add(r);}}
  long now=System.currentTimeMillis();List<String> pending=new ArrayList<>();
  for(String r:regions){long last=attempts.getOrDefault(r,0L);if(now-last>=(manual?15000:Reliability.poll(c))){pending.add(r);attempts.put(r,now);}}
  if(pending.isEmpty())return;running=true;Context app=c.getApplicationContext();
  worker.execute(()->{try{for(String r:pending){if(Thread.currentThread().isInterrupted())break;
   try{Reliability.Result result=Reliability.fetch(app,r);if((RegionCatalog.regionIndex(r)>=4||"dtek-mirror".equals(result.data.optString("sourceKind")))&&Alerts.publication(result.data)>=Alerts.publication(read(app,r).data))Alerts.accept(app,r,result.data,result.checked,result.etag);}
   catch(Exception ignored){}
  }}finally{running=false;done.run();}});
 }
 void close(){worker.shutdownNow();}
}
