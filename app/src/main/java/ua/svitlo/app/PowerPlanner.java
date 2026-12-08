package ua.svitlo.app;
import java.time.*;
import java.util.*;
/** Intersection of published ON cells, with actual remaining duration and conservative DST handling. */
final class PowerPlanner {
 static final class Window {final ZonedDateTime start,end;Window(ZonedDateTime a,ZonedDateTime b){start=a;end=b;}}
 static List<Window> find(List<int[]> schedules,ZonedDateTime clock,int minutes){
  if(schedules.isEmpty()||minutes<=0)throw new IllegalArgumentException();
  for(int[] s:schedules)if(s.length!=96)throw new IllegalArgumentException();
  ZonedDateTime now=clock.withZoneSameInstant(Schedule.ZONE);LocalDate day=now.toLocalDate();int at=now.getHour()*2+now.getMinute()/30;
  boolean[] available=new boolean[96];Arrays.fill(available,true);
  for(int[] s:schedules)for(int i=0;i<96;i++)available[i]&=s[i]==Schedule.ON;
  // Reject ambiguous/nonexistent local half-hour endpoints at DST boundaries instead of promising time.
  for(int i=at;i<96;i++){LocalDateTime start=day.plusDays(i/48).atStartOfDay().plusMinutes((i%48)*30L),end=start.plusMinutes(30);if(Schedule.ZONE.getRules().getValidOffsets(start).size()!=1||Schedule.ZONE.getRules().getValidOffsets(end).size()!=1)available[i]=false;}
  List<Window> result=new ArrayList<>();for(int i=at;i<96;){if(!available[i]){i++;continue;}int j=i+1;while(j<96&&available[j])j++;ZonedDateTime start=ScheduleWindow.boundary(day,i),end=ScheduleWindow.boundary(day,j);if(start.isBefore(now))start=now;if(Duration.between(start,end).toMinutes()>=minutes)result.add(new Window(start,end));i=j;}return result;
 }
 private PowerPlanner(){}
}
