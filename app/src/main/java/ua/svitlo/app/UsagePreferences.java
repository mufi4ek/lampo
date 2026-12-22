package ua.svitlo.app;
import android.content.SharedPreferences;
import java.util.*;
final class UsagePreferences {
 private UsagePreferences() {}
 static String installation(SharedPreferences prefs,String key){String value=prefs.getString(key,"");if(!value.matches("[a-f0-9]{32}")){value=UUID.randomUUID().toString().replace("-","");prefs.edit().putString(key,value).apply();}return value;}
 static boolean usageEnabled(SharedPreferences prefs){return prefs.getBoolean("telemetryNoticeSeen",false)&&prefs.getBoolean("telemetry",true);}
}
