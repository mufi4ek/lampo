package ua.svitlo.app;
import java.util.*;
/** Main-thread batch of schedule notifications; no delayed work or Android references. */
final class RenderBatch147 {
 private final LinkedHashSet<String> regions=new LinkedHashSet<>();
 boolean add(String region){
  if(region==null||region.isEmpty())return false;
  boolean first=regions.isEmpty();regions.add(region);return first;
 }
 Set<String> drain(){Set<String> result=new LinkedHashSet<>(regions);regions.clear();return result;}
 void clear(){regions.clear();}
 static boolean affectsHome(Set<String> regions,String selected,boolean overview){
  return !regions.isEmpty()&&(overview||regions.contains(selected));
 }
}
