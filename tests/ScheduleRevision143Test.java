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
  assert ScheduleRevision143.matches(d,"gained")&&ScheduleRevision143.matches(d,"lost")&&!ScheduleRevision143.matches(d,"uncertain");
  int[] maybe=ScheduleRevision143.decode(first);maybe[46]=Schedule.MAYBE;
  ScheduleRevision143.Change uncertain=ScheduleRevision143.compare(first,ScheduleRevision143.encode(maybe));
  assert ScheduleRevision143.matches(uncertain,"uncertain")&&!ScheduleRevision143.matches(uncertain,"gained")&&!ScheduleRevision143.matches(uncertain,"lost");
  assert !ScheduleRevision143.matches(null,"all")&&!ScheduleRevision143.matches(d,"invalid");
  assert ScheduleRevision143.compare(first,"0".repeat(48))==null;
  assert ScheduleRevision143.compare("0".repeat(48),first)==null;
  assert ScheduleRevision143.decode("4".repeat(48))==null;
  assert !ScheduleRevision143.newer(100,10,100,10);
  assert !ScheduleRevision143.newer(99,20,100,10);
  assert !ScheduleRevision143.newer(100,9,100,10);
  assert ScheduleRevision143.newer(100,11,100,10);
  assert ScheduleRevision143.newer(101,11,100,10);
  List<ScheduleRevision143.Interval> ranges=ScheduleRevision143.intervals(first,next);
  assert ranges.size()==1&&ranges.get(0).time().equals("23:00–00:00")&&ranges.get(0).minutes()==60;
  assert ranges.get(0).before==Schedule.OFF&&ranges.get(0).after==Schedule.ON;
  ranges=ScheduleRevision143.intervals(cells(20,24),cells(22,26));
  assert ranges.size()==2&&ranges.get(0).start==20&&ranges.get(0).end==22&&ranges.get(1).start==24&&ranges.get(1).end==26;
  assert ranges.get(0).after==Schedule.ON&&ranges.get(1).after==Schedule.OFF;
  int[] before=new int[48],after=new int[48];Arrays.fill(before,Schedule.ON);Arrays.fill(after,Schedule.ON);
  after[0]=Schedule.OFF;after[1]=Schedule.OFF;after[2]=Schedule.UNKNOWN;after[3]=Schedule.OFF;after[4]=Schedule.MAYBE;
  ranges=ScheduleRevision143.intervals(ScheduleRevision143.encode(before),ScheduleRevision143.encode(after));
  assert ranges.size()==3&&ranges.get(0).start==0&&ranges.get(0).end==2&&ranges.get(1).start==3&&ranges.get(2).after==Schedule.MAYBE;
  assert ScheduleRevision143.intervals(first,first).isEmpty();
  assert ScheduleRevision143.intervals(first,"0".repeat(48)).isEmpty();
  assert ScheduleRevision143.intervals("invalid",next).isEmpty();
  long now=100L*86400000;
  assert ScheduleRevision143.expired(now-ScheduleRevision143.RETENTION,now);
  assert !ScheduleRevision143.expired(now-1000,now);
  assert ScheduleRevision143.expired(now+300001,now);
 }
}
