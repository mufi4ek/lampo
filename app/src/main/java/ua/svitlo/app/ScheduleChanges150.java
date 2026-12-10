package ua.svitlo.app;
import java.util.*;
/** Compare published half-hours only. Never infer changes from missing cells. */
final class ScheduleChanges150 {
 static String range(int start,int end){return Schedule.time(start)+"–"+Schedule.time(end);}
 static boolean definite(int s){return s==Schedule.ON||s==Schedule.OFF;}
 private static List<int[]> runs(int[] cells,int start,int end){
  List<int[]> out=new ArrayList<>();for(int i=start;i<end;){if(cells[i]!=Schedule.OFF){i++;continue;}int j=i+1;while(j<end&&cells[j]==Schedule.OFF)j++;out.add(new int[]{i,j});i=j;}return out;
 }
 private static String ranges(List<int[]> items){ArrayList<String> out=new ArrayList<>();for(int[] r:items)out.add(range(r[0],r[1]));return out.isEmpty()?"Світло за графіком":String.join(", ",out);}
 static String describe(int[] a,int[] b,int from){
  if(a.length!=48||b.length!=48||from<0||from>48)throw new IllegalArgumentException();
  ArrayList<String> notes=new ArrayList<>();int added=0,removed=0;boolean uncertain=false;
  for(int i=from;i<48;i++){if(a[i]==b[i])continue;if(definite(a[i])&&definite(b[i])){if(b[i]==Schedule.OFF)added+=30;else removed+=30;}else if(a[i]!=Schedule.UNKNOWN&&b[i]!=Schedule.UNKNOWN)uncertain=true;}
  for(int i=0;i<48;){
   if(!definite(a[i])||!definite(b[i])||(a[i]!=Schedule.OFF&&b[i]!=Schedule.OFF)){i++;continue;}
   int j=i+1;while(j<48&&definite(a[j])&&definite(b[j])&&(a[j]==Schedule.OFF||b[j]==Schedule.OFF))j++;
   boolean changed=false;for(int k=Math.max(i,from);k<j;k++)if(a[k]!=b[k])changed=true;
   if(changed){
    List<int[]> before=runs(a,i,j),after=runs(b,i,j);
    boolean incomplete=(i>0&&(!definite(a[i-1])||!definite(b[i-1])))||(j<48&&(!definite(a[j])||!definite(b[j])));
    String title="Час відключення змінено";
    if(incomplete){title="Змінено відомі інтервали";}
    else if(before.isEmpty())title="Додано відключення";
    else if(after.isEmpty())title="Відключення скасовано";
    else if(before.size()==1&&after.size()==1){
     int[] x=before.get(0),y=after.get(0);
     if(y[0]<=x[0]&&y[1]>=x[1])title="Відключення продовжено";
     else if(y[0]>=x[0]&&y[1]<=x[1])title="Відключення скорочено";
     else if(y[1]-y[0]==x[1]-x[0])title="Відключення перенесено";
    }
    notes.add(title+": було "+ranges(before)+"; стало "+ranges(after));
   }
   i=j;
  }
  if(uncertain)notes.add("Змінено невизначені інтервали. Перевір графік.");
  if(notes.isEmpty())return "";
  int extra=notes.size()-3;if(extra>0){notes.subList(3,notes.size()).clear();notes.add("І ще змін: "+extra);}
  if(added!=removed)notes.add("Плановий час без світла: "+(added>removed?"+":"−")+Math.abs(added-removed)+" хв");
  return String.join("; ",notes);
 }
 private ScheduleChanges150(){}
}
