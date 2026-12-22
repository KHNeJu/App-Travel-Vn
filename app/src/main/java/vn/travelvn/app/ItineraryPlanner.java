package vn.travelvn.app;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Domain logic for suggesting a day's activities, kept separate from MainActivity rendering. */
final class ItineraryPlanner {
    record Plan(List<String> activities, List<PlaceIndex.Entry> coordinateEntries) {
        Plan {
            activities = List.copyOf(activities);
            coordinateEntries = List.copyOf(coordinateEntries);
        }
    }

    static Plan suggest(List<PlaceIndex.Entry> sightEntries, List<PlaceIndex.Entry> foodEntries,
                        List<PlaceIndex.Entry> cafeEntries, Set<String> alreadyPlanned,
                        List<String> specialtyNames) {
        Set<String> planned = alreadyPlanned == null ? Set.of() : alreadyPlanned;
        List<PlaceIndex.Entry> sights = available(sightEntries, planned);
        List<PlaceIndex.Entry> foods = available(foodEntries, planned);
        List<PlaceIndex.Entry> cafes = available(cafeEntries, planned);
        List<String> activities = new ArrayList<>();
        List<PlaceIndex.Entry> coordinates = new ArrayList<>();

        if (!sights.isEmpty()) add(activities, coordinates, "08:30", sights.get(0));
        if (!foods.isEmpty()) add(activities, coordinates, "12:00", foods.get(0));
        else if (specialtyNames != null && !specialtyNames.isEmpty()) activities.add("12:00   Thử " + specialtyNames.get(0));
        if (sights.size() > 1) add(activities, coordinates, "14:30", sights.get(1));
        else if (!cafes.isEmpty()) add(activities, coordinates, "15:00", cafes.get(0));
        if (foods.size() > 1) add(activities, coordinates, "18:30", foods.get(1));
        else if (!cafes.isEmpty() && sights.size() > 1) add(activities, coordinates, "17:30", cafes.get(0));
        return new Plan(activities, coordinates);
    }

    private static List<PlaceIndex.Entry> available(List<PlaceIndex.Entry> source, Set<String> planned) {
        List<PlaceIndex.Entry> result = new ArrayList<>();
        if (source == null) return result;
        Set<String> seen = new HashSet<>();
        for (PlaceIndex.Entry entry : source) {
            if (entry == null || planned.contains(entry.foldedTitle()) || !seen.add(entry.foldedTitle())) continue;
            result.add(entry);
        }
        return result;
    }

    private static void add(List<String> activities, List<PlaceIndex.Entry> coordinates,
                             String time, PlaceIndex.Entry entry) {
        activities.add(time + "   " + entry.title());
        coordinates.add(entry);
    }

    static String time(String entry) {
        return entry != null && entry.length() >= 5 ? entry.substring(0, 5) : "09:00";
    }

    static String title(String entry) {
        if (entry == null) return "";
        return entry.length() >= 5 ? entry.substring(5).trim() : entry.trim();
    }

    private ItineraryPlanner() {}
}
