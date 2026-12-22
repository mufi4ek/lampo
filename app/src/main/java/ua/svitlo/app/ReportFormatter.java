package ua.svitlo.app;

import java.util.*;
import org.json.JSONObject;

final class ReportFormatter {
 private ReportFormatter() {}
 static String voteTitle8(String label,JSONObject j,String key){return label+"  \uFFFC "+(j!=null&&!j.optBoolean("failed")&&j.has(key)&&!j.isNull(key)&&j.optInt(key,-1)>=0?String.valueOf(j.optInt(key)):"—");}
 static String reportKey(String r,String g){return r+"|"+g;}
 static String compactReport(JSONObject j){if(j==null)return "Перевіряємо голоси…";if(j.optBoolean("failed"))return "Не вдалося оновити голоси";String mine=j.optString("myState");if(!j.optBoolean("enough"))return mine.isEmpty()?"Поки менше 3 повідомлень":"Твій голос: "+("on".equals(mine)?"є світло":"немає світла");return (mine.isEmpty()?"Повідомлення спільноти":"Твій голос: "+("on".equals(mine)?"є":"немає"))+" · "+j.optInt("on")+" є / "+j.optInt("off")+" немає";}
 static String trustLabel(JSONObject j){if(j==null||j.optBoolean("failed"))return "";String trust=j.optString("trust","");String label=trust.equals("high")?"висока":trust.equals("medium")?"середня":trust.equals("low")?"низька":"недостатньо даних";return " · Довіра: "+label;}
}
