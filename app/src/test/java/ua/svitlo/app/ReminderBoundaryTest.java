package ua.svitlo.app;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class ReminderBoundaryTest {
 @Test public void normalizesAndLimitsLeads(){
  assertArrayEquals(new int[]{1,5,10,15,30},ReminderRules.normalize(Arrays.asList(null,-1,0,181,60,30,15,10,5,1,5),30));
  assertArrayEquals(new int[]{15},ReminderRules.normalize(Collections.emptyList(),0));
  assertEquals(180,ReminderRules.clamp(180,15));
 }
 @Test public void neverReplaysMissedReminders(){
  int[] leads={5,15,30};
  assertEquals(0,ReminderRules.due(leads,1800001));
  assertEquals(30,ReminderRules.due(leads,1800000));
  assertEquals(15,ReminderRules.due(leads,900000));
  assertEquals(5,ReminderRules.due(leads,1));
  assertEquals(0,ReminderRules.due(leads,0));
 }
 @Test public void cancellationRequiresConfirmedOn(){
  int[] old={Schedule.OFF,Schedule.OFF};
  assertTrue(ReminderRules.cancelled(old,new int[]{Schedule.ON,Schedule.ON},0,2));
  assertFalse(ReminderRules.cancelled(old,new int[]{Schedule.ON,Schedule.UNKNOWN},0,2));
  assertFalse(ReminderRules.cancelled(old,old,-1,2));
  assertFalse(ReminderRules.cancelled(old,old,0,3));
 }
 @Test public void publicationAndCharging(){
  assertFalse(ReminderRules.published(new int[]{Schedule.UNKNOWN}));
  assertTrue(ReminderRules.published(new int[]{Schedule.MAYBE}));
  int[] cells={Schedule.OFF,Schedule.OFF,Schedule.UNKNOWN};
  assertTrue(ReminderRules.charge(cells,0,60));
  assertFalse(ReminderRules.charge(cells,0,61));
 }
}
