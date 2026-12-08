package ua.svitlo.app;
import java.util.*;
final class ReminderRules {
 static final int MAX_LEADS=5,MAX_MINUTES=180;
 static int clamp(int value,int fallback){return value>=1&&value<=MAX_MINUTES?value:fallback;}
 static int[] normalize(Collection<Integer> values,int fallback){TreeSet<Integer> sorted=new TreeSet<>();for(Integer v:values)if(v!=null&&v>=1&&v<=MAX_MINUTES)sorted.add(v);if(sorted.isEmpty())sorted.add(clamp(fallback,15));return sorted.stream().limit(MAX_LEADS).mapToInt(Integer::intValue).toArray();}
 // Pick only the latest due reminder, never replay a burst of missed reminders.
 static int due(int[] leads,long remaining){if(remaining<=0)return 0;for(int lead:leads)if(remaining<=lead*60000L)return lead;return 0;}
 static boolean cancelled(int[] old,int[] current,int start,int end){if(start<0||end>old.length||end>current.length||start>=end)return false;for(int i=start;i<end;i++)if(old[i]!=Schedule.OFF||current[i]!=Schedule.ON)return false;return true;}
 static boolean published(int[] data){for(int state:data)if(state==Schedule.ON||state==Schedule.OFF||state==Schedule.MAYBE)return true;return false;}
 static boolean charge(int[] cells,int start,int minimumMinutes){int i=start;while(i<cells.length&&cells[i]==Schedule.OFF)i++;return (i-start)*30>=minimumMinutes;}
 private ReminderRules(){}
}
