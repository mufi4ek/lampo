package ua.svitlo.app;
import java.util.*;
import java.text.Normalizer;
/** Limited historical street-name aliases, never a group or house assignment. */
final class StreetAliases169 {
 static final String SOURCE="https://uszn.org.ua/perelik-perejmenovanyh-vulyts-bilotserkivskoyi-gromady/";
 static final String KYIV_SOURCE="https://kyivcity.gov.ua/img/item/general/12400.pdf";
 private static final String[][] KYIV_PAIRS={
 {"просп. Героїв Сталінграда","просп. Володимира Івасюка"},
 {"просп. Мінський","просп. Литовський"},
 {"вул. Байкальська","вул. Мелітопольська"},
 {"вул. Балакірєва","вул. Івана Підкови"},
 {"вул. Бурмистренка","вул. Оріхуватська"},
 {"пл. Тульська","пл. Героїв УПА"},
 {"вул. Єрмака","вул. Михайла Гориня"},
 {"вул. Совхозна","вул. Дунайська"}
 };
 static String source(String region){return "kyiv".equals(region)?KYIV_SOURCE:SOURCE;}
 private static final String[][] PAIRS={
 {"вул. Академіка Линника","вул. Академіка Линників"},
 {"вул. Воєводіна","вул. Володимира Івасюка"},
 {"вул. Гагаріна","вул. Млинова"},
 {"вул. Гастелло","вул. Бориса Познанського"},
 {"вул. Гвардійська","вул. Володимира Антоновича"},
 {"вул. Гризодубової","вул. Марії Примаченко"},
 {"вул. Пушкінська","вул. Златопольська"},
 {"вул. Радужна","вул. Райдужна"},
 {"вул. Раскової","вул. Петера Новотні"},
 {"вул. Суворова","вул. Левка Лук’яненка"},
 {"вул. Тімірязєва","вул. Миколи Амосова"},
 {"вул. Толстого","вул. Героїв Маріуполя"},
 {"пров. Толстого","пров. Героїв Маріуполя"},
 {"вул. Турчанінова","вул. Волонтерська"},
 {"вул. Чехова","вул. Леоніда Каденюка"},
 {"вул. Чкалова","вул. Володимира Іванціва"}
 };
 static String key(String raw){return Normalizer.normalize(raw==null?"":raw,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[’ʼ‘`']", "'").trim().replaceAll("\\s+"," ").replaceFirst("^вулиця ","вул. ").replaceFirst("^провулок ","пров. ").replaceFirst("^проспект ","просп. ").replaceFirst("^площа ","пл. ").replaceFirst("^бульвар ","бул. ").replaceFirst("^вул\\.\\s*","вул. ").replaceFirst("^пров\\.\\s*","пров. ");}
 static String bare(String s){return s.replaceFirst("^(вул\\. |пров\\. |просп\\. |пл\\. |бул\\. )","");}
 static List<String> alternatives(String region,String city,String street){
  String c=key(city).replaceFirst("^(м\\.\\s*|місто )","");
  boolean kyiv="kyiv".equals(region)&&c.equals("київ");
  if(!kyiv&&(!"kyiv-region".equals(region)||!c.equals("біла церква")))return Collections.emptyList();
  String q=key(street);if(q.isEmpty())return Collections.emptyList();
  LinkedHashSet<String> out=new LinkedHashSet<>();
  boolean typed=!bare(q).equals(q);
  for(String[] pair:kyiv?KYIV_PAIRS:PAIRS)for(int i=0;i<2;i++){String v=key(pair[i]);if(q.equals(v)||(!typed&&q.equals(bare(v))))out.add(pair[1-i]);}
  return new ArrayList<>(out);
 }
 private StreetAliases169(){}
}
