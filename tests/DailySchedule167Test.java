package ua.svitlo.app;
import java.util.*;
public final class DailySchedule167Test {
 public static void main(String[] args){int[] a=new int[48],b=new int[48];Arrays.fill(b,Schedule.ON);Arrays.fill(a,8,16,Schedule.OFF);Arrays.fill(a,16,18,Schedule.ON);Arrays.fill(b,16,22,Schedule.OFF);Arrays.fill(a,22,23,Schedule.MAYBE);assert DailySchedule167.runs(b).size()==3;List<int[]> c=DailySchedule167.changes(a,b);assert c.size()==3;assert Arrays.equals(c.get(0),new int[]{8,16,Schedule.OFF,Schedule.ON});assert Arrays.equals(c.get(1),new int[]{16,18,Schedule.ON,Schedule.OFF});assert c.get(2)[2]==Schedule.MAYBE;Arrays.fill(b,Schedule.UNKNOWN);assert DailySchedule167.changes(a,b).isEmpty();System.out.println("DailySchedule167 OK");}
}
