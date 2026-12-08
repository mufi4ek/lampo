package ua.svitlo.app;

import java.util.ArrayList;
import java.util.List;

/** Previous, active and next contiguous intervals for an address card. */
final class AddressPreview {
 static final class Interval {
  final int start,end,state; final boolean active;
  Interval(int start,int end,int state,boolean active){this.start=start;this.end=end;this.state=state;this.active=active;}
 }
 static List<Interval> intervals(int[] today,int[] tomorrow,int at,boolean current){
  if(today.length!=48||tomorrow.length!=48||at<0||at>=48)throw new IllegalArgumentException();
  int[] all=new int[96];System.arraycopy(today,0,all,0,48);System.arraycopy(tomorrow,0,all,48,48);
  List<Interval> rows=new ArrayList<>();if(!current||all[at]==Schedule.UNKNOWN)return rows;
  int start=at,end=at+1;while(start>0&&all[start-1]==all[at])start--;
  while(end<96&&all[end]==all[at])end++;
  if(start>0){int prev=start-1;while(prev>0&&all[prev-1]==all[start-1])prev--;rows.add(new Interval(prev,start,all[start-1],false));}
  rows.add(new Interval(start,end,all[at],true));
  if(end<96&&all[end]!=Schedule.UNKNOWN){int next=end+1;while(next<96&&all[next]==all[end])next++;rows.add(new Interval(end,next,all[end],false));}
  return rows;
 }
 private AddressPreview(){}
}
