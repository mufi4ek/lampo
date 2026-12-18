package ua.svitlo.app;
public final class StreetAliases169Test {
 public static void main(String[] args){
  assert StreetAliases169.alternatives("kyiv-region","м. Біла Церква","вулиця Гагаріна").get(0).equals("вул. Млинова");
  assert StreetAliases169.alternatives("kyiv-region","Біла Церква","Левка Лук'яненка").get(0).equals("вул. Суворова");
  assert StreetAliases169.alternatives("kyiv-region","Біла Церква","Толстого").size()==2;
  assert StreetAliases169.alternatives("kyiv-region","Біла Церква","пров. Толстого").size()==1;
  assert StreetAliases169.alternatives("kyiv-region","Ірпінь","Гагаріна").isEmpty();
  assert StreetAliases169.alternatives("kyiv","Біла Церква","Гагаріна").isEmpty();
  assert StreetAliases169.alternatives("kyiv-region","Біла Церква","Гагар").isEmpty();
  System.out.println("StreetAliases169 OK");
 }
}
