package ua.svitlo.app;
import com.google.firebase.messaging.*;
import java.util.*;
import org.json.JSONObject;
public final class PushMessagingService extends FirebaseMessagingService {
 @Override public void onNewToken(String token){PushSync.prefs(this).edit().remove("updated").apply();PushSync.schedule(this,true);}
 @Override public void onMessageReceived(RemoteMessage message){
  Map<String,String> m=message.getData();
  if("revision".equals(m.get("kind"))){if(!Reliability.saver(this)&&Alerts.regions(this).contains(m.get("region")))Reliability.syncSoon(this);return;}
  if(!Alerts.allowed(this))return;String region=m.get("region"),group=m.get("group"),kind=m.get("kind"),event=m.get("event"),title=m.get("title"),body=m.get("body");
  if(region==null||group==null||kind==null||event==null||title==null||body==null||event.length()>80||title.length()>160||body.length()>1800)return;
  String setting;boolean defaultEnabled=true;
  switch(kind){case "before":setting="notifyBefore";break;case "restore":setting="notifyRestore";defaultEnabled=false;break;case "change":setting="notifyChanges";break;case "emergency":setting="notifyEmergency";break;default:return;}
  for(JSONObject p:Alerts.active(this)){
   if(Alerts.quiet(p)||!region.equals(p.optString("region"))||!group.equals(p.optString("group"))||!p.optBoolean(setting,defaultEnabled))continue;
   if(kind.equals("before")||kind.equals("restore")){if(Reliability.suspended(Alerts.read(this,region)))continue;try{long remaining=Long.parseLong(event)-System.currentTimeMillis();int lead=p.optInt(kind.equals("restore")?"restoreMinutes":"notifyMinutes",15);if(remaining<=0||remaining>lead*60000L+5000)continue;}catch(NumberFormatException e){continue;}}
   String id=Alerts.key(p);
   if(Alerts.once(this,id+"|"+kind+"|"+event))Alerts.post(this,id+kind,title,Alerts.label(p)+" · "+body);
  }
 }
}
