package ua.svitlo.app;

import java.time.*;
import java.util.Arrays;

/** Pure estimate against a confirmed, contiguous outage in the Kyiv schedule. */
final class Autonomy133 {
 enum State { COMPLETE, PARTIAL, NO_OUTAGE, UNKNOWN }
 static final class Window {
  final State state; final Instant start,end; final boolean ongoing;
  Window(State state,Instant start,Instant end,boolean ongoing){this.state=state;this.start=start;this.end=end;this.ongoing=ongoing;}
  double hours(){return start==null||end==null?Double.NaN:Duration.between(start,end).toMillis()/3600000.0;}
 }
 private static Window unknown(){return new Window(State.UNKNOWN,null,null,false);}
 static Window next(int[] today,int[] tomorrow,ZonedDateTime clock){
  if(today==null||tomorrow==null||today.length!=48||tomorrow.length!=48||clock==null)return unknown();
  ZonedDateTime now=clock.withZoneSameInstant(Schedule.ZONE);
  int[] cells=Arrays.copyOf(today,96);System.arraycopy(tomorrow,0,cells,48,48);
  int at=now.getHour()*2+now.getMinute()/30, i=at;
  // An earlier ambiguous slot may contain an earlier outage: do not skip it.
  while(i<96&&cells[i]==Schedule.ON)i++;
  if(i==96)return new Window(State.NO_OUTAGE,null,null,false);
  if(cells[i]!=Schedule.OFF)return unknown();
  int j=i;while(j<96&&cells[j]==Schedule.OFF)j++;
  LocalDate day=now.toLocalDate();
  // Reject ambiguous/missing local times across a DST transition rather than guessing.
  for(int k=at;k<=j;k++){
   LocalDateTime local=day.plusDays(k/48).atStartOfDay().plusMinutes((k%48)*30L);
   if(Schedule.ZONE.getRules().getValidOffsets(local).size()!=1)return unknown();
  }
  Instant start=i==at?now.toInstant():ScheduleWindow.boundary(day,i).toInstant();
  Instant end=ScheduleWindow.boundary(day,j).toInstant();
  if(!end.isAfter(start))return unknown();
  return new Window(j<96&&cells[j]==Schedule.ON?State.COMPLETE:State.PARTIAL,start,end,i==at);
 }
 static double margin(double runtime,Window window){
  return Double.isFinite(runtime)&&runtime>=0&&window!=null&&window.state==State.COMPLETE?runtime-window.hours():Double.NaN;
 }
 private Autonomy133(){}
}
