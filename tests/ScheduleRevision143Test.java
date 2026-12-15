package ua.svitlo.app;
import java.util.*;
public final class ScheduleRevision143Test {
 static String cells(int a,int b){int[] x=new int[48];Arrays.fill(x,Schedule.ON);Arrays.fill(x,a,b,Schedule.OFF);return ScheduleRevision143.encode(x);}
 public static void main(String[] args){
  String first=cells(46,48),next=cells(0,0);
  assert ScheduleRevision143.compare("",first)==null;
  assert ScheduleRevision143.compare(first,first)==null;
  ScheduleRevision143.Change d=ScheduleRevision143.compare(first,next);
  assert d!=null&&d.gained==60&&d.lost==0&&d.title.equals("Відключення скасовано");
  assert d.before.equals(first)&&d.after.equals(next);
  d=ScheduleRevision143.compare(cells(20,24),cells(22,26));assert d.gained==60&&d.lost==60;
  assert ScheduleRevision143.compare(first,"0".repeat(48))==null;
  assert ScheduleRevision143.compare("0".repeat(48),first)==null;
  assert ScheduleRevision143.decode("4".repeat(48))==null;
  assert !ScheduleRevision143.newer(100,10,100,10);
  assert !ScheduleRevision143.newer(99,20,100,10);
  assert !ScheduleRevision143.newer(100,9,100,10);
  assert ScheduleRevision143.newer(100,11,100,10);
  assert ScheduleRevision143.newer(101,11,100,10);
  long now=100L*86400000;
  assert ScheduleRevision143.expired(now-ScheduleRevision143.RETENTION,now);
  assert !ScheduleRevision143.expired(now-1000,now);
  assert ScheduleRevision143.expired(now+300001,now);
 }
}
