package ua.svitlo.app;
import java.time.*;
import java.util.*;
public final class WidgetPlannerTest {
 public static void main(String[] args){
  WidgetLayoutBudget tiny=new WidgetLayoutBudget(55,65,1,false);assert tiny.rows==0&&!tiny.actions;WidgetLayoutBudget wide=new WidgetLayoutBudget(230,130,1,true);assert wide.rows==3;WidgetLayoutBudget tall=new WidgetLayoutBudget(145,220,1,false);assert tall.header&&tall.rows>=2;WidgetLayoutBudget large=new WidgetLayoutBudget(240,250,1,false);assert large.rows>=3;assert new WidgetLayoutBudget(145,220,1.8f,false).rows<=tall.rows;
  int[] today=new int[48],tomorrow=new int[48];Arrays.fill(today,Schedule.ON);Arrays.fill(today,12,24,Schedule.OFF);
  List<WidgetIntervals.Row> rows=WidgetIntervals.rows(today,tomorrow,20,3,false);assert rows.size()==3;assert rows.get(1).active;assert rows.get(1).start==12&&rows.get(1).end==24;
  rows=WidgetIntervals.rows(today,tomorrow,47,2,false);assert rows.stream().anyMatch(r->r.active);assert rows.get(rows.size()-1).end==48;
  int[] alternating=new int[48];for(int i=0;i<48;i++)alternating[i]=i%2==0?Schedule.ON:Schedule.OFF;rows=WidgetIntervals.rows(alternating,tomorrow,35,3,true);assert rows.size()==3&&rows.stream().anyMatch(r->r.active);
  int[] x=new int[96],y=new int[96];Arrays.fill(x,20,30,Schedule.ON);Arrays.fill(y,22,28,Schedule.ON);
  ZonedDateTime now=LocalDate.of(2026,12,8).atTime(11,10).atZone(Schedule.ZONE);
  List<PowerPlanner.Window> w=PowerPlanner.find(Arrays.asList(x,y),now,60);assert w.size()==1;assert w.get(0).start.equals(now);assert w.get(0).end.getHour()==14;
  assert PowerPlanner.find(Arrays.asList(x,y),now,180).isEmpty();
  Arrays.fill(y,Schedule.UNKNOWN);assert PowerPlanner.find(Arrays.asList(x,y),now,15).isEmpty();
  Arrays.fill(x,Schedule.OFF);Arrays.fill(x,46,52,Schedule.ON);w=PowerPlanner.find(Collections.singletonList(x),now,120);assert w.size()==1;assert w.get(0).end.toLocalDate().equals(now.toLocalDate().plusDays(1));
  int[] remaining=new int[48];Arrays.fill(remaining,Schedule.OFF);Arrays.fill(remaining,22,24,Schedule.ON);remaining[24]=Schedule.UNKNOWN;remaining[25]=Schedule.MAYBE;long[] sums=PowerPlanner.remainingToday(remaining,now);assert sums[Schedule.ON]==50*60;assert sums[Schedule.UNKNOWN]==30*60;assert sums[Schedule.MAYBE]==30*60;assert Arrays.stream(sums).sum()==770*60;Arrays.fill(remaining,Schedule.UNKNOWN);assert PowerPlanner.remainingToday(remaining,now)[Schedule.UNKNOWN]==770*60;for(LocalDate dst:Arrays.asList(LocalDate.of(2026,3,29),LocalDate.of(2026,10,25))){Arrays.fill(remaining,Schedule.ON);long[] d=PowerPlanner.remainingToday(remaining,dst.atStartOfDay(Schedule.ZONE));assert d[Schedule.UNKNOWN]>0;assert Arrays.stream(d).sum()==Duration.between(dst.atStartOfDay(Schedule.ZONE),dst.plusDays(1).atStartOfDay(Schedule.ZONE)).getSeconds();}
 }
}
