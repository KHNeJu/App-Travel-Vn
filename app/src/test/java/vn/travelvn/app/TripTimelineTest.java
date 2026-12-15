package vn.travelvn.app;

import org.junit.Test;

import java.util.Calendar;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class TripTimelineTest {
    private record Trip(String id, long startAt, int days) implements TripRepository.TripValues {
        @Override public String title() { return id; }
        @Override public String destination() { return "Huế"; }
        @Override public int people() { return 1; }
        @Override public long budget() { return 0; }
        @Override public String interests() { return ""; }
        @Override public List<String> stops() { return List.of(); }
        @Override public boolean manual() { return false; }
    }

    @Test public void groupsTripsAndOrdersScheduledGroups() {
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        long todayStart = today.getTimeInMillis();
        Calendar date = (Calendar) today.clone();
        date.add(Calendar.DAY_OF_YEAR, 3);
        Trip soon = new Trip("soon", date.getTimeInMillis(), 1);
        date.add(Calendar.DAY_OF_YEAR, 2);
        Trip later = new Trip("later", date.getTimeInMillis(), 1);
        date.setTimeInMillis(todayStart);
        date.add(Calendar.DAY_OF_YEAR, -5);
        Trip old = new Trip("old", date.getTimeInMillis(), 1);
        Trip ongoing = new Trip("ongoing", todayStart, 2);
        Trip unscheduled = new Trip("unscheduled", 0, 2);
        Trip sample = new Trip("", todayStart, 1);

        TripTimeline.Groups<Trip> groups = TripTimeline.classify(
                List.of(later, unscheduled, sample, old, soon, ongoing), todayStart);
        assertEquals(List.of(ongoing), groups.ongoing());
        assertEquals(List.of(soon, later), groups.upcoming());
        assertEquals(List.of(unscheduled), groups.unscheduled());
        assertEquals(List.of(old), groups.finished());
        assertSame(soon, groups.upcoming().get(0));
        assertEquals(0, TripTimeline.currentDay(ongoing, todayStart));
        assertEquals(3, TripTimeline.daysUntil(soon, todayStart));
    }
}
