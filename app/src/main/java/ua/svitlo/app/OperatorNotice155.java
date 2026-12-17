package ua.svitlo.app;
import java.util.*;
import java.util.regex.Pattern;
/** Presentation only: keep raw operator notice for suspension and schedule checks. */
final class OperatorNotice155 {
 private static final Pattern PROMO=Pattern.compile("viber|telegram|чат[\\s‑–—-]*бот",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 private static final Pattern GENERIC=Pattern.compile("^ми проводимо технічні роботи,?\\s*деякі сервіси тимчасово недоступні[.!]?\\s*повідомляйте про відсутність світла в чат[\\s‑–—-]*боті viber або telegram[.!]?$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 private static final Pattern CRITICAL=Pattern.compile("аварійн|екстрен|графік|відключен[н]?я (?:до|з |скасовано|продовжено)|небезпек",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
 static String visible(String raw,boolean suspended){
  String t=raw==null?"":raw.trim();if(t.isEmpty()||!PROMO.matcher(t).find())return t;
  if(!suspended&&GENERIC.matcher(t).matches())return "";
  List<String> kept=new ArrayList<>();boolean lostCritical=false;
  for(String sentence:t.split("(?<=[.!?])\\s+|\\n+")){
   if(!PROMO.matcher(sentence).find()){if(!sentence.trim().isEmpty())kept.add(sentence.trim());}
   else if(CRITICAL.matcher(sentence).find())lostCritical=true;
  }
  if(lostCritical||(suspended&&kept.isEmpty()))kept.add("Важливе повідомлення оператора. Перевір актуальність графіка.");
  return String.join(" ",kept);
 }
 private OperatorNotice155(){}
}
