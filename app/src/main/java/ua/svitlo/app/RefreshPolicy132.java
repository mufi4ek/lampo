package ua.svitlo.app;

/** Cache ordering and short-lived request coalescing, independent of Android. */
final class RefreshPolicy132 {
 static boolean prefer(long candidatePublication,long candidateChecked,long currentPublication,long currentChecked){
  return candidatePublication>0&&(candidatePublication>currentPublication||
   candidatePublication==currentPublication&&candidateChecked>=currentChecked);
 }
 static boolean reuse(long completed,long now,long window){
  return completed>=0&&now>=completed&&now-completed<window;
 }
 /** A 304 is useful only for the exact cached representation sent with If-None-Match. */
 static boolean conditional(boolean requested,String sent,String received){
  return requested&&sent!=null&&!sent.isEmpty()&&(received==null||received.isEmpty()||sent.equals(received));
 }
 /** Missing 304 metadata never renews freshness. Legacy 200 compatibility stays explicit. */
 static long checkedAt(String header,int status,long previous,long now,boolean legacyValid){
  if(header==null){if(status==304)return previous>0&&previous<=now+300000?previous:0;return status==200&&legacyValid?now:0;}
  try{long checked=Math.multiplyExact(Long.parseLong(header),1000L);return checked>0&&checked<=now+300000?checked:0;}catch(RuntimeException e){return 0;}
 }
 static boolean due(long last,long now,long interval){return last<=0||now<last||now-last>=interval;}
 private RefreshPolicy132(){}
}
