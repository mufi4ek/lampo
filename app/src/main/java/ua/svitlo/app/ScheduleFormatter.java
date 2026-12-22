package ua.svitlo.app;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.json.JSONObject;

final class ScheduleFormatter {
 private ScheduleFormatter() {}
 static String duration125(long minutes){return minutes>=60?minutes/60+" год "+minutes%60+" хв":minutes+" хв";}
 static String hoursLabel(int halves){int hours=halves/2;return halves==0?"0 год":(hours>0?hours+" год":"")+(halves%2==1?(hours>0?" ":"")+"30 хв":"");}
 static String shortState(int s){return s==Schedule.ON?"Є":s==Schedule.OFF?"Немає":s==Schedule.MAYBE?"Можливо":"Невідомо";}
 static String range(int start,int end){if(start>=48)return Schedule.time(start-48)+"–"+Schedule.time(end-48)+" (завтра)";return Schedule.time(start)+"–"+(end<=48?Schedule.time(end):Schedule.time(end-48)+" (завтра)");}
 static String until(int end){return end==48?"00:00":Schedule.time(end%48)+(end>48?" завтра":"");}
}
