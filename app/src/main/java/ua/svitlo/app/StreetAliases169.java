package ua.svitlo.app;
import java.util.*;
import java.text.Normalizer;
/** Limited historical street-name aliases, never a group or house assignment. */
final class StreetAliases169 {
 static final String SOURCE="https://uszn.org.ua/perelik-perejmenovanyh-vulyts-bilotserkivskoyi-gromady/";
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
 static String key(String raw){return Normalizer.normalize(raw==null?"":raw,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[’ʼ‘`']", "'").trim().replaceAll("\\s+"," ").replaceFirst("^вулиця ","вул. ").replaceFirst("^провулок ","пров. ").replaceFirst("^вул\\.\\s*","вул. ").replaceFirst("^пров\\.\\s*","пров. ");}
 static String bare(String s){return s.replaceFirst("^(вул\\. |пров\\. )","");}
 static List<String> alternatives(String region,String city,String street){
  if(!"kyiv-region".equals(region)||!key(city).replaceFirst("^(м\\.\\s*|місто )","").equals("біла церква"))return Collections.emptyList();
  String q=key(street);if(q.isEmpty())return Collections.emptyList();
  LinkedHashSet<String> out=new LinkedHashSet<>();
  boolean typed=!bare(q).equals(q);
  for(String[] pair:PAIRS)for(int i=0;i<2;i++){String v=key(pair[i]);if(q.equals(v)||(!typed&&q.equals(bare(v))))out.add(pair[1-i]);}
  return new ArrayList<>(out);
 }
 private StreetAliases169(){}
}
