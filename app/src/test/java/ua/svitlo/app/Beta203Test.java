package ua.svitlo.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class Beta203Test {
 @Test public void onlyMultipleAddressesShowOverview(){
  assertFalse(HomeEntry203.showList(0,false));
  assertFalse(HomeEntry203.showList(1,false));
  assertTrue(HomeEntry203.singleAddress(1));
  assertTrue(HomeEntry203.showList(2,false));
  assertFalse(HomeEntry203.showList(2,true));
 }
 @Test public void retryRequiresRejectionAndHasCooldown(){
  AppCheckRetry203 r=new AppCheckRetry203();
  assertFalse(r.takeForce(0));
  r.rejected();assertTrue(r.takeForce(0));
  r.rejected();assertFalse(r.takeForce(59999));assertTrue(r.takeForce(60000));
 }
 @Test public void failedAcquisitionIsThrottled(){
  AppCheckRetry203 r=new AppCheckRetry203();
  r.failed(100);r.rejected();assertFalse(r.canAttempt(15099));assertFalse(r.takeForce(15099));
  assertTrue(r.takeForce(15100));r.succeeded();assertTrue(r.canAttempt(15100));
 }
 @Test public void permanentFailuresAndRateLimitsAreNotRetriedImmediately(){
  assertTrue(AppCheckRetry203.transientFailure("network_or_timeout"));
  assertFalse(AppCheckRetry203.transientFailure("timeout"));
  assertFalse(AppCheckRetry203.transientFailure("attestation_rejected"));
  assertFalse(AppCheckRetry203.transientFailure("rate_limited"));
  AppCheckRetry203 r=new AppCheckRetry203();
  r.failed(100,"rate_limited");assertFalse(r.canAttempt(60099));assertTrue(r.canAttempt(60100));
 }
 @Test public void onlyExplicitPreHandlerDenialCanReplayMutation(){
  assertTrue(AppCheckRetry203.preHandlerDenial(401,"App verification required"));
  assertFalse(AppCheckRetry203.preHandlerDenial(401,"Unauthorized"));
  assertFalse(AppCheckRetry203.preHandlerDenial(500,"App verification required"));
 }
}
