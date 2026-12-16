package ua.svitlo.app;
import java.time.*;
import java.util.*;
/** Most recent enabled local weekly event. No background alarms or location. */
final class AddressRules150 {
 static final class Rule {final String id,address;final int minute,days;Rule(String id,String address,int minute,int days){this.id=id;this.address=address;this.minute=minute;this.days=days;}}
 static final class Event {final Rule rule;final LocalDate date;Event(Rule rule,LocalDate date){this.rule=rule;this.date=date;}String key(){return rule.id+"|"+date+"|"+rule.minute;}}
 static Event latest(List<Rule> rules,LocalDateTime now){
  for(int offset=0;offset<=7;offset++){LocalDate date=now.toLocalDate().minusDays(offset);int bit=1<<(date.getDayOfWeek().getValue()-1);int limit=offset==0?now.getHour()*60+now.getMinute():1439;Rule best=null;
   for(Rule r:rules){if(r.minute<0||r.minute>limit||(r.days&bit)==0||r.address.isEmpty())continue;if(best==null||r.minute>best.minute||r.minute==best.minute&&r.id.compareTo(best.id)>0)best=r;}
   if(best!=null)return new Event(best,date);
  }return null;
 }
 private AddressRules150(){}
}
