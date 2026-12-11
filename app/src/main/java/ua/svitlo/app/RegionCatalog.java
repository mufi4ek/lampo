package ua.svitlo.app;

import java.util.Arrays;

/** Operator identifiers and matching public mirror configuration. */
final class RegionCatalog {
 static final String MIRROR="https://raw.githubusercontent.com/uapowerguardkit/outage-data-ua/main/data/";
 static final String[] REGION_IDS={"kyiv-region","kyiv","odesa","dnipro","cek","vinnytsia-oe","volyn-oe","zhytomyr-oe","zakarpattia-oe","zaporizhzhia-oe","prykarpattia-oe","kirovohrad-oe","lviv-oe","mykolaiv-oe","poltava-oe","rivne-oe","sumy-oe","ternopil-oe","kharkiv-oe","khmelnytskyi-oe","cherkasy-oe","chernivtsi-oe","chernihiv-oe","dtek-dem","luhansk-leo","kherson-oe","crimea","sevastopol"};
 static final String[] REGION_NAMES={"Київська область","м. Київ","Одеська область","Дніпропетровська область (ДТЕК)","Дніпропетровська область (ЦЕК)","Вінницька область","Волинська область","Житомирська область","Закарпатська область","Запорізька область","Івано-Франківська область","Кіровоградська область","Львівська область","Миколаївська область","Полтавська область","Рівненська область","Сумська область","Тернопільська область","Харківська область","Хмельницька область","Черкаська область","Чернівецька область","Чернігівська область","Донецька область","Луганська область","Херсонська область","АР Крим","м. Севастополь"};
 // Presentation order only; preserve source IDs and legacy indices used by provider routing.
 // Population order: State Statistics Service, 2022-01-01; Kyiv first, Crimea last.
 private static final String[] PICKER_IDS={"kyiv","kyiv-region","dtek-dem","dnipro","cek","kharkiv-oe","lviv-oe","odesa","luhansk-leo","zaporizhzhia-oe","vinnytsia-oe","poltava-oe","prykarpattia-oe","zakarpattia-oe","khmelnytskyi-oe","zhytomyr-oe","cherkasy-oe","rivne-oe","mykolaiv-oe","sumy-oe","ternopil-oe","volyn-oe","kherson-oe","chernihiv-oe","kirovohrad-oe","chernivtsi-oe","sevastopol","crimea"};
 static java.util.List<String> pickerNames(){java.util.List<String> names=new java.util.ArrayList<>();for(String id:PICKER_IDS)names.add(regionName(id));return names;}
 static final String[] REGION_HOSTS={"krem","kem","oem","dnem"};
 static int regionIndex(String id){for(int i=0;i<REGION_IDS.length;i++)if(REGION_IDS[i].equals(id))return i;return 0;}
 static String regionName(String id){return REGION_NAMES[regionIndex(id)];}
 static String site(String id){int n=regionIndex(id);return n<4?"https://www.dtek-"+REGION_HOSTS[n]+".com.ua/ua/shutdowns":"https://github.com/fastiuk/ukraine-energy-monitor";}
 static String ajax(String id){int n=regionIndex(id);if(n>=4)throw new IllegalArgumentException("No DTEK directory");return "https://www.dtek-"+REGION_HOSTS[n]+".com.ua/ua/ajax";}
 static final String OE="https://raw.githubusercontent.com/yaroslav2901/OE_OUTAGE_DATA/main/data/";
 static final String[][] OE_REGIONS={{"cherkasy-oe","Cherkasyoblenergo","Cherkasy"},{"chernihiv-oe","Chernihivoblenergo","Chernihivoblenergo"},{"kharkiv-oe","Kharkivoblenerho","Kharkiv"},{"khmelnytskyi-oe","Khmelnytskoblenerho","Khmelnytskoblenerho"},{"lviv-oe","Lvivoblenerho","Lviv"},{"poltava-oe","Poltavaoblenergo","Poltava"},{"prykarpattia-oe","Prykarpattiaoblenerho","Ivano-Frankivsk"},{"rivne-oe","Rivneoblenergo","Rivne"},{"ternopil-oe","Ternopiloblenerho","Ternopil"},{"zakarpattia-oe","Zakarpattiaoblenerho","Uzhhorod"},{"zaporizhzhia-oe","Zaporizhzhiaoblenergo","Zaporizhzhia"},{"zhytomyr-oe","Zhytomyroblenergo","Zhytomyr"}};
 static String[] mirrorInfo(String id){
  if(Arrays.asList("kyiv-region","kyiv","odesa","dnipro").contains(id))return new String[]{MIRROR+id+".json",id,"ДТЕК · outage-data-ua"};
  for(String[] row:OE_REGIONS)if(row[0].equals(id))return new String[]{OE+row[1]+".json",row[2],"Обленерго · OE_OUTAGE_DATA"};
  if(id.equals("vinnytsia-oe"))return new String[]{"https://raw.githubusercontent.com/vn-progr/gpv-voe-vinnytsia/main/data/Vinnytsiaoblenerho.json","vinnytsia","Вінницяобленерго · gpv-voe-vinnytsia"};
  if(id.equals("chernivtsi-oe"))return new String[]{"https://raw.githubusercontent.com/ABovsh/svitlyachok-data/main/data/chernivtsi.json","chernivtsi","Чернівціобленерго · svitlyachok-data"};
  if(id.equals("cek"))return new String[]{"https://raw.githubusercontent.com/szheliab/DNIPRO_CEK_PARSER/main/out/cek.json","dnipro","ЦЕК · DNIPRO_CEK_PARSER"};
  return null;
 }
 /** A partial schedule must not hide configured groups. */
 static java.util.List<String> selectableGroups(String id,java.util.Collection<String> published){
  java.util.Set<String> groups=new java.util.HashSet<>();
  if("crimea".equals(id)||"sevastopol".equals(id)||!Arrays.asList(REGION_IDS).contains(id))return new java.util.ArrayList<>();
  boolean kyiv="kyiv".equals(id),dnipro="dnipro".equals(id),chernivtsi="chernivtsi-oe".equals(id);
  if(kyiv||dnipro){for(int i=1;i<=(kyiv?60:18);i++)groups.add(i+".1");}
  else if(chernivtsi){for(int i=1;i<=12;i++)groups.add(""+i);}
  else{for(int i=1;i<=6;i++){groups.add(i+".1");groups.add(i+".2");}}
  if(!kyiv&&!dnipro&&!chernivtsi&&published!=null)for(String raw:published){
   if(raw==null)continue;String value=raw.replaceFirst("^GPV","");
   if(value.matches("[1-9][0-9]{0,2}(?:\\.[1-9][0-9]?)?"))groups.add(value);
  }
  java.util.List<String> result=new java.util.ArrayList<>(groups);
  result.sort((x,y)->{int n=Integer.compare(Integer.parseInt(x.split("\\.")[0]),Integer.parseInt(y.split("\\.")[0]));return n==0?x.compareTo(y):n;});return result;
 }
 private RegionCatalog() {}
}
