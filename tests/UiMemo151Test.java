package ua.svitlo.app;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

public final class UiMemo151Test {
 public static void main(String[] args){
  AtomicInteger calls=new AtomicInteger();
  ParsedMemo151<String> memo=new ParsedMemo151<>(2,4096);
  java.util.function.Function<String,String> decode=raw->{calls.incrementAndGet();return raw.equals("bad")?null:raw.toUpperCase(java.util.Locale.ROOT);};
  assert "A".equals(memo.get("city","a",decode));
  assert "A".equals(memo.get("city",new String("a"),decode));
  assert calls.get()==1;
  assert "B".equals(memo.get("city","b",decode));
  assert calls.get()==2;
  assert memo.get("city","bad",decode)==null;
  assert memo.get("city","bad",decode)==null;
  assert calls.get()==3;
  assert memo.get("city","",decode)==null;
  assert memo.size()==0;
  memo.get("a","a",decode);memo.get("b","b",decode);memo.get("a","a",decode);memo.get("c","c",decode);
  int before=calls.get();memo.get("a","a",decode);assert calls.get()==before;
  memo.get("b","b",decode);assert calls.get()==before+1;
  assert memo.size()==2;
  memo.clear();assert memo.size()==0&&memo.weight()==0;
  ParsedMemo151<String> tiny=new ParsedMemo151<>(8,128);
  assert "X".equals(tiny.get("a","x",decode));assert tiny.size()==0;

  SlotMemo151 slots=new SlotMemo151();
  Object source=new Object();LocalDate day=LocalDate.of(2026,12,17);
  AtomicInteger count=new AtomicInteger();
  java.util.function.Supplier<int[]> load=()->{count.incrementAndGet();return new int[]{1,2};};
  int[] first=slots.get(source,"GPV1",day,load);first[0]=99;
  assert slots.get(source,"GPV1",day,load)[0]==1;
  assert count.get()==1;
  slots.get(source,"GPV2",day,load);assert count.get()==2;
  Object next=new Object();slots.get(next,"GPV2",day,load);assert count.get()==3;
  for(int i=1;i<=5;i++)slots.get(next,"GPV2",day.plusDays(i),load);
  assert slots.size()==4;
  slots.clear();assert slots.size()==0;
  slots.get(next,"GPV2",day,load);assert count.get()==9;
  System.out.println("UI memo tests passed");
 }
}
