package ua.svitlo.app;

import java.util.*;
import org.json.JSONObject;

final class ReportFormatter {
 private ReportFormatter() {}
 static String ownState201(JSONObject j){if(j==null||j.optBoolean("failed"))return "";String state=j.optString("myState");return "on".equals(state)||"off".equals(state)?state:"";}
 static String ownLabel201(String state){return "on".equals(state)?"Твій голос: є світло":"Твій голос: немає світла";}
 static String voteCount201(JSONObject j,String key){
  if(j==null||j.optBoolean("failed")||!j.has(key)||j.isNull(key)||j.optInt(key,-1)<0)return "—";
  int n=j.optInt(key),last=n%10,lastTwo=n%100;
  return n+" "+(lastTwo>=11&&lastTwo<=14?"голосів":last==1?"голос":last>=2&&last<=4?"голоси":"голосів");
 }
 static String summary201(JSONObject j,boolean pending,boolean stale){
  if(pending)return "Оновлюємо голоси…";
  if(j==null)return "Перевіряємо голоси…";
  if(j.optBoolean("failed"))return "Не вдалося оновити голоси";
  String result=!j.optBoolean("enough")?"Потрібно щонайменше 3 активні голоси":"За повідомленнями спільноти"+trustLabel(j);
  return result+(stale?" · Не оновлено":"");
 }

 static String voteTitle8(String label,JSONObject j,String key){return label+"  \uFFFC "+(j!=null&&!j.optBoolean("failed")&&j.has(key)&&!j.isNull(key)&&j.optInt(key,-1)>=0?String.valueOf(j.optInt(key)):"—");}
 static String reportKey(String r,String g){return r+"|"+g;}
 static String compactReport(JSONObject j){if(j==null)return "Перевіряємо голоси…";if(j.optBoolean("failed"))return "Не вдалося оновити голоси";String mine=j.optString("myState");if(!j.optBoolean("enough"))return mine.isEmpty()?"Поки менше 3 повідомлень":"Твій голос: "+("on".equals(mine)?"є світло":"немає світла");return (mine.isEmpty()?"Повідомлення спільноти":"Твій голос: "+("on".equals(mine)?"є":"немає"))+" · "+j.optInt("on")+" є / "+j.optInt("off")+" немає";}
 static String trustLabel(JSONObject j){if(j==null||j.optBoolean("failed"))return "";String trust=j.optString("trust","");String label=trust.equals("high")?"висока":trust.equals("medium")?"середня":trust.equals("low")?"низька":"недостатньо даних";return " · Довіра: "+label;}
}
