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
 for(int a=0;a<4;a++)for(int b=0;b<4;b++){String pair="s"+a+b;assert Schedule.half(pair,0)==a;assert Schedule.half(pair,1)==b;}
 assert Schedule.half("s29",0)==Schedule.UNKNOWN;
 assert Schedule.half(null,0)==Schedule.UNKNOWN;
 assert Schedule.half("s11",2)==Schedule.UNKNOWN;
 System.out.println("Schedule logic: 44 assertions passed");
 }
}
