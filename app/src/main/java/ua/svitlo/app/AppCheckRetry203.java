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
 synchronized void failed(long now){failed(now,"empty");}
 synchronized void failed(long now,String status){nextAttempt=now+("rate_limited".equals(status)||"attestation_rejected".equals(status)||"app_not_registered".equals(status)||"api_denied".equals(status)||"api_configuration".equals(status)?60000:15000);}
 static boolean transientFailure(String status){return "network_or_timeout".equals(status)||"empty".equals(status);}
 static boolean preHandlerDenial(int code,String error){return code==401&&"App verification required".equals(error);}
 synchronized void succeeded(){nextAttempt=0;}
}
