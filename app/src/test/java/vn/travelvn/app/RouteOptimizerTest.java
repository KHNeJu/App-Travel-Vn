package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

public class RouteOptimizerTest {
    @Test
    public void keepsTheFirstStopAndShortensAReversedMiddleLeg() {
        List<RouteOptimizer.Stop> stops = List.of(
                new RouteOptimizer.Stop(0, 0),
                new RouteOptimizer.Stop(0, 2),
                new RouteOptimizer.Stop(0, 1));

        RouteOptimizer.Result result = RouteOptimizer.optimize(stops);

        assertEquals(Integer.valueOf(0), result.order().get(0));
        assertEquals(List.of(0, 2, 1), result.order());
        assertTrue(result.afterMeters() < result.beforeMeters());
        assertEquals(Set.of(0, 1, 2), new HashSet<>(result.order()));
    }

    @Test
    public void routesWithFewerThanThreeStopsRemainInInputOrder() {
        RouteOptimizer.Result result = RouteOptimizer.optimize(List.of(
                new RouteOptimizer.Stop(10, 106), new RouteOptimizer.Stop(11, 107)));
        assertEquals(List.of(0, 1), result.order());
        assertEquals(result.beforeMeters(), result.afterMeters(), 0.001);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsInvalidCoordinates() {
        RouteOptimizer.optimize(List.of(new RouteOptimizer.Stop(91, 0)));
    }
}
