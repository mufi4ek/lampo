package ua.svitlo.app;
import java.time.*;
import java.util.*;
public final class AddressRules150Test {
 public static void main(String[] args){
  List<AddressRules150.Rule> r=Arrays.asList(new AddressRules150.Rule("a","home",1080,127),new AddressRules150.Rule("b","school",480,31));
  assert AddressRules150.latest(r,LocalDateTime.of(2026,12,10,9,0)).rule.address.equals("school");
  assert AddressRules150.latest(r,LocalDateTime.of(2026,12,10,7,0)).rule.address.equals("home");
  assert AddressRules150.latest(r,LocalDateTime.of(2026,12,12,9,0)).rule.address.equals("home");
  assert AddressRules150.latest(Collections.emptyList(),LocalDateTime.now())==null;
  List<AddressRules150.Rule> weekly=Collections.singletonList(new AddressRules150.Rule("w","home",1080,1));
  assert AddressRules150.latest(weekly,LocalDateTime.of(2026,12,14,9,0)).date.equals(LocalDate.of(2026,12,7));
  assert AddressRules150.latest(r,LocalDateTime.of(2026,12,10,9,0)).key().equals("b|2026-12-10|480");
 }
}
