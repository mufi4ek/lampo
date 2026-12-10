package ua.svitlo.app;
import java.time.*;
import java.util.*;

final class ScheduleWindow {
 final int[] cells;
 final int state,start,end,next,nextEnd;
 ScheduleWindow(int[] today,int[] tomorrow,int at){
  if(today.length!=48||tomorrow.length!=48||at<0||at>=48)throw new IllegalArgumentException();
  cells=new int[96];System.arraycopy(today,0,cells,0,48);System.arraycopy(tomorrow,0,cells,48,48);
  state=cells[at];int a=at,b=at+1;
  while(a>0&&cells[a-1]==state)a--;
  while(b<96&&cells[b]==state)b++;
  start=a;end=b;next=b<96?cells[b]:Schedule.UNKNOWN;
  int e=b;while(e<96&&cells[e]==next)e++;nextEnd=e;
 }
 static boolean hasData(int[] cells){for(int x:cells)if(x!=Schedule.UNKNOWN)return true;return false;}
 static int count(int[] cells,int state){int n=0;for(int x:cells)if(x==state)n++;return n;}
 static boolean definite(int s){return s==Schedule.ON||s==Schedule.OFF;}
 boolean confirmedChange(){return definite(state)&&definite(next)&&end<96&&state!=next;}
 static String time(int i){return Schedule.time(i%48)+(i>=48?" завтра":"");}
 static String range(int a,int b){if(a>=48)return Schedule.time(a-48)+"–"+Schedule.time(b-48)+" завтра";return Schedule.time(a)+"–"+(b<48?Schedule.time(b):b==48?"24:00":Schedule.time(b-48)+" завтра");}
 String statusText(){
  if(state==Schedule.UNKNOWN)return "Немає даних для цієї підчерги";
  String label=state==Schedule.OFF?"Без світла":state==Schedule.ON?"Світло є":"Можливе відключення";
  return label+" · "+range(start,end);
 }
 static ZonedDateTime boundary(LocalDate day,int i){return day.plusDays(i/48).atStartOfDay().plusMinutes((i%48)*30L).atZone(Schedule.ZONE);}
 long target(ZonedDateTime now){
  if(!confirmedChange())return 0;
  ZonedDateTime change=boundary(now.toLocalDate(),end);
  if(!change.getOffset().equals(now.getOffset())||!change.isAfter(now))return 0;
  return change.toInstant().toEpochMilli();
 }
 static String duration(long millis){long min=Math.max(0,(millis+59999)/60000);return min>=60?min/60+" год "+min%60+" хв":min+" хв";}
}
