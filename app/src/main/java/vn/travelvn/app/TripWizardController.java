package vn.travelvn.app;

import android.os.Bundle;

import java.util.Calendar;
import java.util.LinkedHashSet;

/** Owns the create-trip wizard's draft state, navigation and Android saved-state mapping. */
final class TripWizardController {
    private static final int STEP_COUNT = 5;
    int step = -1;
    String destination = "";
    long startAt;
    long endAt;
    long budget;
    int travelers = 1;
    String lodging = "";
    final LinkedHashSet<String> stops = new LinkedHashSet<>();

    void begin(String suggestedDestination, String firstStop) {
        step = 0;
        destination = suggestedDestination == null ? "" : suggestedDestination;
        startAt = 0;
        endAt = 0;
        budget = 0;
        travelers = 1;
        lodging = "";
        stops.clear();
        if (firstStop != null && !firstStop.isEmpty()) stops.add(firstStop);
    }

    void next() {
        if (step >= 0 && step < STEP_COUNT - 1) step++;
    }

    static int stepCount() { return STEP_COUNT; }

    boolean back() {
        if (step <= 0) {
            step = -1;
            return false;
        }
        step--;
        return true;
    }

    void close() { step = -1; }

    void reset() {
        step = -1;
        destination = "";
        startAt = endAt = budget = 0;
        travelers = 1;
        lodging = "";
        stops.clear();
    }

    int dayCount() {
        for (int days = 1; days <= 14; days++) if (addDays(startAt, days - 1) >= endAt) return days;
        return 15;
    }

    void restore(Bundle state) {
        if (state == null) return;
        step = state.getInt("wizardStep", -1);
        destination = state.getString("destination", "");
        startAt = state.getLong("startAt");
        endAt = state.getLong("endAt");
        budget = state.getLong("tripBudget");
        travelers = Math.max(1, state.getInt("travelers", 1));
        lodging = state.getString("chosenLodging", "");
        stops.clear();
        java.util.ArrayList<String> restoredStops = state.getStringArrayList("chosenStops");
        if (restoredStops != null) stops.addAll(restoredStops);
    }

    void save(Bundle state) {
        state.putInt("wizardStep", step);
        state.putString("destination", destination);
        state.putLong("startAt", startAt);
        state.putLong("endAt", endAt);
        state.putLong("tripBudget", budget);
        state.putInt("travelers", travelers);
        state.putString("chosenLodging", lodging);
        state.putStringArrayList("chosenStops", new java.util.ArrayList<>(stops));
    }

    private static long addDays(long timestamp, int days) {
        Calendar date = Calendar.getInstance();
        date.setTimeInMillis(timestamp);
        date.add(Calendar.DAY_OF_YEAR, days);
        return date.getTimeInMillis();
    }
}
