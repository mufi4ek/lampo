package ua.svitlo.app;

import java.util.*;
public final class AddressPreviewTest {
 public static void main(String[] args){
  int[] a=new int[48],b=new int[48];Arrays.fill(a,Schedule.ON);Arrays.fill(a,12,24,Schedule.OFF);
  List<AddressPreview.Interval> r=AddressPreview.intervals(a,b,20,true);assert r.size()==3;assert r.get(1).active&&r.get(1).start==12&&r.get(1).end==24;assert r.get(2).state==Schedule.ON;
  assert AddressPreview.intervals(a,b,20,false).isEmpty();
  assert AddressPreview.intervals(b,b,20,true).isEmpty();
  Arrays.fill(b,Schedule.ON);r=AddressPreview.intervals(a,b,47,true);assert r.get(r.size()-1).end==96;
 }
}
