package ua.svitlo.app;
import java.util.*;
/** Read-only dated observations, not verified subgroup assignments. */
final class AddressCatalog173 {
 static final class Observation {
  final String date,groups,source;
  Observation(String date,String groups,String source){this.date=date;this.groups=groups;this.source=source;}
 }
 private static final String BC="https://bezsvitla.com.ua/kyivska-oblast/bila-tserkva/vul-ivantsiva-volodymyra";
 private static final String[][] ROWS={
  {"біла церква","вул. іванціва володимира","28.02.2026",BC,"4.1","18|20|22|24|26|20/Б|26/2|31"},
  {"біла церква","вул. іванціва володимира","28.02.2026",BC,"5.2","10|5|7|9|11"},
  {"біла церква","вул. іванціва володимира","28.02.2026",BC,"2.2","11|12"}
 };
 static List<Observation> find(String region,String city,String street,String house){
  List<Observation> out=new ArrayList<>();
  if(!"kyiv-region".equals(region))return out;
  String c=StreetAliases169.key(city).replaceFirst("^(м\\.\\s*|місто )",""),s=StreetAliases169.key(street),h=house==null?"":house.trim();
  AddressHints172.Hint old=AddressHints172.find(region,city,street,house);
  if(old!=null){out.add(new Observation("18.12.2026",old.recent,AddressHints172.RECENT));out.add(new Observation("21.10.2026",old.old,AddressHints172.OLD));return out;}
  Map<String,TreeSet<String>> groups=new LinkedHashMap<>();
  for(String[] r:ROWS){if(!r[0].equals(c)||!r[1].equals(s)||!Arrays.asList(r[5].split("\\|")).contains(h))continue;groups.computeIfAbsent(r[2]+"|"+r[3],k->new TreeSet<>()).add(r[4]);}
  for(Map.Entry<String,TreeSet<String>> e:groups.entrySet()){String[] k=e.getKey().split("\\|",2);out.add(new Observation(k[0],String.join(" / ",e.getValue()),k[1]));}
  return out;
 }
 static boolean ambiguous(List<Observation> rows){if(rows.isEmpty())return false;String first=rows.get(0).groups;for(Observation o:rows)if(o.groups.contains("/")||!first.equals(o.groups))return true;return false;}
 private AddressCatalog173(){}
}
