package ua.svitlo.app;
import java.util.*;
/** Small manually reviewed third-party sample. Never operator verification. */
final class AddressHints172 {
 static final String RECENT="https://bezsvitla.com.ua/kyivska-oblast/tetiiv/vul-kyivska";
 static final String OLD=RECENT+"/grafik-na-2026-10-21";
 static final String OPERATOR="https://www.dtek-krem.com.ua/ua/shutdowns";
 static final class Hint {final String recent,old;Hint(String recent,String old){this.recent=recent;this.old=old;}}
 static Hint find(String region,String city,String street,String house){
  if(!"kyiv-region".equals(region)||!StreetAliases169.key(city).replaceFirst("^(м\\.\\s*|місто )","").equals("тетіїв")||!StreetAliases169.key(street).equals("вул. київська"))return null;
  String h=house==null?"":house.trim();
  if(Arrays.asList("3","5","7","8","10","12","14","16","18","20","22","24").contains(h))return new Hint("6.1","6.1");
  if(Arrays.asList("2","6","13","19","21").contains(h))return new Hint("6.1","6.2");
  if("27".equals(h))return new Hint("6.1 / 6.2","6.2");
  return null;
 }
 private AddressHints172(){}
}
