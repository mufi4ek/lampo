package ua.svitlo.app;
import java.time.*;
public class ScheduleTest {
 public static void main(String[] args){
 assert Schedule.half("first",0)==Schedule.OFF;
 assert Schedule.half("first",1)==Schedule.ON;
 assert Schedule.half("second",0)==Schedule.ON;
 assert Schedule.half("second",1)==Schedule.OFF;
 assert Schedule.half("mfirst",0)==Schedule.MAYBE;
 assert Schedule.half("msecond",1)==Schedule.MAYBE;
 assert Schedule.half("unknown",0)==Schedule.UNKNOWN;
 assert Schedule.time(48).equals("24:00");
 assert Schedule.day("1794866400").equals(LocalDate.of(2026,11,17));
 System.out.println("Schedule logic: 9 assertions passed");
 }
}
