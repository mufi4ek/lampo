package ua.svitlo.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class AppCheckDiagnostic204Test {
 @Test public void generic403IsNotMislabelledAttestation(){
  AppCheckDiagnostic204 d=AppCheckDiagnostic204.from(new Exception("Error returned from API. code: 403"));
  assertEquals("api_denied",d.status);assertTrue(d.detail.contains("Firebase HTTP 403"));
 }
 @Test public void recognizedReasonAndNoSecrets(){
  AppCheckDiagnostic204 d=AppCheckDiagnostic204.from(new Exception("wrapped",new Exception("code: 403 body: App attestation failed. token=secret-abcdefghijklmnop")));
  assertEquals("attestation_rejected",d.status);assertTrue(d.detail.contains("App attestation failed"));assertFalse(d.detail.contains("secret"));
 }
 @Test public void keyBlockedIsConfiguration(){
  AppCheckDiagnostic204 d=AppCheckDiagnostic204.from(new Exception("code: 403 PERMISSION_DENIED API_KEY_SERVICE_BLOCKED"));
  assertEquals("api_configuration",d.status);assertTrue(d.detail.contains("API_KEY_SERVICE_BLOCKED"));
 }
 @Test public void rateLimitAndIntegrityCode(){
  assertEquals("rate_limited",AppCheckDiagnostic204.from(new Exception("code: 429")).status);
  assertTrue(AppCheckDiagnostic204.from(new Exception("Integrity API error (-9)")).detail.contains("Play Integrity -9"));
 }
 @Test public void timeoutAndCooldown(){
  assertEquals("timeout",AppCheckDiagnostic204.from(new java.util.concurrent.TimeoutException()).status);
  AppCheckRetry203 r=new AppCheckRetry203();r.failed(10,"api_configuration");assertFalse(r.canAttempt(60009));assertTrue(r.canAttempt(60010));
 }
}
