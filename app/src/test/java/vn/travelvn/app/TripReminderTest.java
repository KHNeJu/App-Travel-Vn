package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TripReminderTest {
    @Test
    public void schedulesOneDayBeforeAtNineHoursOffsetWhenInFuture() {
        long now = 1_700_000_000_000L;
        long startAt = now + 5L * 24 * 60 * 60 * 1000L;
        long trigger = TripReminder.computeDepartureTrigger(startAt, now);
        assertEquals(startAt - 24L * 60 * 60 * 1000L + 9L * 60 * 60 * 1000L, trigger);
        assertTrue(trigger > now);
    }

    @Test
    public void clampsPastDepartureReminderToNearFuture() {
        long now = 1_700_000_000_000L;
        long startAt = now - 3_600_000L;
        long trigger = TripReminder.computeDepartureTrigger(startAt, now);
        assertEquals(now + 10_000L, trigger);
    }

    @Test
    public void computesStableDistinctCodesPerTripId() {
        int a1 = TripReminder.codeForTrip("trip-hue");
        int a2 = TripReminder.codeForTrip("trip-hue");
        int b = TripReminder.codeForTrip("trip-danang");
        assertEquals(a1, a2);
        assertNotEquals(a1, b);
        assertTrue(a1 >= 1000);
    }
}
