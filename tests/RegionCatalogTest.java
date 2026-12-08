package ua.svitlo.app;

public final class RegionCatalogTest {
 public static void main(String[] args) {
  assert RegionCatalog.REGION_IDS.length == RegionCatalog.REGION_NAMES.length;
  assert new java.util.HashSet<>(java.util.Arrays.asList(RegionCatalog.REGION_IDS)).size() == RegionCatalog.REGION_IDS.length;
  assert RegionCatalog.regionIndex("kyiv") == 1;
  assert RegionCatalog.site("kyiv-region").equals("https://www.dtek-krem.com.ua/ua/shutdowns");
  assert RegionCatalog.mirrorInfo("kyiv-region")[1].equals("kyiv-region");
  assert RegionCatalog.mirrorInfo("cek")[1].equals("dnipro");
  assert RegionCatalog.mirrorInfo("chernivtsi-oe")[1].equals("chernivtsi");
  assert RegionCatalog.mirrorInfo("crimea") == null;
 }
}
