package ua.svitlo.app;
import android.content.*;
import org.json.*;
final class NotificationLog {
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("lampo_notification_history",Context.MODE_PRIVATE);}
 static synchronized JSONArray read(Context c){try{return new JSONArray(prefs(c).getString("items","[]"));}catch(Exception e){return new JSONArray();}}
 static synchronized void add(Context c,String category,String title,String body){try{JSONArray a=read(c);a.put(new JSONObject().put("time",System.currentTimeMillis()).put("category",category).put("title",title).put("body",body));while(a.length()>150||a.toString().length()>196608)a.remove(0);prefs(c).edit().putString("items",a.toString()).apply();}catch(Exception ignored){}}
 static synchronized void clear(Context c){prefs(c).edit().remove("items").apply();}
 private NotificationLog(){}
}
