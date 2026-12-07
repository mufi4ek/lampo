package ua.svitlo.app;
import java.time.*;
import java.util.*;
final class Schedule {
 static final ZoneId ZONE=kyivZone();
 private static ZoneId kyivZone(){try{return ZoneId.of("Europe/Kyiv");}catch(DateTimeException e){return ZoneId.of("Europe/Kiev");}}
 static final int UNKNOWN=0, ON=1, OFF=2, MAYBE=3;
 static int half(String s,int h){if(h<0||h>1||s==null)return UNKNOWN;if(s.length()==3&&s.charAt(0)=='s'&&s.charAt(1)>='0'&&s.charAt(1)<='3'&&s.charAt(2)>='0'&&s.charAt(2)<='3')return s.charAt(h+1)-'0';switch(s){case "yes":return ON;case "no":return OFF;case "maybe":return MAYBE;case "first":return h==0?OFF:ON;case "second":return h==1?OFF:ON;case "mfirst":return h==0?MAYBE:ON;case "msecond":return h==1?MAYBE:ON;default:return UNKNOWN;}}
 static String transition(int previous,int state){if(state==OFF&&previous!=OFF&&previous!=UNKNOWN)return "before";if(state==ON&&previous==OFF)return "restore";return "";}
 static String time(int i){return String.format(Locale.ROOT,"%02d:%02d",i/2,i%2*30);}
 static String name(int i){return i==ON?"Світло за графіком":i==OFF?"Відключення":i==MAYBE?"Можливе відключення":"Немає даних";}
 static LocalDate day(String stamp){return Instant.ofEpochSecond(Long.parseLong(stamp)).atZone(ZONE).toLocalDate();}
}
