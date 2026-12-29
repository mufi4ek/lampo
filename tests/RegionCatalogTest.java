package ua.svitlo.app;

public final class RegionCatalogTest {
 public static void main(String[] args) {
  assert RegionCatalog.REGION_IDS.length == RegionCatalog.REGION_NAMES.length;
  assert new java.util.HashSet<>(java.util.Arrays.asList(RegionCatalog.REGION_IDS)).size() == RegionCatalog.REGION_IDS.length;
  assert RegionCatalog.regionIndex("kyiv") == 1;
  java.util.List<String> picker=RegionCatalog.pickerNames();
  assert picker.size()==RegionCatalog.REGION_IDS.length;
  assert new java.util.HashSet<>(picker).equals(new java.util.HashSet<>(java.util.Arrays.asList(RegionCatalog.REGION_NAMES)));
  assert picker.equals(java.util.Arrays.asList(RegionCatalog.regionName("kyiv"),RegionCatalog.regionName("kyiv-region"),RegionCatalog.regionName("dtek-dem"),RegionCatalog.regionName("dnipro"),RegionCatalog.regionName("cek"),RegionCatalog.regionName("kharkiv-oe"),RegionCatalog.regionName("lviv-oe"),RegionCatalog.regionName("odesa"),RegionCatalog.regionName("luhansk-leo"),RegionCatalog.regionName("zaporizhzhia-oe"),RegionCatalog.regionName("vinnytsia-oe"),RegionCatalog.regionName("poltava-oe"),RegionCatalog.regionName("prykarpattia-oe"),RegionCatalog.regionName("zakarpattia-oe"),RegionCatalog.regionName("khmelnytskyi-oe"),RegionCatalog.regionName("zhytomyr-oe"),RegionCatalog.regionName("cherkasy-oe"),RegionCatalog.regionName("rivne-oe"),RegionCatalog.regionName("mykolaiv-oe"),RegionCatalog.regionName("sumy-oe"),RegionCatalog.regionName("ternopil-oe"),RegionCatalog.regionName("volyn-oe"),RegionCatalog.regionName("kherson-oe"),RegionCatalog.regionName("chernihiv-oe"),RegionCatalog.regionName("kirovohrad-oe"),RegionCatalog.regionName("chernivtsi-oe"),RegionCatalog.regionName("sevastopol"),RegionCatalog.regionName("crimea")));
  assert RegionCatalog.site("kyiv").equals("https://www.dtek-kem.com.ua/ua/shutdowns");
  assert RegionCatalog.site("odesa").equals("https://www.dtek-oem.com.ua/ua/shutdowns");
  assert RegionCatalog.site("dnipro").equals("https://www.dtek-dnem.com.ua/ua/shutdowns");
  assert RegionCatalog.site("kyiv-region").equals("https://www.dtek-krem.com.ua/ua/shutdowns");
  assert RegionCatalog.mirrorInfo("kyiv-region")[1].equals("kyiv-region");
  assert RegionCatalog.mirrorInfo("cek")[1].equals("dnipro");
  assert RegionCatalog.mirrorInfo("chernivtsi-oe")[1].equals("chernivtsi");
  assert RegionCatalog.mirrorInfo("crimea") == null;
  java.util.List<String> partial=RegionCatalog.selectableGroups("kyiv-region",java.util.Arrays.asList("GPV1.1","GPV5.1"));
  assert partial.size()==12 && partial.contains("5.2") && partial.contains("6.2");
  assert RegionCatalog.selectableGroups("odesa",java.util.Collections.emptyList()).contains("6.2");
  assert RegionCatalog.selectableGroups("cek",java.util.Collections.emptyList()).size()==12;
  assert RegionCatalog.selectableGroups("kyiv",java.util.Arrays.asList("GPV5.2")).size()==60;
  assert !RegionCatalog.selectableGroups("dnipro",java.util.Arrays.asList("GPV5.2")).contains("5.2");
  assert RegionCatalog.selectableGroups("dnipro",java.util.Collections.emptyList()).size()==18;
  assert RegionCatalog.selectableGroups("chernivtsi-oe",java.util.Arrays.asList("GPV5.2")).size()==12;
 }
}
