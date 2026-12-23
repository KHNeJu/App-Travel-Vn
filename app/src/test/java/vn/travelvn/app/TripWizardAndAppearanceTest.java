package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;

public class TripWizardAndAppearanceTest {

    @Test
    public void wizardDraftRetainsFieldsAcrossStepNavigation() {
        TripWizardController wizard = new TripWizardController();
        wizard.begin("Đà Lạt", "Hồ Xuân Hương");
        assertEquals(0, wizard.step);
        assertEquals("Đà Lạt", wizard.destination);
        assertTrue(wizard.stops.contains("Hồ Xuân Hương"));

        Calendar start = Calendar.getInstance();
        start.clear();
        start.set(2026, Calendar.DECEMBER, 20, 12, 0, 0);
        Calendar end = Calendar.getInstance();
        end.clear();
        end.set(2026, Calendar.DECEMBER, 22, 12, 0, 0);
        wizard.startAt = start.getTimeInMillis();
        wizard.endAt = end.getTimeInMillis();
        wizard.travelers = 4;
        wizard.budget = 6_000_000L;
        wizard.lodging = "Homestay Đồi Thông";
        wizard.next();
        wizard.next();

        assertEquals(2, wizard.step);
        assertEquals(3, wizard.dayCount());
        assertEquals(4, wizard.travelers);
        assertEquals("Homestay Đồi Thông", wizard.lodging);
        assertTrue(wizard.back());
        assertEquals(1, wizard.step);
    }

    @Test
    public void appearancePaletteSwitchesClearlyBetweenLightAndDarkModes() {
        TravelAppearance.applyPalette(false);
        int lightPage = MainActivity.PAGE;
        int lightText = MainActivity.NAVY;
        int lightSurface = MainActivity.WHITE;
        int lightScreenInk = TravelScreen.INK;

        TravelAppearance.applyPalette(true);
        int darkPage = MainActivity.PAGE;
        int darkText = MainActivity.NAVY;
        int darkSurface = MainActivity.WHITE;
        int darkScreenInk = TravelScreen.INK;

        assertNotEquals("Background must change in dark mode", lightPage, darkPage);
        assertNotEquals("Primary text must invert in dark mode", lightText, darkText);
        assertNotEquals("Card surface must change in dark mode", lightSurface, darkSurface);
        assertNotEquals("Secondary screen text must invert in dark mode", lightScreenInk, darkScreenInk);

        // Restore light palette for subsequent tests
        TravelAppearance.applyPalette(false);
    }
}
