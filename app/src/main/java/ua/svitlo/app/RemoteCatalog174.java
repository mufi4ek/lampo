package ua.svitlo.app;
import java.util.*;
import java.time.*;
import java.nio.charset.StandardCharsets;
/** Full, versioned public historical snapshot; no personal query sent to the site. */
final class RemoteCatalog174 {
 static final String URL="https://lampo-svit.pp.ua/app/address-catalog-v1.tsv";
 static final int LIMIT=512*1024;
 final int revision;final String raw;final List<String[]> rows;
 private RemoteCatalog174(int revision,String raw,List<String[]> rows){this.revision=revision;this.raw=raw;this.rows=rows;}
 static RemoteCatalog174 parse(String raw){
  if(raw==null||raw.length()>LIMIT||raw.getBytes(StandardCharsets.UTF_8).length>LIMIT||raw.indexOf('\r')>=0||raw.indexOf('\uFFFD')>=0||!raw.endsWith("\n"))throw new IllegalArgumentException("size");
  String[] lines=raw.substring(0,raw.length()-1).split("\n",-1);
  if(lines.length<2||lines.length>4001||!lines[0].matches("LAMPO-ADDRESS-1\t[1-9][0-9]{0,8}"))throw new IllegalArgumentException("header");
  int rev=Integer.parseInt(lines[0].split("\t")[1]);Set<String> keys=new HashSet<>();List<String[]> rows=new ArrayList<>();
  for(int i=1;i<lines.length;i++){
   String[] a=lines[i].split("\t",-1);if(a.length!=7||!a[0].equals("kyiv-region"))throw new IllegalArgumentException("row");
   for(int k=1;k<=3;k++)if(a[k].isEmpty()||a[k].length()>160||!a[k].equals(a[k].trim())||a[k].matches("(?s).*\\p{C}.*"))throw new IllegalArgumentException("address");
   if(!a[1].equals(a[1].toLowerCase(Locale.ROOT))||!a[2].equals(a[2].toLowerCase(Locale.ROOT))||!a[2].matches("(вул\\.|пров\\.|просп\\.|бул\\.|пл\\.) .+"))throw new IllegalArgumentException("street");
   if(!a[4].matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw new IllegalArgumentException("date");
   LocalDate date=LocalDate.parse(a[4]);if(date.isBefore(LocalDate.of(2000,1,1))||date.isAfter(LocalDate.now(ZoneOffset.UTC)))throw new IllegalArgumentException("date");
   String[] gs=a[5].split(",",-1);TreeSet<String> sorted=new TreeSet<>();for(String x:gs)if(!x.matches("[1-6]\\.[12]")||!sorted.add(x))throw new IllegalArgumentException("group");
   if(!String.join(",",sorted).equals(a[5]))throw new IllegalArgumentException("group order");
   if(!a[6].matches("https://bezsvitla\\.com\\.ua/kyivska-oblast/[a-z0-9/-]{1,240}"))throw new IllegalArgumentException("source");
   if(!keys.add(String.join("\t",a[0],a[1],a[2],a[3],a[4],a[6])))throw new IllegalArgumentException("duplicate");
   rows.add(a);
  }
  return new RemoteCatalog174(rev,raw,rows);
 }
 static RemoteCatalog174 accept(RemoteCatalog174 old,String raw){RemoteCatalog174 next=parse(raw);if(old!=null&&(next.revision<old.revision||next.revision==old.revision&&!next.raw.equals(old.raw)))throw new IllegalArgumentException("revision");return next;}
 static boolean due(long last,long now,long interval){return last<=0||last>now||now-last>=interval;}
 static final long SUCCESS_INTERVAL=6*60*60*1000L, RETRY_INTERVAL=15*60*1000L;
 static String houseKey(String v){return java.text.Normalizer.normalize(v==null?"":v,java.text.Normalizer.Form.NFKC).trim().toUpperCase(Locale.ROOT);}
 List<String> suggest(String region,String city,String street){
  String c=StreetAliases169.key(city).replaceFirst("^(м\\.\\s*|місто )",""),q=StreetAliases169.key(street);
  if(StreetAliases169.bare(q).length()<2)return Collections.emptyList();
  TreeSet<String> names=new TreeSet<>();
  for(String[] a:rows)if(a[0].equals(region)&&a[1].equals(c)&&(a[2].startsWith(q)||StreetAliases169.bare(a[2]).startsWith(q)))names.add(a[2]);
  return new ArrayList<>(names).subList(0,Math.min(12,names.size()));
 }
 List<AddressCatalog173.Observation> find(String region,String city,String street,String house){
  List<AddressCatalog173.Observation> out=new ArrayList<>();
  String c=StreetAliases169.key(city).replaceFirst("^(м\\.\\s*|місто )",""),s=StreetAliases169.key(street),h=houseKey(house);
  for(String[] a:rows)if(a[0].equals(region)&&a[1].equals(c)&&a[2].equals(s)&&houseKey(a[3]).equals(h)){
   String[] d=a[4].split("-");out.add(new AddressCatalog173.Observation(d[2]+"."+d[1]+"."+d[0],a[5].replace(","," / "),a[6]));
  }
  out.sort((a,b)->(b.date.substring(6)+b.date.substring(3,5)+b.date.substring(0,2)).compareTo(a.date.substring(6)+a.date.substring(3,5)+a.date.substring(0,2)));
  return out;
 }
}

