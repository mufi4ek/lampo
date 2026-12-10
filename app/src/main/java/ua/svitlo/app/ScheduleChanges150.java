package ua.svitlo.app;
import java.util.*;
final class ScheduleChanges150 {
 static String range(int start,int end){return Schedule.time(start)+"–"+Schedule.time(end);}
 static boolean definite(int s){return s==Schedule.ON||s==Schedule.OFF;}
 static String describe(int[] a,int[] b,int from){
  if(a.length!=48||b.length!=48||from<0||from>=48)throw new IllegalArgumentException();
  ArrayList<String> notes=new ArrayList<>();int added=0,removed=0;
  for(int i=from;i<48;){if(a[i]==b[i]||!definite(a[i])||!definite(b[i])){i++;continue;}int end=i+1;while(end<48&&a[end]==a[i]&&b[end]==b[i])end++;boolean outage=b[i]==Schedule.OFF;int n=(end-i)*30;if(outage)added+=n;else removed+=n;
   boolean adjacentOld=i>0&&a[i-1]==Schedule.OFF&&b[i-1]==Schedule.OFF||end<48&&a[end]==Schedule.OFF&&b[end]==Schedule.OFF;
   boolean adjacentNew=i>0&&a[i-1]==Schedule.OFF&&b[i-1]==Schedule.OFF||end<48&&a[end]==Schedule.OFF&&b[end]==Schedule.OFF;
   notes.add((outage?(adjacentOld?"Відключення продовжено: ":"Додано відключення: "):(adjacentNew?"Відключення скорочено: ":"Відключення скасовано: "))+range(i,end));i=end;
  }
  if(notes.isEmpty()){for(int i=from;i<48;i++)if(a[i]!=b[i]&&a[i]!=Schedule.UNKNOWN&&b[i]!=Schedule.UNKNOWN)return "Змінено невизначені інтервали. Перевір графік.";return "";}
  int extra=notes.size()-3;if(extra>0){notes.subList(3,notes.size()).clear();notes.add("І ще змін: "+extra);}
  if(added!=removed)notes.add("Плановий час без світла: "+(added>removed?"+":"−")+Math.abs(added-removed)+" хв");
  return String.join("; ",notes);
 }
 private ScheduleChanges150(){}
}
