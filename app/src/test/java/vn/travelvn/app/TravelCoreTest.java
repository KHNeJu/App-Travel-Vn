package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TravelCoreTest {
    @Test
    public void foldsVietnamesePlaceNamesForSearch() {
        assertEquals("da nang", TravelCatalog.fold("Đà Nẵng"));
        assertEquals("hoi an", TravelCatalog.fold("  Hội An  "));
    }

    @Test
    public void estimatesThreeDaysForTwoPeopleWithStableBreakdown() {
        RegionalGuide.TripCostEstimate estimate = RegionalGuide.estimateTripCost("Ninh Bình", 3, 2);
        assertEquals(1_200_000L, estimate.lodging());
        assertEquals(1_500_000L, estimate.food());
        assertEquals(960_000L, estimate.activities());
        assertEquals(3_660_000L, estimate.total());
        assertEquals(1_830_000L, estimate.perPerson());
        assertTrue(estimate.rooms() >= 1);
    }

    @Test
    public void estimateHandlesOneDayAndInvalidCounts() {
        RegionalGuide.TripCostEstimate estimate = RegionalGuide.estimateTripCost("Ninh Bình", 0, 0);
        assertEquals(0L, estimate.lodging());
        assertEquals(0, estimate.nights());
        assertTrue(estimate.total() > 0);
    }
}
