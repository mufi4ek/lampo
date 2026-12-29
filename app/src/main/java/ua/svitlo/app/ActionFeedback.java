package ua.svitlo.app;

/** User-facing feedback for existing guards; never invent a server retry time. */
final class ActionFeedback {
 static long remaining(long last,long now,long interval){
  return RefreshPolicy132.due(last,now,interval)?0:interval-(now-last);
 }
 static String waitText(long millis){
  long seconds=millis<=0?1:1+(millis-1)/1000;
  if(seconds<60)return seconds+" с";
  long minutes=seconds/60;
  return minutes+" хв"+(seconds%60==0?"":" "+seconds%60+" с");
 }
 static String refreshWait(long millis){
  return "Графік уже перевіряли. Зачекай "+waitText(millis)+".";
 }
 static long retryMillis(String header){
  if(header==null)return 0;
  try{long seconds=Long.parseLong(header.trim());return seconds>0&&seconds<=86400?seconds*1000:0;}catch(NumberFormatException e){return 0;}
 }
 static String limit(long millis){
  return millis>0?"Забагато запитів. Зачекай "+waitText(millis)+".":"Забагато запитів. Спробуй трохи пізніше.";
 }
 private ActionFeedback(){}
}
