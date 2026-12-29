package ua.svitlo.app;
import java.time.*;
import java.util.Arrays;
public final class Autonomy133Test {
 public static void main(String[] args){
  int[] a=new int[48],b=new int[48];Arrays.fill(a,Schedule.ON);Arrays.fill(b,Schedule.ON);
  ZonedDateTime now=LocalDateTime.of(2026,12,15,10,15).atZone(Schedule.ZONE);
  a[20]=a[21]=Schedule.OFF;
  Autonomy133.Window w=Autonomy133.next(a,b,now);
  assert w.state==Autonomy133.State.COMPLETE&&w.ongoing&&Math.abs(w.hours()-.75)<1e-8;
  assert Math.abs(Autonomy133.margin(1,w)-.25)<1e-8;
  assert Autonomy133.margin(0,w)<0;
  a[20]=a[21]=Schedule.ON;a[24]=a[25]=Schedule.OFF;
  w=Autonomy133.next(a,b,now);assert !w.ongoing&&w.hours()==1;
  a[23]=Schedule.MAYBE;assert Autonomy133.next(a,b,now).state==Autonomy133.State.UNKNOWN;
  a[23]=Schedule.ON;a[26]=Schedule.UNKNOWN;w=Autonomy133.next(a,b,now);
  assert w.state==Autonomy133.State.PARTIAL&&Double.isNaN(Autonomy133.margin(3,w));
  Arrays.fill(a,Schedule.ON);Arrays.fill(b,Schedule.ON);a[47]=b[0]=Schedule.OFF;
  w=Autonomy133.next(a,b,now);assert w.state==Autonomy133.State.COMPLETE&&w.hours()==1;
  Arrays.fill(a,Schedule.ON);Arrays.fill(b,Schedule.ON);assert Autonomy133.next(a,b,now).state==Autonomy133.State.NO_OUTAGE;
  Arrays.fill(b,Schedule.UNKNOWN);assert Autonomy133.next(a,b,now).state==Autonomy133.State.UNKNOWN;
  a[47]=Schedule.OFF;assert Autonomy133.next(a,b,now).state==Autonomy133.State.PARTIAL;
  assert Autonomy133.next(new int[0],b,now).state==Autonomy133.State.UNKNOWN;
 }
}
