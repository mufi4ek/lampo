package ua.svitlo.app;
import java.util.*;
/** Bounded, short-lived cache; callers supply a monotonic clock. */
final class FetchMemo146 {
 static final long SUCCESS_MS=10000,ERROR_MS=5000;
 static final class Entry {
  final String json,etag;final long checked,completed;final int status;
  Entry(String json,String etag,long checked,long completed,int status){this.json=json;this.etag=etag;this.checked=checked;this.completed=completed;this.status=status;}
  long weight(){return 2L*(json.length()+etag.length())+128;}
  boolean fresh(long now){return RefreshPolicy132.reuse(completed,now,status==0?SUCCESS_MS:ERROR_MS);}
 }
 private final int maxEntries;private final long maxWeight;
 private final LinkedHashMap<String,Entry> entries=new LinkedHashMap<>(16,0.75f,true);
 private long weight;
 FetchMemo146(int maxEntries,long maxWeight){if(maxEntries<1||maxWeight<1)throw new IllegalArgumentException();this.maxEntries=maxEntries;this.maxWeight=maxWeight;}
 static boolean shareError(int status){return status==429||status>=500&&status<=599;}
 synchronized Entry get(String key,long now){
  prune(now);return entries.get(key);
 }
 synchronized void success(String key,String json,String etag,long checked,long now){put(key,new Entry(json,etag,checked,now,0),now);}
 synchronized void failure(String key,int status,long now){if(shareError(status))put(key,new Entry("","",0,now,status),now);}
 private void put(String key,Entry item,long now){
  prune(now);Entry prior=entries.remove(key);if(prior!=null)weight-=prior.weight();
  if(item.weight()>maxWeight)return;
  entries.put(key,item);weight+=item.weight();
  Iterator<Entry> it=entries.values().iterator();
  while(entries.size()>maxEntries||weight>maxWeight){weight-=it.next().weight();it.remove();}
 }
 private void prune(long now){Iterator<Entry> it=entries.values().iterator();while(it.hasNext()){Entry e=it.next();if(!e.fresh(now)){weight-=e.weight();it.remove();}}}
 synchronized long weight(){return weight;}
 synchronized int size(){return entries.size();}
 private FetchMemo146(){this(1,128);}
}
