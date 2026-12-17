package ua.svitlo.app;
import java.util.*;
/** Cache parsed immutable diff rows, keyed by source string; callers get new arrays. */
final class DiffMemo159 {
 static final class Row {
  final String before,after;final long expires;
  Row(String before,String after,long expires){this.before=before;this.after=after;this.expires=expires;}
  int[] previous(int[] current,long now){
   int[] out=new int[48];
   if(expires<=now||before.length()!=48||after.length()!=48||current==null||current.length!=48)return out;
   for(int i=0;i<48;i++){int v=before.charAt(i)-'0';if(v>=1&&v<=3&&after.charAt(i)-'0'==current[i]&&v!=current[i])out[i]=v;}
   return out;
  }
 }
 private final ParsedMemo151<Map<String,Row>> memo=new ParsedMemo151<>(8,2*1024*1024);
 synchronized int[] previous(String region,String raw,String key,int[] current,long now,java.util.function.Function<String,Map<String,Row>> parser){
  Map<String,Row> rows=memo.get(region,raw,parser);
  Row row=rows==null?null:rows.get(key);
  return row==null?new int[48]:row.previous(current,now);
 }
 synchronized void clear(){memo.clear();}
}
