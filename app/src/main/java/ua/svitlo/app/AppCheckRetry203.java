package ua.svitlo.app;

/** Monotonic cooldowns for concurrent API callers; no token or personal data stored here. */
final class AppCheckRetry203 {
 private long nextAttempt, nextForce;
 private boolean rejected;
 synchronized boolean canAttempt(long now){return now>=nextAttempt;}
 synchronized boolean canForce(long now){return rejected&&now>=nextForce&&canAttempt(now);}
 synchronized boolean takeForce(long now){
  if(!canForce(now))return false;
  rejected=false;nextForce=now+60000;return true;
 }
 synchronized void rejected(){rejected=true;}
 synchronized void failed(long now){nextAttempt=now+15000;}
 synchronized void succeeded(){nextAttempt=0;}
}
