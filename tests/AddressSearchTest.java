package ua.svitlo.app;
public final class AddressSearchTest {
 public static void main(String[] args){
  assert AddressSearch.matches("вулиця Київська","вул. Київська");
  assert AddressSearch.matches("Київська, 164","київска 164");
  assert AddressSearch.matches("вул. Лук’янівська","лук'янівська");
  assert !AddressSearch.matches("Київська, 164","київська 165");
  assert !AddressSearch.matches("Київська","Львівська");
  assert AddressSearch.distance("київська","київска")==1;
  assert AddressSearch.distance("абвг","абдг")==1;
  assert AddressSearch.distance("абвг","девг")==2;
  assert AddressSearch.distance("абвг","дебг")==3;
  assert AddressSearch.distance("","а")==1;
 }
}
