package vn.travelvn.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Persistence boundary for trip records; the Android screen owns presentation only. */
final class TripRepository {
    interface TripValues {
        String id();
        String title();
        String destination();
        int days();
        int people();
        long budget();
        String interests();
        long startAt();
        List<String> stops();
        boolean manual();
    }

    private final TravelDb database;

    TripRepository(Context context) {
        database = TravelDb.get(context.getApplicationContext());
    }

    void migrateLegacyData(SharedPreferences preferences) {
        database.migrateFromPrefsIfNeeded(preferences);
    }

    List<TravelDb.TripRow> loadTrips() {
        return new ArrayList<>(database.loadTrips());
    }

    JSONArray saveTrips(List<? extends TripValues> trips) throws JSONException {
        JSONArray snapshot = new JSONArray();
        for (TripValues trip : trips) {
            if (trip.id().isEmpty()) continue;
            database.upsertTrip(new TravelDb.TripRow(trip.id(), trip.title(), trip.destination(), trip.days(),
                    trip.people(), trip.budget(), trip.interests(), trip.startAt(), trip.stops(), trip.manual()));
            snapshot.put(new JSONObject().put("id", trip.id()).put("title", trip.title())
                    .put("destination", trip.destination()).put("days", trip.days()).put("people", trip.people())
                    .put("budget", trip.budget()).put("interests", trip.interests()).put("startAt", trip.startAt())
                    .put("stops", new JSONArray(trip.stops())).put("manual", trip.manual()));
        }
        return snapshot;
    }

    void deleteTrip(String tripId) {
        database.deleteTrip(tripId);
    }
}
