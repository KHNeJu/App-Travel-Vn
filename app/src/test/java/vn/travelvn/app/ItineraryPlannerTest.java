package vn.travelvn.app;

import org.junit.Test;

import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ItineraryPlannerTest {
    private static PlaceIndex.Entry place(String category, String title) {
        return new PlaceIndex.Entry("Huế", "hue", category, title, TravelCatalog.fold(title),
                "", "", false, 16.46, 107.59, true);
    }

    @Test public void suggestsStopsAndCoordinatesWithoutRepeatingAlreadyPlannedPlaces() {
        PlaceIndex.Entry oldSight = place("Tham quan", "Đại Nội");
        PlaceIndex.Entry nextSight = place("Tham quan", "Chùa Thiên Mụ");
        PlaceIndex.Entry food = place("Ăn uống", "Bún bò Huế");
        PlaceIndex.Entry cafe = place("Cà phê", "Cà phê ven sông");
        ItineraryPlanner.Plan plan = ItineraryPlanner.suggest(
                List.of(oldSight, nextSight), List.of(food), List.of(cafe),
                Set.of(TravelCatalog.fold("Đại Nội")), List.of("Cơm hến"));

        assertEquals(List.of("08:30   Chùa Thiên Mụ", "12:00   Bún bò Huế", "15:00   Cà phê ven sông"), plan.activities());
        assertEquals(List.of(nextSight, food, cafe), plan.coordinateEntries());
    }

    @Test public void usesRegionalSpecialtyWhenNoFoodPlaceExists() {
        ItineraryPlanner.Plan plan = ItineraryPlanner.suggest(List.of(), List.of(), List.of(), Set.of(), List.of("Cơm hến"));
        assertEquals(List.of("12:00   Thử Cơm hến"), plan.activities());
        assertTrue(plan.coordinateEntries().isEmpty());
    }

    @Test public void activityParsingKeepsTimeAndTitleRules() {
        assertEquals("08:30", ItineraryPlanner.time("08:30   Tràng An"));
        assertEquals("Tràng An", ItineraryPlanner.title("08:30   Tràng An"));
        assertEquals("09:00", ItineraryPlanner.time("x"));
        assertEquals("Cafe", ItineraryPlanner.title("Cafe"));
    }
}
