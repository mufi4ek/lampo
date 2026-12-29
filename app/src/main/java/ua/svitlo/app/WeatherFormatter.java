package ua.svitlo.app;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.json.JSONObject;

final class WeatherFormatter {
 private WeatherFormatter() {}
 static String symbol150(String s){return s.contains("thunder")?"ϟ":s.contains("sleet")?"☂":s.contains("snow")?"❄":s.contains("rain")?"☂":s.contains("clearsky")?(s.contains("_night")?"☾":"☀"):s.contains("partlycloudy")||s.contains("fair")?"⛅":"☁";}
 static String condition150(String s){return s.contains("thunder")?"Гроза":s.contains("sleet")?"Мокрий сніг":s.contains("snow")?"Сніг":s.contains("rain")?"Дощ":s.contains("fog")?"Туман":s.contains("clearsky")?"Ясно":s.contains("partlycloudy")||s.contains("fair")?"Мінлива хмарність":s.isEmpty()?"Немає опису":"Хмарно";}
 static String temp150(JSONObject j,String key){double v=j==null?Double.NaN:j.optDouble(key,Double.NaN);return Double.isFinite(v)?String.format(Locale.ROOT,"%+d°",Math.round(v)):"—";}
 static String weatherDate121(String day){try{return LocalDate.parse(day).format(DateTimeFormatter.ofPattern("dd.MM"));}catch(Exception e){return "";}}
 static String windDirection126(JSONObject j){double deg=j.optDouble("windDirection",Double.NaN);if(!Double.isFinite(deg)||deg<0||deg>360)return "—";String[] names={"Пн","ПнСх","Сх","ПдСх","Пд","ПдЗх","Зх","ПнЗх"};return names[((int)Math.floor((deg+22.5)/45))%8];}
 static String windValue126(JSONObject j,String key){double value=j.optDouble(key,Double.NaN);return Double.isFinite(value)&&value>=0?String.format(Locale.ROOT,"%.1f",value).replace(".0","").replace('.',','):"—";}
 static String clock121(Instant i){return i==null?"—":i.atZone(Schedule.ZONE).format(DateTimeFormatter.ofPattern("HH:mm"));}
}
