package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class PlaceIndexTest {
    @Test
    public void ranksCuratedVietnameseEntriesAheadOfAnonymousOsmRows() {
        PlaceIndex.Entry osm = new PlaceIndex.Entry("Hà Nội", "ha noi", "Tham quan",
                "museum", "museum", "Điểm tham quan tại Hà Nội.", "", true,
                21.0, 105.0, true);
        PlaceIndex.Entry curated = new PlaceIndex.Entry("Hà Nội", "ha noi", "Tham quan",
                "Văn Miếu - Quốc Tử Giám", "van mieu quoc tu giam",
                "Di tích lịch sử và văn hóa.", "van_mieu", false,
                21.027, 105.835, true);
        List<PlaceIndex.Entry> entries = new ArrayList<>(List.of(osm, curated));

        PlaceIndex.rankEntries(entries, "Tất cả", "");

        assertEquals("Văn Miếu - Quốc Tử Giám", entries.get(0).title());
    }

    @Test
    public void verifiesAll63ProvincesExistInDatasetAndApp() throws Exception {
        assertEquals(63, ProvinceActivity.PROVINCES.length);

        java.io.File tsvFile = new java.io.File("src/main/assets/places-vn.tsv");
        assertTrue(tsvFile.exists());

        java.util.Set<String> areaKeysInTsv = new java.util.HashSet<>();
        java.util.Map<String, Integer> counts = new java.util.HashMap<>();
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(tsvFile, java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] fields = line.split("\t", -1);
                if (fields.length >= 3) {
                    String province = fields[0].trim();
                    if (!province.isEmpty()) {
                        String key = PlaceFeed.areaKey(province);
                        areaKeysInTsv.add(key);
                        counts.put(key, counts.getOrDefault(key, 0) + 1);
                    }
                }
            }
        }

        for (String province : ProvinceActivity.PROVINCES) {
            String key = PlaceFeed.areaKey(province);
            assertTrue("Province missing in TSV dataset: " + province, areaKeysInTsv.contains(key));
            assertTrue("Province has 0 places: " + province, counts.getOrDefault(key, 0) > 0);
        }
    }
}
