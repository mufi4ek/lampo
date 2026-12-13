package ua.svitlo.app;

import java.util.*;
public final class AddressPreviewTest {
 public static void main(String[] args){
  int[] a=new int[48],b=new int[48];Arrays.fill(a,Schedule.ON);Arrays.fill(a,12,24,Schedule.OFF);
  List<AddressPreview.Interval> r=AddressPreview.intervals(a,b,20,true);assert r.size()==3;assert r.get(1).active&&r.get(1).start==12&&r.get(1).end==24;assert r.get(2).state==Schedule.ON;
  assert AddressPreview.intervals(a,b,20,false).isEmpty();
  assert AddressPreview.intervals(b,b,20,true).isEmpty();
  int[] partial=new int[48];Arrays.fill(partial,24,30,Schedule.ON);r=AddressPreview.cachedIntervals(partial,b,20,true);assert r.size()==1&&!r.get(0).active&&r.get(0).start==24;
  r=AddressPreview.cachedIntervals(a,b,20,false);assert r.size()==3;for(AddressPreview.Interval x:r)assert !x.active;
  Arrays.fill(b,Schedule.ON);r=AddressPreview.intervals(a,b,47,true);assert r.get(r.size()-1).end==96;
 }
}
