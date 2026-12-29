package ua.svitlo.app;
import java.time.*;
import java.util.*;
public final class ScheduleStatistics145Test {
 static int[] all(int state){int[] a=new int[48];Arrays.fill(a,state);return a;}
 public static void main(String[] args){
  LocalDate end=LocalDate.of(2026,12,15);Map<LocalDate,int[]> plans=new HashMap<>();
  int[] mixed=all(Schedule.ON);Arrays.fill(mixed,2,6,Schedule.OFF);mixed[8]=Schedule.MAYBE;mixed[9]=Schedule.UNKNOWN;mixed[10]=Schedule.OFF;
  plans.put(end,mixed);
  ScheduleStatistics145.Day d=ScheduleStatistics145.period(plans,end,1).get(0);
  assert d.on==41&&d.off==5&&d.maybe==1&&d.unknown==1&&d.intervals==2&&d.longestOff==4;
  assert d.present()&&!d.complete();
  ScheduleStatistics145.Total total=new ScheduleStatistics145.Total(ScheduleStatistics145.period(plans,end,7));
  assert total.days==7&&total.observedDays==1&&total.completeDays==0&&total.unknown==289;
  assert total.coverage()==47*100/336&&total.definiteCoverage()==46*100/336;
  assert total.intervals==2&&total.longestOff==4;
  assert ScheduleStatistics145.compareOff(total,total)==null;
  assert ScheduleStatistics145.period(plans,end,30).get(29).date.equals(end.minusDays(29));
  for(int i=0;i<14;i++)plans.put(end.minusDays(i),all(i<7?Schedule.OFF:Schedule.ON));
  ScheduleStatistics145.Total recent=new ScheduleStatistics145.Total(ScheduleStatistics145.period(plans,end,7)),older=new ScheduleStatistics145.Total(ScheduleStatistics145.period(plans,end.minusDays(7),7));
  assert recent.complete()&&older.complete()&&recent.coverage()==100&&recent.definiteCoverage()==100;
  assert ScheduleStatistics145.compareOff(recent,older)==10080;
  assert recent.longestOff==48&&recent.intervals==7;
  assert older.longestOff==0&&older.intervals==0;
  assert ScheduleStatistics145.compareOff(older,recent)==-10080;
  assert ScheduleStatistics145.compareOff(recent,recent)==0;
  assert ScheduleStatistics145.compareOff(recent,new ScheduleStatistics145.Total(ScheduleStatistics145.period(plans,end,1)))==null;
  plans.put(end,all(Schedule.MAYBE));
  assert ScheduleStatistics145.compareOff(new ScheduleStatistics145.Total(ScheduleStatistics145.period(plans,end,7)),older)==null;
  assert ScheduleStatistics145.duration(3).equals("1 год 30 хв");
 }
}
