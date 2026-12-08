package ua.svitlo.app;
import java.util.*;
final class ReminderRulesTest{
 static int checks=0;
 static void check(boolean x){checks++;if(!x)throw new AssertionError("Check "+checks);}
 public static void main(String[] args){
  check(Arrays.equals(ReminderRules.normalize(Arrays.asList(60,5,15,15,-1,181),15),new int[]{5,15,60}));
  check(Arrays.equals(ReminderRules.normalize(Collections.emptyList(),30),new int[]{30}));
  check(ReminderRules.normalize(Arrays.asList(1,2,3,4,5,6),15).length==5);
  check(ReminderRules.due(new int[]{5,15,30},29*60000L)==30);
  check(ReminderRules.due(new int[]{5,15,30},14*60000L)==15);
  check(ReminderRules.due(new int[]{5,15,30},4*60000L)==5);
  check(ReminderRules.due(new int[]{5,15,30},0)==0);
  check(ReminderRules.due(new int[]{5,15,30},31*60000L)==0);
  int[] old={1,2,2,1},ok={1,1,1,1},partial={1,1,0,1};
  check(ReminderRules.cancelled(old,ok,1,3));
  check(!ReminderRules.cancelled(old,partial,1,3));
  check(!ReminderRules.cancelled(old,ok,0,3));
  check(!ReminderRules.published(new int[48]));
  check(ReminderRules.published(new int[]{0,3,0}));
  check(ReminderRules.charge(old,1,60));
  check(!ReminderRules.charge(old,1,90));
  check(ReminderRules.clamp(180,15)==180);
  check(ReminderRules.clamp(181,15)==15);
  System.out.println("Reminder rules: "+checks+" assertions passed");
 }
}
