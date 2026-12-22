package vn.travelvn.app;

import org.junit.Test;

import java.net.URI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CommonsPhotoServiceTest {
    @Test public void matchesShortVietnamesePlaceNames() {
        assertTrue(CommonsPhotoService.candidateScore("Huế", "Thừa Thiên Huế", "hue imperial citadel") > 0);
        assertTrue(CommonsPhotoService.candidateScore("Sa Pa", "Lào Cai", "sa pa vietnam mountains") > 0);
        assertTrue(CommonsPhotoService.candidateScore("Hồ Tây", "Hà Nội", "ho tay lake hanoi") > 0);
        assertTrue(CommonsPhotoService.candidateScore("Đồi A1", "Điện Biên", "doi a1 dien bien") > 0);
    }

    @Test public void shortTermsMustMatchWholeWordsAndAreaBreaksTies() {
        assertEquals(-1, CommonsPhotoService.candidateScore("Hội An", "Quảng Nam", "vietnamese town"), 0);
        double withArea = CommonsPhotoService.candidateScore("Hội An", "Quảng Nam", "hoi an quang nam");
        double withoutArea = CommonsPhotoService.candidateScore("Hội An", "Quảng Nam", "hoi an old town");
        assertTrue(withArea > withoutArea);
    }

    @Test public void redirectsStayOnHttpsWikimediaHostsAndStopAfterTwo() throws Exception {
        URI start = URI.create("https://commons.wikimedia.org/w/api.php");
        assertNotNull(CommonsPhotoService.redirectTarget(start, "https://upload.wikimedia.org/photo.jpg", 0));
        assertNotNull(CommonsPhotoService.redirectTarget(start, "/wiki/File:Photo.jpg", 1));
        assertNull(CommonsPhotoService.redirectTarget(start, "https://example.org/photo.jpg", 0));
        assertNull(CommonsPhotoService.redirectTarget(start, "http://upload.wikimedia.org/photo.jpg", 0));
        assertNull(CommonsPhotoService.redirectTarget(start, "https://upload.wikimedia.org/photo.jpg", 2));
    }
}
