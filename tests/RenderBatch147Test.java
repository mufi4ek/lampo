package ua.svitlo.app;
import java.util.*;
public final class RenderBatch147Test {
 public static void main(String[] args){
  RenderBatch147 b=new RenderBatch147();
  assert !b.add(null)&&!b.add("");
  assert b.add("kyiv");assert !b.add("kyiv");assert !b.add("lviv");
  Set<String> keys=b.drain();assert keys.size()==2&&keys.contains("kyiv")&&keys.contains("lviv");
  assert RenderBatch147.affectsHome(keys,"kyiv",false);
  assert !RenderBatch147.affectsHome(keys,"odesa",false);
  assert RenderBatch147.affectsHome(keys,"odesa",true);
  assert b.drain().isEmpty();
  assert b.add("odesa");b.clear();assert b.drain().isEmpty();
  assert !RenderBatch147.affectsHome(b.drain(),"kyiv",true);
  assert b.add("kyiv");assert b.drain().size()==1;assert keys.size()==2;
 }
}
