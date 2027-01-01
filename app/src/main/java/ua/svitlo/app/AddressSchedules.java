package ua.svitlo.app;

import android.content.*;
import org.json.*;
import java.util.concurrent.*;
import java.util.*;

/** Shared cache selection and bounded foreground refresh for all saved regions. */
final class AddressSchedules {
 static final class Snapshot {
  final JSONObject data;final long checked;final String etag;
  Snapshot(JSONObject data,long checked,String etag){this.data=data;this.checked=checked;this.etag=etag;}
 }
 // getAll returns a snapshot of one preference file, so body, timestamp and ETag
 // cannot be mixed across two concurrent edits.
 private static Snapshot snapshot(SharedPreferences prefs,String region,String checkedKey,boolean conditional){
  Map<String,?> values=prefs.getAll();
  Object raw=values.get("data_"+region),time=values.get(checkedKey+region),tag=values.get("etag_"+region);
  try{
   JSONObject data=new JSONObject(raw instanceof String?(String)raw:"{}");
   if(!ScheduleData.usable(data,region)||!OperationalOrder208.validMetadata(data,System.currentTimeMillis())||Alerts.publication(data)<=0||Alerts.publication(data)>System.currentTimeMillis()+300000)return new Snapshot(new JSONObject(),0,"");
   long checked=time instanceof Long?(Long)time:0;
   if(checked<0||checked>System.currentTimeMillis()+300000)checked=0;
   return new Snapshot(data,checked,conditional&&tag instanceof String?(String)tag:"");
  }catch(Exception e){return new Snapshot(new JSONObject(),0,"");}
 }
 static Snapshot background(Context c,String region){return snapshot(Alerts.cache(c),region,"checked_",true);}
 static Snapshot read(Context c,String region){
  Snapshot local=snapshot(Alerts.settings(c),region,"fetched_",false),bg=background(c,region);
  return OperationalOrder208.prefer(bg.data,bg.checked,local.data,local.checked,System.currentTimeMillis())?bg:local;
 }
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private final Map<String,Long> attempts=new HashMap<>();private volatile boolean running=false;
 void refresh(Context c,JSONArray places,String selected,boolean manual,Runnable done){
  if(running||worker.isShutdown()||!Reliability.validatedInternet127(c))return;
  Set<String> regions=new LinkedHashSet<>();
  for(int i=0;i<places.length();i++){JSONObject p=places.optJSONObject(i);if(p!=null){String r=p.optString("region");if(!r.equals(selected)&&Arrays.asList(RegionCatalog.REGION_IDS).contains(r))regions.add(r);}}
  long now=System.currentTimeMillis();List<String> pending=new ArrayList<>();
  for(String r:regions){long last=attempts.getOrDefault(r,0L);if(RefreshPolicy132.due(last,now,manual?15000:Reliability.poll(c))){pending.add(r);attempts.put(r,now);}}
  if(pending.isEmpty())return;running=true;Context app=c.getApplicationContext();
  try{worker.execute(()->{try{for(String r:pending){if(Thread.currentThread().isInterrupted())break;
   try{Reliability.Result result=Reliability.fetch(app,r);Snapshot best=read(app,r);if((RegionCatalog.regionIndex(r)>=4||"dtek-mirror".equals(result.data.optString("sourceKind")))&&OperationalOrder208.prefer(result.data,result.checked,best.data,best.checked,System.currentTimeMillis()))Alerts.accept(app,r,result.data,result.checked,result.etag);}
   catch(Exception ignored){}
  }}finally{running=false;if(!worker.isShutdown())done.run();}});}catch(RejectedExecutionException e){running=false;}
 }
 void close(){worker.shutdownNow();}
}
