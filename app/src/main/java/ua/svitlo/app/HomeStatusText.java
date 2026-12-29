package ua.svitlo.app;
import java.time.*;
import java.time.format.DateTimeFormatter;

final class HomeStatusText {
 private static final DateTimeFormatter CLOCK=DateTimeFormatter.ofPattern("HH:mm");
 static String until(long target,ZonedDateTime now){
  if(target<=now.toInstant().toEpochMilli())return "Час невідомий";
  return "до "+Instant.ofEpochMilli(target).atZone(now.getZone()).format(CLOCK);
 }
 static String caption(long target,ZonedDateTime now,boolean cached){
  String text=cached?"Збережений графік":"За графіком";
  if(target<=now.toInstant().toEpochMilli())return text;
  ZonedDateTime next=Instant.ofEpochMilli(target).atZone(now.getZone());
  if(next.toLocalDate().isAfter(now.toLocalDate()))text+=" · завтра";
  return text+" · ще "+ScheduleWindow.duration(target-now.toInstant().toEpochMilli());
 }
 private HomeStatusText(){}
}
