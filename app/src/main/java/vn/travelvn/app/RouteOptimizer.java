package vn.travelvn.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Pure route-ordering logic, separated from the map screen so it can be tested on the JVM. */
final class RouteOptimizer {
    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    record Stop(double latitude, double longitude) {}
    record Result(List<Integer> order, double beforeMeters, double afterMeters) {
        Result {
            order = Collections.unmodifiableList(new ArrayList<>(order));
        }
    }

    static Result optimize(List<Stop> stops) {
        if (stops == null) throw new IllegalArgumentException("stops is required");
        int count = stops.size();
        List<Integer> original = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Stop stop = stops.get(i);
            if (stop == null || !Double.isFinite(stop.latitude()) || !Double.isFinite(stop.longitude())
                    || stop.latitude() < -90 || stop.latitude() > 90
                    || stop.longitude() < -180 || stop.longitude() > 180) {
                throw new IllegalArgumentException("stop coordinates are invalid");
            }
            original.add(i);
        }
        double before = pathMeters(stops, original);
        if (count < 3) return new Result(original, before, before);

        // Keep the first stop fixed as the starting point. Build a nearest-neighbor route.
        boolean[] used = new boolean[count];
        List<Integer> ordered = new ArrayList<>(count);
        ordered.add(0);
        used[0] = true;
        for (int step = 1; step < count; step++) {
            int previous = ordered.get(ordered.size() - 1);
            int nearest = -1;
            double nearestMeters = Double.MAX_VALUE;
            for (int candidate = 1; candidate < count; candidate++) {
                if (used[candidate]) continue;
                double distance = distanceMeters(stops.get(previous), stops.get(candidate));
                if (distance < nearestMeters) {
                    nearestMeters = distance;
                    nearest = candidate;
                }
            }
            if (nearest < 0) break;
            used[nearest] = true;
            ordered.add(nearest);
        }

        // First-improvement 2-opt; the start remains fixed and every stop stays in the route.
        boolean improved = true;
        int passes = 0;
        int maxPasses = Math.max(1, count * count);
        while (improved && passes++ < maxPasses) {
            improved = false;
            for (int i = 1; i < count - 1 && !improved; i++) {
                for (int k = i + 1; k < count; k++) {
                    double oldEdges = distanceMeters(stops.get(ordered.get(i - 1)), stops.get(ordered.get(i)))
                            + (k + 1 < count
                            ? distanceMeters(stops.get(ordered.get(k)), stops.get(ordered.get(k + 1))) : 0);
                    double newEdges = distanceMeters(stops.get(ordered.get(i - 1)), stops.get(ordered.get(k)))
                            + (k + 1 < count
                            ? distanceMeters(stops.get(ordered.get(i)), stops.get(ordered.get(k + 1))) : 0);
                    if (newEdges + 1.0 < oldEdges) {
                        Collections.reverse(ordered.subList(i, k + 1));
                        improved = true;
                        break;
                    }
                }
            }
        }
        return new Result(ordered, before, pathMeters(stops, ordered));
    }

    static double distanceMeters(Stop a, Stop b) {
        double lat1 = Math.toRadians(a.latitude());
        double lat2 = Math.toRadians(b.latitude());
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(b.longitude() - a.longitude());
        double sinLat = Math.sin(dLat / 2.0);
        double sinLon = Math.sin(dLon / 2.0);
        double h = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLon * sinLon;
        return 2.0 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(Math.min(1.0, h)));
    }

    private static double pathMeters(List<Stop> stops, List<Integer> order) {
        double total = 0;
        for (int i = 1; i < order.size(); i++) {
            total += distanceMeters(stops.get(order.get(i - 1)), stops.get(order.get(i)));
        }
        return total;
    }

    private RouteOptimizer() {}
}
