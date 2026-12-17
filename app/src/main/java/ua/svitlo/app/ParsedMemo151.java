package ua.svitlo.app;

import java.util.*;
import java.util.function.Function;

/** UI-thread owned, bounded memo of decoded persisted values.
 * The source string, not a separate timestamp, is the version key.
 * A missing or invalid source replaces any older decoded value.
 */
final class ParsedMemo151<T> {
 private static final class Entry<T> {
  final String raw;final T value;final long weight;
  Entry(String raw,T value){this.raw=raw;this.value=value;weight=128L+raw.length()*12L;}
 }
 private final LinkedHashMap<String,Entry<T>> entries=new LinkedHashMap<>(8,.75f,true);
 private final int maxEntries;private final long maxWeight;
 private long weight;
 ParsedMemo151(int maxEntries,long maxWeight){
  if(maxEntries<1||maxWeight<1)throw new IllegalArgumentException();
  this.maxEntries=maxEntries;this.maxWeight=maxWeight;
 }
 T get(String key,String raw,Function<String,T> decode){
  if(raw==null||raw.isEmpty()){remove(key);return null;}
  Entry<T> hit=entries.get(key);
  if(hit!=null&&hit.raw.equals(raw))return hit.value;
  remove(key);
  T value=decode.apply(raw);
  Entry<T> entry=new Entry<>(raw,value);
  if(entry.weight>maxWeight)return value;
  entries.put(key,entry);weight+=entry.weight;
  while(entries.size()>maxEntries||weight>maxWeight)remove(entries.keySet().iterator().next());
  return value;
 }
 void remove(String key){Entry<T> e=entries.remove(key);if(e!=null)weight-=e.weight;}
 void clear(){entries.clear();weight=0;}
 int size(){return entries.size();}
 long weight(){return weight;}
}
