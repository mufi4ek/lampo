package ua.svitlo.app;

import java.util.*;
import org.json.JSONObject;

final class NotificationFormatter {
 private NotificationFormatter() {}
 static String timeRule150(int minute){return String.format(Locale.ROOT,"%02d:%02d",minute/60,minute%60);}
 static String notificationSummary(JSONObject p){List<String> parts=new ArrayList<>();if(p.optBoolean("notifyBefore",true))parts.add("вимкнення "+leadText(Alerts.leads(p,false)));if(p.optBoolean("notifyRestore",false))parts.add("увімкнення "+leadText(Alerts.leads(p,true)));return parts.isEmpty()?"Увімкнено":"Увімкнено · "+String.join(" · ",parts);}
 static String leadText(int[] values){StringBuilder b=new StringBuilder();for(int v:values){if(b.length()>0)b.append(", ");b.append(v);}return b+" хв";}
}
