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
}
