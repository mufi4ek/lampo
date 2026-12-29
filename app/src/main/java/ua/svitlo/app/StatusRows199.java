package ua.svitlo.app;
/** Keep the period first and a short, unambiguous status after it. */
final class StatusRows199 {
 static String row(int start,int end,int state){
  String label=state==Schedule.ON?"Є світло":state==Schedule.OFF?"Немає світла":state==Schedule.MAYBE?"Можливе відключення":"Невідомо";
  return ScheduleWindow.range(start,end)+"  ·  "+label;
 }
 private StatusRows199(){}
}
