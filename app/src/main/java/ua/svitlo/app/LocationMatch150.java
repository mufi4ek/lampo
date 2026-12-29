package ua.svitlo.app;
import java.util.Locale;
final class LocationMatch150 {
 static String norm(String s){return s==null?"":s.toLowerCase(Locale.ROOT).trim().replaceAll("[’ʼ‘`']", "").replaceAll("\\s+"," ");}
 static String street(String s){return AddressSearch.normalize(s==null?"":s);}
 static String house(String s){return norm(s).replaceAll("\\s+","");}
 static boolean complete(String admin,String city,String street,String house){return !norm(admin).isEmpty()&&!norm(city).isEmpty()&&!street(street).isEmpty()&&!house(house).isEmpty();}
 static String key(String admin,String city,String street,String house){return norm(admin)+"|"+norm(city)+"|"+street(street)+"|"+house(house);}
 static boolean matches(String admin,String city,String road,String number,String region,String savedCity,String savedRoad,String savedNumber){
  if(!complete(admin,city,road,number)||!complete(admin,savedCity,savedRoad,savedNumber))return false;
  boolean valid=false;for(String r:RegionCatalog.REGION_IDS)if(r.equals(region))valid=true;if(!valid)return false;
  String area=norm(RegionCatalog.regionName(region)).replaceAll("\\s*\\(.*\\)$","");
  if(region.equals("kyiv")){if(!norm(city).equals("київ")||!(norm(admin).equals("київ")||norm(admin).equals("м. київ")||norm(admin).equals("місто київ")))return false;}
  else if(!norm(admin).equals(area))return false;
  return norm(city).equals(norm(savedCity))&&street(road).equals(street(savedRoad))&&house(number).equals(house(savedNumber));
 }
 private LocationMatch150(){}
}
