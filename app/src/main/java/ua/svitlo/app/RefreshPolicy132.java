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
 private RefreshPolicy132(){}
}
