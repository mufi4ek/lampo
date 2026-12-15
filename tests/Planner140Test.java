package ua.svitlo.app;
import java.time.*;
import java.util.*;
public final class Planner140Test {
 public static void main(String[] args){
  ZonedDateTime now=LocalDateTime.of(2026,12,15,10,15).atZone(Schedule.ZONE);
  int[] a=new int[96],b=new int[96];Arrays.fill(a,Schedule.OFF);Arrays.fill(b,Schedule.OFF);
  Arrays.fill(a,20,24,Schedule.ON);Arrays.fill(b,20,24,Schedule.ON);
  Arrays.fill(a,47,52,Schedule.ON);Arrays.fill(b,47,52,Schedule.ON);
  List<PowerPlanner.Window> windows=PowerPlanner.find(Arrays.asList(a,b),now,60);
  assert windows.size()==2;
  PowerPlanner.Window longest=PowerPlanner.longest(windows);
  assert Duration.between(longest.start,longest.end).toMinutes()==150;
  assert PowerPlanner.longest(Collections.emptyList())==null;
  b[48]=Schedule.UNKNOWN;
  windows=PowerPlanner.find(Arrays.asList(a,b),now,60);
  assert windows.size()==2;
  assert Duration.between(PowerPlanner.longest(windows).start,PowerPlanner.longest(windows).end).toMinutes()==105;
 }
}
