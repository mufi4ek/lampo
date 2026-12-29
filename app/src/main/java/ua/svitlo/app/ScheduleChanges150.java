package ua.svitlo.app;
import java.util.*;
/** Compare published half-hours only. Never infer changes from missing cells. */
final class ScheduleChanges150 {
 static final String GENERIC="Графік змінився";
 static final class Change {
  final String title,body,details;
  final int count;
  Change(String title,String body,String details,int count){this.title=title;this.body=body;this.details=details;this.count=count;}
 }
 static String time(int slot){return slot==48?"00:00":Schedule.time(slot);}
 static String range(int start,int end){return time(start)+"–"+time(end);}
 static boolean definite(int s){return s==Schedule.ON||s==Schedule.OFF;}
 private static List<int[]> runs(int[] cells,int start,int end){
  List<int[]> out=new ArrayList<>();for(int i=start;i<end;){if(cells[i]!=Schedule.OFF){i++;continue;}int j=i+1;while(j<end&&cells[j]==Schedule.OFF)j++;out.add(new int[]{i,j});i=j;}return out;
 }
 private static String ranges(List<int[]> items){ArrayList<String> out=new ArrayList<>();for(int[] r:items)out.add(range(r[0],r[1]));return String.join(", ",out);}
 static String duration(int minutes){int h=minutes/60,m=minutes%60;return h==0?m+" хв":h+" год"+(m==0?"":" "+m+" хв");}
 static Change compare(int[] a,int[] b,int from){
  if(a.length!=48||b.length!=48||from<0||from>48)throw new IllegalArgumentException();
  ArrayList<String> titles=new ArrayList<>(),bodies=new ArrayList<>();int added=0,removed=0;boolean uncertain=false;
  for(int i=from;i<48;i++){if(a[i]==b[i])continue;if(definite(a[i])&&definite(b[i])){if(b[i]==Schedule.OFF)added+=30;else removed+=30;}else if(a[i]!=Schedule.UNKNOWN&&b[i]!=Schedule.UNKNOWN)uncertain=true;}
  for(int i=0;i<48;){
   if(!definite(a[i])||!definite(b[i])||(a[i]!=Schedule.OFF&&b[i]!=Schedule.OFF)){i++;continue;}
   int j=i+1;while(j<48&&definite(a[j])&&definite(b[j])&&(a[j]==Schedule.OFF||b[j]==Schedule.OFF))j++;
   boolean changed=false;for(int k=Math.max(i,from);k<j;k++)if(a[k]!=b[k])changed=true;
   if(changed){
    List<int[]> before=runs(a,i,j),after=runs(b,i,j);
    boolean incomplete=(i>0&&(!definite(a[i-1])||!definite(b[i-1])))||(j<48&&(!definite(a[j])||!definite(b[j])));
    String title="Час відключення змінено";
    if(incomplete)title="Змінено відомі інтервали";
    else if(before.isEmpty())title="Додано відключення";
    else if(after.isEmpty())title="Відключення скасовано";
    else if(before.size()==1&&after.size()==1){
     int[] x=before.get(0),y=after.get(0);
     if(y[0]<=x[0]&&y[1]>=x[1])title="Відключення продовжено";
     else if(y[0]>=x[0]&&y[1]<=x[1])title="Відключення скорочено";
     else if(y[1]-y[0]==x[1]-x[0])title="Відключення перенесено";
    }
    String body;
    if(before.isEmpty())body="Без світла за графіком: "+ranges(after);
    else if(after.isEmpty())body="Світло за графіком: "+ranges(before);
    else body="Було: "+ranges(before)+"\nСтало: "+ranges(after);
    titles.add(title);bodies.add(body);
   }
   i=j;
  }
  if(uncertain){titles.add("Уточнено графік");bodies.add("Змінено невизначені інтервали. Перевір графік.");}
  if(titles.isEmpty())return null;
  int count=titles.size();
  ArrayList<String> lines=new ArrayList<>();
  for(int i=0;i<Math.min(count,3);i++)lines.add(titles.get(i)+"\n"+bodies.get(i));
  if(count>3)lines.add("І ще змін: "+(count-3));
  String delta=added==removed?"":"За графіком "+(added>removed?"менше":"більше")+" світла на "+duration(Math.abs(added-removed));
  String details=String.join("\n\n",lines);
  String body=count==1?bodies.get(0):details;
  if(!delta.isEmpty()){body+="\n"+delta;details+="\n"+delta;}
  return new Change(count==1?titles.get(0):GENERIC,body,details,count);
 }
 static boolean cancellationOnly(List<Change> changes){
  if(changes.isEmpty())return false;
  for(Change c:changes)if(!"Відключення скасовано".equals(c.title))return false;
  return true;
 }
 static String daySummary(int[] cells){
  if(cells.length!=48)throw new IllegalArgumentException();
  int on=0,off=0,maybe=0,unknown=0;for(int c:cells){if(c==Schedule.ON)on++;else if(c==Schedule.OFF)off++;else if(c==Schedule.MAYBE)maybe++;else unknown++;}
  String result="Зі світлом: "+duration(on*30)+" · Без світла: "+duration(off*30);
  if(maybe>0)result+="\nМожливі відключення: "+duration(maybe*30);
  if(unknown>0)result+="\nНевідомо: "+duration(unknown*30);
  List<int[]> outages=runs(cells,0,48);
  if(!outages.isEmpty())result+="\nБез світла: "+ranges(outages.subList(0,Math.min(3,outages.size())))+(outages.size()>3?" · ще "+(outages.size()-3):"");
  return result;
 }
 static String describe(int[] a,int[] b,int from){Change c=compare(a,b,from);return c==null?"":c.details;}
 private ScheduleChanges150(){}
}
