package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Set;

public class PlacePhotoSelectionTest {

    @Test
    public void anGiangPlacesGetCategoryMatchingDistinctPhotosInsteadOfAllTraSu() {
        String traSu = PlaceFeed.resolveIllustrationKey("Rừng tràm Trà Sư", "An Giang", "Thiên nhiên|Tham quan", "tra_su");
        String mieuBa = PlaceFeed.resolveIllustrationKey("Miếu Bà Chúa Xứ Núi Sam", "An Giang", "Lịch sử|Tham quan", "");
        String hoTaPa = PlaceFeed.resolveIllustrationKey("Hồ Tà Pạ & Cánh đồng Tri Tôn", "An Giang", "Thiên nhiên|Tham quan", "");
        String bunCa = PlaceFeed.resolveIllustrationKey("Bún cá Châu Đốc", "An Giang", "Ăn uống", "");
        String miCay = PlaceFeed.resolveIllustrationKey("Mì Cay Chinno Long Xuyên", "An Giang", "Ăn uống", "");
        String comHaiHue = PlaceFeed.resolveIllustrationKey("Cơm Hai Huế", "An Giang", "Ăn uống", "");
        String cafe = PlaceFeed.resolveIllustrationKey("Mộc Trà", "An Giang", "Cà phê", "");
        String hotel = PlaceFeed.resolveIllustrationKey("Hotel Helen Ngoc Giang", "An Giang", "Chỗ ở", "");

        assertEquals("tra_su", traSu);
        assertNotEquals("Miếu Bà Chúa Xứ must NOT use Trà Sư forest photo", "tra_su", mieuBa);
        assertTrue("Miếu Bà Chúa Xứ must use heritage/temple illustration",
                Set.of("chua_doi", "den_do", "van_mieu", "chua_cau", "thang_long", "thanh_co_quang_tri").contains(mieuBa));
        assertNotEquals("Hồ Tà Pạ must NOT use Trà Sư forest photo", "tra_su", hoTaPa);
        assertTrue("Hồ Tà Pạ must use lake/water illustration",
                Set.of("ho_hoa_binh", "ao_ba_om", "ho_hoan_kiem", "ho_tay", "cao_bang").contains(hoTaPa));
        assertEquals("food", bunCa);
        assertEquals("food", miCay);
        assertEquals("Cơm Hai Huế must use food photo, not Huế market", "food", comHaiHue);
        assertTrue(Set.of("coffee", "ca_phe_giang").contains(cafe));
        assertTrue(Set.of("hotel_room", "metropole", "intercontinental_nha_trang", "intercontinental_hanoi").contains(hotel));
    }
}
