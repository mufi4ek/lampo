package ua.svitlo.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class AddressSearchBoundaryTest {
 @Test public void normalizesUnicodeAndStreetPrefixes() {
  assertEquals("лукянівська 12 а", AddressSearch.normalize("  ВУЛ. Лукʼянівська, １２-А  "));
  assertEquals("київ перемоги", AddressSearch.normalize("м. Київ, просп. Перемоги"));
  assertEquals("садова", AddressSearch.normalize("провулок Садова"));
 }
 @Test public void matchesTokensInAnyOrder() {
  assertTrue(AddressSearch.matches("вул. Київська, 164", "164 київ"));
  assertTrue(AddressSearch.matches("вул. Київська, 164", "київска 164"));
  assertFalse(AddressSearch.matches("вул. Київська, 164", "київська 165"));
  assertFalse(AddressSearch.matches("вул. Київська, 164", "київська львівська"));
  assertTrue(AddressSearch.matches("Київська", "  ... "));
 }
 @Test public void distinguishesShortNumbersAndBoundsEditDistance() {
  assertFalse(AddressSearch.matches("Садова 12", "Садова 13"));
  assertEquals(0, AddressSearch.distance("", ""));
  assertEquals(1, AddressSearch.distance("а", ""));
  assertEquals(1, AddressSearch.distance("садова", "садва"));
  assertTrue(AddressSearch.distance("садова", "інша") > 1);
 }
}
