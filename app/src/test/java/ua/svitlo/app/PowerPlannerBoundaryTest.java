package ua.svitlo.app;
import java.time.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PowerPlannerBoundaryTest {
 private ZonedDateTime at(int hour,int minute){return LocalDate.of(2026,12,28).atTime(hour,minute).atZone(Schedule.ZONE);}
 @Test public void intersectionAcrossMidnight(){
  int[] a=new int[96],b=new int[96];
  Arrays.fill(a,Schedule.OFF); Arrays.fill(b,Schedule.OFF);
  Arrays.fill(a,46,51,Schedule.ON); Arrays.fill(b,47,50,Schedule.ON);
  List<PowerPlanner.Window> windows=PowerPlanner.find(Arrays.asList(a,b),at(23,45),75);
  assertEquals(1,windows.size());
  assertEquals(at(23,45),windows.get(0).start);
  assertEquals(at(1,0).plusDays(1),windows.get(0).end);
  assertTrue(PowerPlanner.find(Arrays.asList(a,b),at(23,45),76).isEmpty());
 }
 @Test public void unknownIsNotAvailable(){
  int[] a=new int[96]; Arrays.fill(a,Schedule.UNKNOWN);
  assertTrue(PowerPlanner.find(Collections.singletonList(a),at(0,0),1).isEmpty());
 }
 @Test public void remainingPartialCell(){
  int[] a=new int[48]; Arrays.fill(a,Schedule.OFF); a[47]=Schedule.ON;
  long[] left=PowerPlanner.remainingToday(a,at(23,15));
  assertEquals(900L,left[Schedule.OFF]); assertEquals(1800L,left[Schedule.ON]);
 }
 @Test public void dstRemainingConservesActualSeconds(){
  int[] a=new int[48]; Arrays.fill(a,Schedule.ON);
  for(LocalDate day:Arrays.asList(LocalDate.of(2026,3,29),LocalDate.of(2026,10,25))){
   ZonedDateTime start=day.atStartOfDay(Schedule.ZONE);
   long[] left=PowerPlanner.remainingToday(a,start);
   assertEquals(Duration.between(start,day.plusDays(1).atStartOfDay(Schedule.ZONE)).getSeconds(),Arrays.stream(left).sum());
   assertTrue(left[Schedule.UNKNOWN]>0);
  }
 }
 @Test(expected=IllegalArgumentException.class) public void rejectsWrongLength(){
  PowerPlanner.find(Collections.singletonList(new int[48]),at(0,0),1);
 }
}
