package ua.svitlo.app;
import java.util.*;
/** Ordered observations of one published daily subgroup plan, independent of Android. */
final class ScheduleRevision143 {
 static final int MAX_ITEMS=180;
 static final long RETENTION=30L*86400000;
 static boolean newer(long publication,long checked,long oldPublication,long oldChecked){
  return publication>0&&checked>0&&(publication>oldPublication||publication==oldPublication&&checked>oldChecked);
 }
 static boolean expired(long observed,long now){return observed<=0||observed>now+300000||now-observed>=RETENTION;}
 static String encode(int[] cells){
  if(cells==null||cells.length!=48)throw new IllegalArgumentException("48 cells required");
  StringBuilder b=new StringBuilder(48);for(int v:cells){if(v<0||v>3)throw new IllegalArgumentException("Invalid cell");b.append(v);}return b.toString();
 }
 static int[] decode(String s){
  if(s==null||s.length()!=48)return null;int[] a=new int[48];
  for(int i=0;i<48;i++){int v=s.charAt(i)-'0';if(v<0||v>3)return null;a[i]=v;}return a;
 }
 static final class Change {
  final String before,after,title,body;
  final int gained,lost;
  final boolean uncertain;
  Change(String a,String b,ScheduleChanges150.Change c,int gained,int lost){before=a;after=b;title=c.title;body=c.body;this.gained=gained;this.lost=lost;boolean u=false;for(Interval r:intervals(a,b))if(r.before==Schedule.MAYBE||r.after==Schedule.MAYBE)u=true;uncertain=u;}
 }
 static Change compare(String before,String after){
  int[] a=decode(before),b=decode(after);if(a==null||b==null)return null;
  ScheduleChanges150.Change c=ScheduleChanges150.compare(a,b,0);if(c==null)return null;
  int gained=0,lost=0;for(int i=0;i<48;i++){if(a[i]==Schedule.OFF&&b[i]==Schedule.ON)gained+=30;else if(a[i]==Schedule.ON&&b[i]==Schedule.OFF)lost+=30;}
  return new Change(before,after,c,gained,lost);
 }
 /** Group only consecutive, comparable cells with the same before/after states. */
 static final class Interval {
  final int start,end,before,after;
  Interval(int start,int end,int before,int after){this.start=start;this.end=end;this.before=before;this.after=after;}
  String time(){return ScheduleChanges150.range(start,end);}
  int minutes(){return (end-start)*30;}
 }
 static List<Interval> intervals(String before,String after){
  int[] a=decode(before),b=decode(after);List<Interval> out=new ArrayList<>();
  if(a==null||b==null)return out;
  for(int i=0;i<48;){
   if(a[i]==Schedule.UNKNOWN||b[i]==Schedule.UNKNOWN||a[i]==b[i]){i++;continue;}
   int j=i+1;while(j<48&&a[j]==a[i]&&b[j]==b[i])j++;
   out.add(new Interval(i,j,a[i],b[i]));i=j;
  }
  return out;
 }
 static boolean matches(Change c,String filter){return c!=null&&( "all".equals(filter)||"gained".equals(filter)&&c.gained>0||"lost".equals(filter)&&c.lost>0||"uncertain".equals(filter)&&c.uncertain);}
 private ScheduleRevision143(){}
}
