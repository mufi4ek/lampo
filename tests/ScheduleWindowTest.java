package ua.svitlo.app;
import java.time.*;
import java.util.Arrays;
final class ScheduleWindowTest {
 static int assertions=0;
 static void check(boolean v){assertions++;if(!v)throw new AssertionError("Check "+assertions);}
 public static void main(String[] args){
  int[] today=new int[48],tomorrow=new int[48];Arrays.fill(today,Schedule.OFF);Arrays.fill(today,43,48,Schedule.ON);Arrays.fill(tomorrow,0,4,Schedule.ON);Arrays.fill(tomorrow,4,13,Schedule.OFF);
  ZonedDateTime now=LocalDate.of(2026,12,7).atTime(23,34).atZone(Schedule.ZONE);
  ScheduleWindow w=new ScheduleWindow(today,tomorrow,47);
  check(w.state==Schedule.ON);check(w.start==43);check(w.end==52);check(w.next==Schedule.OFF);check(w.nextEnd==61);
  check(w.target(now)==now.toLocalDate().plusDays(1).atTime(2,0).atZone(Schedule.ZONE).toInstant().toEpochMilli());
  check(ScheduleWindow.duration(w.target(now)-now.toInstant().toEpochMilli()).equals("2 год 26 хв"));
  check(ScheduleWindow.time(52).equals("02:00 завтра"));
  check(ScheduleWindow.count(tomorrow,Schedule.OFF)==9);check(ScheduleWindow.count(tomorrow,Schedule.UNKNOWN)==35);
  check(ScheduleWindow.hasData(tomorrow));
  int[] empty=new int[48];check(!ScheduleWindow.hasData(empty));
  w=new ScheduleWindow(today,empty,47);check(w.end==48);check(w.next==Schedule.UNKNOWN);check(w.target(now)==0);
  tomorrow[0]=Schedule.MAYBE;w=new ScheduleWindow(today,tomorrow,47);check(w.target(now)==0);
  w=new ScheduleWindow(empty,empty,47);check(w.state==Schedule.UNKNOWN);check(w.target(now)==0);
  Arrays.fill(today,Schedule.ON);Arrays.fill(tomorrow,Schedule.ON);w=new ScheduleWindow(today,tomorrow,47);check(w.end==96);check(w.target(now)==0);
  check(ScheduleWindow.range(43,96).equals("21:30–24:00 завтра"));
  check(ScheduleWindow.range(52,61).equals("02:00–06:30 завтра"));
  check(ScheduleWindow.range(43,52).equals("21:30–02:00 завтра"));
  int[] evening=new int[48];Arrays.fill(evening,Schedule.ON);Arrays.fill(evening,34,48,Schedule.OFF);
  w=new ScheduleWindow(evening,empty,35);check(w.statusText().equals("Без світла · 17:00–24:00"));check(w.target(now)==0);
  int[] following=new int[48];Arrays.fill(following,0,4,Schedule.OFF);Arrays.fill(following,4,48,Schedule.ON);
  w=new ScheduleWindow(evening,following,35);check(w.statusText().equals("Без світла · 17:00–02:00 завтра"));
  w=new ScheduleWindow(evening,empty,25);check(w.statusText().equals("Світло є · 00:00–17:00"));
  w=new ScheduleWindow(empty,empty,25);check(w.statusText().equals("Немає даних для цієї підчерги"));
  System.out.println("Schedule window: "+assertions+" assertions passed");
 }
}
