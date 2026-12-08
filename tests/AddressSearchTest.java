package ua.svitlo.app;
public final class AddressSearchTest {
 public static void main(String[] args){
  assert AddressSearch.matches("вулиця Київська","вул. Київська");
  assert AddressSearch.matches("Київська, 164","київска 164");
  assert AddressSearch.matches("вул. Лук’янівська","лук'янівська");
  assert !AddressSearch.matches("Київська, 164","київська 165");
  assert !AddressSearch.matches("Київська","Львівська");
 }
}
