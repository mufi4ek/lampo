package ua.svitlo.app;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
public final class DiffMemo159Test {
 public static void main(String[] args){
  DiffMemo159 m=new DiffMemo159();AtomicInteger parses=new AtomicInteger();
  int[] current=new int[48];Arrays.fill(current,1);
  java.util.function.Function<String,Map<String,DiffMemo159.Row>> parser=s->{parses.incrementAndGet();return Collections.singletonMap("day",new DiffMemo159.Row(s.repeat(48),"1".repeat(48),200));};
  int[] first=m.previous("region","2","day",current,100,parser);assert first[0]==2;
  first[0]=3;assert m.previous("region",new String("2"),"day",current,101,parser)[0]==2;
  assert parses.get()==1;
  assert m.previous("region","2","day",current,200,parser)[0]==0;
  assert parses.get()==1;
  current[0]=3;assert m.previous("region","2","day",current,150,parser)[0]==0;
  current[0]=1;assert m.previous("region","3","day",current,150,parser)[0]==3;
  assert parses.get()==2;
  assert m.previous("region","","day",current,150,parser)[0]==0;
  m.clear();assert m.previous("region","2","day",current,150,parser)[0]==2;assert parses.get()==3;
  System.out.println("Diff memo tests passed");
 }
}
