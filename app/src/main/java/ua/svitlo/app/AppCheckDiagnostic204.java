package ua.svitlo.app;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Allowlisted SDK diagnostics: never record raw messages, request bodies, or tokens. */
final class AppCheckDiagnostic204 {
 private static final Pattern HTTP=Pattern.compile("(?i)\\b(?:http(?: status)?|code|status)\\s*[:=]?\\s*(400|401|403|404|408|429|500|502|503|504)\\b");
 private static final Pattern INTEGRITY=Pattern.compile("(?i)integrity (?:api )?error\\s*\\(?(-[0-9]{1,3})\\)?");
 private static final String[][] REASONS={
  {"API_KEY_SERVICE_BLOCKED","api_configuration"},{"API_KEY_ANDROID_APP_BLOCKED","api_configuration"},
  {"API_KEY_INVALID","api_configuration"},{"API_KEY_EXPIRED","api_configuration"},
  {"SERVICE_DISABLED","api_configuration"},{"ACCESS_NOT_CONFIGURED","api_configuration"},
  {"APP_NOT_REGISTERED","app_not_registered"},{"app not registered","app_not_registered"},
  {"app not found","app_not_registered"},{"App attestation failed","attestation_rejected"},
  {"too many attempts","rate_limited"},{"RESOURCE_EXHAUSTED","rate_limited"},
  {"PLAY_STORE_NOT_FOUND","play_integrity"},{"PLAY_SERVICES_NOT_FOUND","play_integrity"},
  {"PLAY_STORE_VERSION_OUTDATED","play_integrity"},{"PLAY_SERVICES_VERSION_OUTDATED","play_integrity"},
  {"APP_UID_MISMATCH","play_integrity"},{"APP_NOT_INSTALLED","play_integrity"},
  {"CLOUD_PROJECT_NUMBER_IS_INVALID","api_configuration"},{"DEVELOPER_ERROR","play_integrity"},
  {"NETWORK_ERROR","network_or_timeout"},{"network","network_or_timeout"},
  {"PERMISSION_DENIED","api_denied"},{"Requests from this Android client application","api_configuration"},
  {"API key not valid","api_configuration"}
 };
 final String status,detail;
 private AppCheckDiagnostic204(String status,String detail){this.status=status;this.detail=detail;}
 static AppCheckDiagnostic204 from(Throwable error){
  String reason="",status="",http="",integrity="",type="";
  int priority=Integer.MAX_VALUE;
  Throwable current=error;
  for(int depth=0;current!=null&&depth<6;depth++,current=current.getCause()){
   type=current instanceof java.util.concurrent.TimeoutException?"TimeoutException":current instanceof java.io.IOException?"IOException":current.getClass().getSimpleName();
   if(!type.matches("[A-Za-z][A-Za-z0-9]{0,63}"))type="Exception";
   String msg=String.valueOf(current.getMessage());
   String lower=msg.toLowerCase(Locale.ROOT);
   // Keep the highest-priority recognized reason across the exception chain.
   for(int i=0;i<REASONS.length;i++){
    String[] item=REASONS[i];
    if(i<priority&&lower.contains(item[0].toLowerCase(Locale.ROOT))){priority=i;reason=item[0];status=item[1];break;}
   }
   Matcher m=HTTP.matcher(msg);if(http.isEmpty()&&m.find())http=m.group(1);
   Matcher n=INTEGRITY.matcher(msg);if(integrity.isEmpty()&&n.find())integrity=n.group(1);
  }
  if(error instanceof java.util.concurrent.TimeoutException){status="timeout";reason="SDK wait timed out";}
  if(status.isEmpty()){
   if("429".equals(http))status="rate_limited";
   else if("403".equals(http)||"401".equals(http))status="api_denied";
   else if(!integrity.isEmpty())status="play_integrity";
   else status="sdk_error";
  }
  return new AppCheckDiagnostic204(status,type+(http.isEmpty()?"":" · Firebase HTTP "+http)
    +(integrity.isEmpty()?"":" · Play Integrity "+integrity)
    +(reason.isEmpty()?" · причина не надана": " · "+reason));
 }
}
