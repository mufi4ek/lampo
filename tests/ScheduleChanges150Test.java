package ua.svitlo.app;
import java.util.*;
public final class ScheduleChanges150Test {
 static int[] cells(int a,int b){int[] x=new int[48];Arrays.fill(x,Schedule.ON);if(a<b)Arrays.fill(x,a,b,Schedule.OFF);return x;}
 public static void main(String[] args){
  int[] a=cells(28,32),b=cells(28,36);String x=ScheduleChanges150.describe(a,b,0);
  assert x.contains("продовжено")&&x.contains("+120")&&x.contains("14:00–16:00")&&x.contains("14:00–18:00");
  assert ScheduleChanges150.describe(b,a,0).contains("скорочено");
  assert ScheduleChanges150.describe(a,cells(30,34),0).contains("перенесено");
  assert ScheduleChanges150.describe(a,a,0).isEmpty();
  assert ScheduleChanges150.describe(a,b,36).isEmpty();
  Arrays.fill(b,Schedule.UNKNOWN);assert ScheduleChanges150.describe(a,b,0).isEmpty();
  assert ScheduleChanges150.describe(a,cells(0,0),0).contains("скасовано");
  b=cells(28,32);b[31]=Schedule.UNKNOWN;assert ScheduleChanges150.describe(a,b,0).isEmpty();
 }
}
