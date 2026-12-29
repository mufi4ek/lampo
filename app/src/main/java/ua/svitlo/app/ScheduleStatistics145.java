package ua.svitlo.app;
import java.time.LocalDate;
import java.util.*;
/** Nominal 30-minute published plan slots; never treats unknown or possible as definite. */
final class ScheduleStatistics145 {
 static final class Day {
  final LocalDate date;
  final int on,off,maybe,unknown,intervals,longestOff;
  Day(LocalDate date,int[] cells){
   if(date==null||cells==null||cells.length!=48)throw new IllegalArgumentException("Expected one calendar day");
   this.date=date;
   int a=0,b=0,m=0,u=0,n=0,previous=Schedule.UNKNOWN,run=0,longest=0;
   for(int state:cells){
    switch(state){case Schedule.ON:a++;break;case Schedule.OFF:b++;if(previous!=Schedule.OFF)n++;break;case Schedule.MAYBE:m++;break;default:u++;}
    if(state==Schedule.OFF){run++;longest=Math.max(longest,run);}else run=0;
    previous=state;
   }
   on=a;off=b;maybe=m;unknown=u;intervals=n;longestOff=longest;
  }
  boolean present(){return unknown<48;}
  boolean complete(){return unknown==0&&maybe==0;}
 }
 static final class Total {
  final int days,observedDays,completeDays,on,off,maybe,unknown,intervals,longestOff;
  Total(List<Day> rows){
   int a=0,b=0,m=0,u=0,seen=0,complete=0,n=0,longest=0;
   for(Day d:rows){a+=d.on;b+=d.off;m+=d.maybe;u+=d.unknown;n+=d.intervals;longest=Math.max(longest,d.longestOff);if(d.present())seen++;if(d.complete())complete++;}
   days=rows.size();observedDays=seen;completeDays=complete;on=a;off=b;maybe=m;unknown=u;intervals=n;longestOff=longest;
  }
  int coverage(){return days==0?0:(on+off+maybe)*100/(days*48);}
  int definiteCoverage(){return days==0?0:(on+off)*100/(days*48);}
  boolean complete(){return days>0&&completeDays==days;}
 }
 static List<Day> period(Map<LocalDate,int[]> plans,LocalDate end,int days){
  if(days<1||days>30)throw new IllegalArgumentException("Invalid period");
  List<Day> rows=new ArrayList<>();
  for(int i=0;i<days;i++){LocalDate date=end.minusDays(i);int[] cells=plans.get(date);rows.add(new Day(date,cells==null?new int[48]:cells));}
  return rows;
 }
 /** Compare two complete periods only, with an equal number of calendar days. */
 static Integer compareOff(Total newer,Total older){
  if(newer.days!=older.days||!newer.complete()||!older.complete())return null;
  return (newer.off-older.off)*30;
 }
 static String duration(int slots){return ScheduleChanges150.duration(slots*30);}
 private ScheduleStatistics145(){}
}
