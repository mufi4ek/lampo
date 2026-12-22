package ua.svitlo.app;
import java.time.*;
import java.time.format.DateTimeFormatter;
final class StatusText183 {
 private StatusText183(){}
 static String format(int state,long target,ZonedDateTime now){
  String label=state==Schedule.ON?"Світло є":state==Schedule.OFF?"Світла немає":state==Schedule.MAYBE?"Можливе відключення":"Немає даних";
  if(!ScheduleWindow.definite(state)||target<=now.toInstant().toEpochMilli())return label;
  ZonedDateTime end=Instant.ofEpochMilli(target).atZone(Schedule.ZONE);
  long days=java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(),end.toLocalDate());
  if(days<0||days>1)return label;
  return label+" до "+end.format(DateTimeFormatter.ofPattern("HH:mm"))+(days==1?" завтра":"");
 }
}
