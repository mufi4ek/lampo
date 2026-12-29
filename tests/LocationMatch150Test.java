package ua.svitlo.app;
public final class LocationMatch150Test {
 public static void main(String[] args){
  assert LocationMatch150.matches("Київська область","Біла Церква","вул. Шевченка","12-А","kyiv-region","Біла Церква","Шевченка","12-А");
  assert !LocationMatch150.matches("Київська область","Біла Церква","Шевченка","12","kyiv-region","Біла Церква","Шевченка","12-А");
  assert !LocationMatch150.matches("Київська область","Біла Церква","Шевченка","","kyiv-region","Біла Церква","Шевченка","");
  assert !LocationMatch150.matches("Київська область","Київ","Шевченка","12","kyiv","Київ","Шевченка","12");
  assert LocationMatch150.matches("м. Київ","Київ","Шевченка","12","kyiv","Київ","Шевченка","12");
  assert !LocationMatch150.matches("Одеська область","Біла Церква","Шевченка","12","kyiv-region","Біла Церква","Шевченка","12");
 }
}
