package vn.travelvn.app;

import static org.junit.Assert.assertEquals;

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
}
