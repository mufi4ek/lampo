package ua.svitlo.app;
public final class RemoteCatalog174Test{
 public static void main(String[] args){
 String line="kyiv-region\tбіла церква\tвул. тестова\t20/Б\t2020-02-29\t2.2,5.2\thttps://bezsvitla.com.ua/kyivska-oblast/test\n";
 String raw="LAMPO-ADDRESS-1\t2\n"+line;RemoteCatalog174 c=RemoteCatalog174.parse(raw);
 assert c.revision==2;
 assert c.find("kyiv-region","Біла Церква","вулиця тестова","20/б").size()==1;
 assert c.suggest("kyiv-region","біла церква","тес").equals(java.util.Arrays.asList("вул. тестова"));
 assert c.suggest("kyiv","Біла Церква","тес").isEmpty();
 assert RemoteCatalog174.due(100,99,1000)&&!RemoteCatalog174.due(100,101,1000);
 assert StreetAliases169.alternatives("kyiv","м. Київ","проспект Мінський").contains("просп. Литовський");
 assert StreetAliases169.alternatives("kyiv-region","Київ","проспект Мінський").isEmpty();
 boolean invalidUtf8=false;try{RemoteCatalog174.parse(raw.replace("тестова","тест\uFFFDова"));}catch(RuntimeException e){invalidUtf8=true;}assert invalidUtf8;
 assert c.find("kyiv-region","м. Біла Церква","вулиця Тестова","20/Б").get(0).groups.equals("2.2 / 5.2");
 assert c.find("kyiv-region","Біла Церква","вул. Тестова","20Б").isEmpty();
 assert c.find("kyiv","Біла Церква","вул. Тестова","20/Б").isEmpty();
 assert RemoteCatalog174.accept(c,raw).revision==2;
 for(String bad:new String[]{raw.replace("1\t2","1\t1"),raw.replace("2.2,5.2","2.2"),raw+line,raw.replace("тестова","тест\uFFFDова"),raw.replace("2020-02-29","2020-02-30"),raw.replace("2.2,5.2","7.1"),raw.replace("https://bezsvitla.com.ua/","https://evil.example/")}){boolean rejected=false;try{RemoteCatalog174.accept(c,bad);}catch(RuntimeException e){rejected=true;}assert rejected;}
 assert RemoteCatalog174.accept(c,raw.replace("1\t2","1\t3")).revision==3;
 System.out.println("RemoteCatalog174 OK");
 }}
