package ua.svitlo.app;
import android.content.SharedPreferences;
import java.util.*;
final class HomeScreenState {
 private HomeScreenState() {}
 static int navIndex111(int page){return page==0?0:page==3?1:2;}
 static String homeMode(SharedPreferences prefs){return prefs==null?"compact":prefs.getString("homeMode","compact");}
 static boolean simpleHome(SharedPreferences prefs){return "simple".equals(homeMode(prefs));}
 static String blockLabel(String id){switch(id){case "sun150":return "Схід і захід сонця";case "stats150":return "Статистика за сьогодні";case "others150":return "Інші адреси";case "planner125":return "Вікно зі світлом та залишок на сьогодні";case "intervals":return "Поточний і наступний інтервали";case "today":return "Графік відключень";case "tomorrow":return "Графік на завтра";case "community":return "Фактична наявність світла";default:return "Джерело й час перевірки";}}
 static boolean visibleBlock(SharedPreferences prefs,String id){return id.equals("today")||prefs.getBoolean("homeShow_"+id,!Arrays.asList("sun150","stats150","others150").contains(id));}
}
