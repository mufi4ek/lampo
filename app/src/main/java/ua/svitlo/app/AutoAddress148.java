package ua.svitlo.app;

/** Foreground-only hysteresis. A new exact address needs two independent fixes. */
final class AutoAddress148 {
 static final long MIN_CONFIRM_MS=30000, MAX_CONFIRM_MS=300000;
 private String confirmed="",candidate="";
 private long firstAt=-1,lastFix=-1;
 private boolean manual;
 void manual(){manual=true;clearPending();}
 void reset(){confirmed="";manual=false;clearPending();}
 void clearPending(){candidate="";firstAt=-1;lastFix=-1;}
 boolean pending(){return !candidate.isEmpty();}
 boolean manualOverride(){return manual;}
 static boolean eligible(float accuracy,long ageNanos){return Float.isFinite(accuracy)&&accuracy>0&&accuracy<=35f&&ageNanos>=0&&ageNanos<=90000000000L;}
 boolean observe(String key,long now,long fixNanos){
  if(key==null||key.isEmpty()||now<0||fixNanos<0){clearPending();return false;}
  if(key.equals(confirmed)){clearPending();return !manual;}
  if(!key.equals(candidate)||now<firstAt||now-firstAt>MAX_CONFIRM_MS){
   candidate=key;firstAt=now;lastFix=fixNanos;return false;
  }
  if(fixNanos<=lastFix)return false;
  lastFix=fixNanos;
  if(now-firstAt<MIN_CONFIRM_MS)return false;
  boolean moved=!confirmed.isEmpty()&&!confirmed.equals(key);
  confirmed=key;clearPending();if(moved)manual=false;
  return !manual;
 }
}
