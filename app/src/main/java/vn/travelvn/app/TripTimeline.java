package vn.travelvn.app;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.List;

/** Groups saved trips by schedule without depending on Android views or Activity state. */
final class TripTimeline {
    record Groups<T>(List<T> ongoing, List<T> upcoming, List<T> unscheduled, List<T> finished) {
        Groups {
            ongoing = List.copyOf(ongoing);
            upcoming = List.copyOf(upcoming);
            unscheduled = List.copyOf(unscheduled);
            finished = List.copyOf(finished);
        }
    }

    static <T extends TripRepository.TripValues> Groups<T> classify(List<T> trips, long todayStart) {
        List<T> ongoing = new ArrayList<>();
        List<T> upcoming = new ArrayList<>();
        List<T> unscheduled = new ArrayList<>();
        List<T> finished = new ArrayList<>();
        if (trips != null) for (T trip : trips) {
            if (trip == null || trip.id().isEmpty()) continue;
            if (trip.startAt() == 0) {
                unscheduled.add(trip);
                continue;
            }
            long endDay = addDays(trip.startAt(), Math.max(0, trip.days() - 1));
            if (todayStart >= trip.startAt() && todayStart <= endDay) ongoing.add(trip);
            else if (trip.startAt() > todayStart) upcoming.add(trip);
            else finished.add(trip);
        }
        upcoming.sort(Comparator.comparingLong(TripRepository.TripValues::startAt));
        finished.sort(Comparator.comparingLong(TripRepository.TripValues::startAt).reversed());
        return new Groups<>(ongoing, upcoming, unscheduled, finished);
    }

    static int currentDay(TripRepository.TripValues trip, long todayStart) {
        return (int) Math.max(0, Math.min(trip.days() - 1,
                (todayStart - trip.startAt()) / 86_400_000L));
    }

    static long daysUntil(TripRepository.TripValues trip, long todayStart) {
        return Math.max(1, (trip.startAt() - todayStart + 86_399_999L) / 86_400_000L);
    }

    private static long addDays(long timestamp, int days) {
        Calendar date = Calendar.getInstance();
        date.setTimeInMillis(timestamp);
        date.add(Calendar.DAY_OF_YEAR, days);
        return date.getTimeInMillis();
    }

    private TripTimeline() {}
}
