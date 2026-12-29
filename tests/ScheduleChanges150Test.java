package ua.svitlo.app;
import java.util.*;
public final class ScheduleChanges150Test {
 static int[] cells(int a,int b){int[] x=new int[48];Arrays.fill(x,Schedule.ON);if(a<b)Arrays.fill(x,a,b,Schedule.OFF);return x;}
 static void expect(ScheduleChanges150.Change c,String title,String body){if(c==null||!c.title.equals(title)||!c.body.equals(body))throw new AssertionError(c==null?"null":c.title+" | "+c.body);}
 public static void main(String[] args){
  int[] a=cells(28,32),b=cells(28,36);
  expect(ScheduleChanges150.compare(a,b,0),"Відключення продовжено","Було: 14:00–16:00\nСтало: 14:00–18:00\nЗа графіком менше світла на 2 год");
  expect(ScheduleChanges150.compare(b,a,0),"Відключення скорочено","Було: 14:00–18:00\nСтало: 14:00–16:00\nЗа графіком більше світла на 2 год");
  expect(ScheduleChanges150.compare(a,cells(30,34),0),"Відключення перенесено","Було: 14:00–16:00\nСтало: 15:00–17:00");
  expect(ScheduleChanges150.compare(cells(46,48),cells(0,0),0),"Відключення скасовано","Світло за графіком: 23:00–00:00\nЗа графіком більше світла на 1 год");
  expect(ScheduleChanges150.compare(cells(0,0),cells(20,23),0),"Додано відключення","Без світла за графіком: 10:00–11:30\nЗа графіком менше світла на 1 год 30 хв");
  assert ScheduleChanges150.compare(a,a,0)==null;
  assert ScheduleChanges150.compare(a,b,36)==null;
  Arrays.fill(b,Schedule.UNKNOWN);assert ScheduleChanges150.compare(a,b,0)==null;
  b=cells(28,32);b[31]=Schedule.UNKNOWN;assert ScheduleChanges150.compare(a,b,0)==null;
  b=cells(28,32);b[31]=Schedule.MAYBE;expect(ScheduleChanges150.compare(a,b,0),"Уточнено графік","Змінено невизначені інтервали. Перевір графік.");
  b=cells(0,0);for(int i=20;i<30;i+=2)b[i]=Schedule.OFF;
  ScheduleChanges150.Change multi=ScheduleChanges150.compare(cells(0,0),b,0);
  assert multi.count==5&&multi.title.equals(ScheduleChanges150.GENERIC)&&multi.body.contains("І ще змін: 2");
  assert !multi.body.contains("Плановий час без світла");
  assert ScheduleChanges150.cancellationOnly(Arrays.asList(ScheduleChanges150.compare(a,cells(0,0),0)));
  assert !ScheduleChanges150.cancellationOnly(Arrays.asList(multi));
  String summary=ScheduleChanges150.daySummary(cells(28,32));
  assert summary.contains("Зі світлом: 22 год")&&summary.contains("Без світла: 2 год")&&summary.contains("14:00–16:00");
  int[] partial=cells(0,0);partial[0]=Schedule.UNKNOWN;partial[1]=Schedule.MAYBE;
  assert ScheduleChanges150.daySummary(partial).contains("Невідомо: 30 хв");
  assert ScheduleChanges150.daySummary(partial).contains("Можливі відключення: 30 хв");
 }
}
