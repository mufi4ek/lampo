package ua.svitlo.app;

import java.time.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ScheduleBoundaryTest {
 @Test public void allEncodedStatesAndInvalidInputs() {
  for (int a=0; a<4; a++) for (int b=0; b<4; b++) {
   String encoded="s"+a+b;
   assertEquals(a, Schedule.half(encoded,0));
   assertEquals(b, Schedule.half(encoded,1));
  }
  for (String value : new String[]{null,"","s4","s04","s-1","s000","YES"})
   assertEquals(Schedule.UNKNOWN, Schedule.half(value,0));
  assertEquals(Schedule.UNKNOWN, Schedule.half("yes",-1));
  assertEquals(Schedule.UNKNOWN, Schedule.half("yes",2));
  assertEquals(Schedule.ON, Schedule.half("yes",1));
  assertEquals(Schedule.OFF, Schedule.half("no",0));
  assertEquals(Schedule.MAYBE, Schedule.half("maybe",1));
  assertEquals(Schedule.ON, Schedule.half("mfirst",1));
  assertEquals(Schedule.ON, Schedule.half("msecond",0));
 }
 @Test public void transitionMatrix() {
  String[][] expected={
   {"","","",""},
   {"","","before",""},
   {"","restore","",""},
   {"","","before",""}
  };
  for(int previous=0;previous<4;previous++)
   for(int state=0;state<4;state++)
    assertEquals(expected[previous][state],Schedule.transition(previous,state));
 }
 @Test public void displayNamesAndLocalMidnight() {
  assertEquals("Світло за графіком",Schedule.name(Schedule.ON));
  assertEquals("Відключення",Schedule.name(Schedule.OFF));
  assertEquals("Можливе відключення",Schedule.name(Schedule.MAYBE));
  assertEquals("Немає даних",Schedule.name(Schedule.UNKNOWN));
  assertEquals("00:00",Schedule.time(0));
  assertEquals("23:30",Schedule.time(47));
  assertEquals("24:00",Schedule.time(48));
  LocalDate date=LocalDate.of(2026,12,28);
  long midnight=date.atStartOfDay(Schedule.ZONE).toEpochSecond();
  assertEquals(date.minusDays(1),Schedule.day(Long.toString(midnight-1)));
  assertEquals(date,Schedule.day(Long.toString(midnight)));
 }
}
