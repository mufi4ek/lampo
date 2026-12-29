package ua.svitlo.app;
import com.google.firebase.messaging.*;
import java.util.*;
import org.json.JSONObject;
public final class PushMessagingService extends FirebaseMessagingService {
 @Override public void onNewToken(String token){PushSync.prefs(this).edit().remove("updated").apply();PushSync.schedule(this,true);}
 @Override public void onMessageReceived(RemoteMessage message){
  Map<String,String> m=message.getData();
  if("revision".equals(m.get("kind"))){if(!Reliability.saver(this)&&Alerts.settings(this).getBoolean("fastRevision",true)&&Alerts.regions(this).contains(m.get("region")))Reliability.syncSoon(this);return;}
  if(!Alerts.allowed(this))return;
  String region=m.get("region"),group=m.get("group"),kind=m.get("kind"),event=m.get("event"),title=m.get("title"),body=m.get("body");
  if(kind==null||event==null||title==null||body==null||event.length()>100||title.length()>160||body.length()>1800)return;
  if("test".equals(kind)){android.content.SharedPreferences p=PushSync.prefs(this);if(event.equals(p.getString("testNonce",""))&&System.currentTimeMillis()-p.getLong("testAt",0)<120000){p.edit().putLong("testReceived",System.currentTimeMillis()).apply();Alerts.sendOnce(this,"diagnostic|test","test|"+event,"Тест Firebase отримано","Серверне сповіщення доставлено до застосунку.");}return;}
  if(region==null||group==null)return;
  String setting;boolean defaultEnabled=true;
  switch(kind){case "before":setting="notifyBefore";break;case "restore":setting="notifyRestore";defaultEnabled=false;break;case "change":setting="notifyChanges";break;case "emergency":setting="notifyEmergency";break;case "cancel":setting="notifyCancel";break;case "tomorrow":setting="notifyTomorrow";break;case "charge":setting="notifyCharge";break;default:return;}
  for(JSONObject p:Alerts.active(this)){
   if(Alerts.quiet(p)||!region.equals(p.optString("region"))||!group.equals(p.optString("group"))||!p.optBoolean(setting,defaultEnabled))continue;
   boolean cancellation="change".equals(kind)&&"Відключення скасовано".equals(title);if(cancellation&&!p.optBoolean("notifyCancel",true))continue;
   String id=Alerts.key(p);
   if(kind.equals("before")||kind.equals("restore")||kind.equals("charge")){
    if(Reliability.suspended(AddressSchedules.read(this,region).data))continue;
    try{String[] pieces=event.split(":");long at=Long.parseLong(pieces[0]);long remaining=at-System.currentTimeMillis();
     int[] leads=kind.equals("charge")?new int[]{ReminderRules.clamp(p.optInt("chargeLead",60),60)}:Alerts.leads(p,kind.equals("restore"));
     int due=ReminderRules.due(leads,remaining);if(due<=0)continue;
     if(pieces.length>=2&&Integer.parseInt(pieces[1])!=due)continue;
     if(kind.equals("charge")&&(pieces.length!=3||Integer.parseInt(pieces[2])<Math.max(30,Math.min(720,p.optInt("chargeDuration",180)))))continue;
     Alerts.reminder(this,p,kind,at,due);
    }catch(NumberFormatException ignored){}continue;
   }
   Alerts.sendOnce(this,id+"|"+(cancellation?"cancel":kind),id+"|"+kind+"|"+event,title,Alerts.notificationLabel(p)+"\n"+body);
  }
 }
}
