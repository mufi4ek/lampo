package ua.svitlo.app;
import java.util.*;
/** Layout-independent interval selection; never invent unpublished data. */
final class WidgetIntervals {
 static final class Row {final int start,end,state;final boolean active;Row(int a,int b,int s,boolean active){start=a;end=b;state=s;this.active=active;}}
 static List<Row> rows(int[] today,int[] tomorrow,int at,int limit,boolean full){
  if(today.length!=48||tomorrow.length!=48||at<0||at>=48||limit<1)throw new IllegalArgumentException();
  int[] cells=Arrays.copyOf(today,full?48:96);if(!full)System.arraycopy(tomorrow,0,cells,48,48);
  List<Row> all=new ArrayList<>();int active=-1;
  for(int i=0;i<cells.length;){int j=i+1;while(j<cells.length&&cells[j]==cells[i])j++;if(!full&&i>=48&&cells[i]==Schedule.UNKNOWN)break;boolean current=i<=at&&at<j;if(current)active=all.size();all.add(new Row(i,j,cells[i],current));i=j;}
  if(all.size()<=limit)return all;
  int start=full?Math.max(0,Math.min(active,all.size()-limit)):Math.max(0,Math.min(active-1,all.size()-limit));
  return new ArrayList<>(all.subList(start,start+limit));
 }
 private WidgetIntervals(){}
}
