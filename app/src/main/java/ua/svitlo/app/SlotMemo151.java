package ua.svitlo.app;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Supplier;

/** Small UI-thread cache of schedule slots for one immutable snapshot/group.
 * Clone on entry and return so visual consumers cannot corrupt cached slots.
 */
final class SlotMemo151 {
 private Object snapshot;
 private String group;
 private final LinkedHashMap<LocalDate,int[]> days=new LinkedHashMap<>(4,.75f,true);
 int[] get(Object source,String selected,LocalDate day,Supplier<int[]> decode){
  if(snapshot!=source||!Objects.equals(group,selected)){clear();snapshot=source;group=selected;}
  int[] value=days.get(day);
  if(value==null){
   value=decode.get().clone();days.put(day,value);
   if(days.size()>4)days.remove(days.keySet().iterator().next());
  }
  return value.clone();
 }
 void clear(){days.clear();snapshot=null;group=null;}
 int size(){return days.size();}
}
