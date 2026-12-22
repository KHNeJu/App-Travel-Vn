package vn.travelvn.app;

import android.content.Context;
import android.location.Location;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PlaceIndex {
    record Entry(String area, String areaKey, String category, String title, String foldedTitle,
                 String description, String illustration, boolean osm, double lat, double lon,
                 boolean hasLocation) {}

    record Coords(double lat, double lon) {}
    record NearbyPlace(Entry entry, double distanceMeters) {}

    private static final class Snapshot {
        final List<Entry> all;
        final Map<String, List<Entry>> byArea;
        final Map<String, Coords> areaCenters;

        Snapshot(List<Entry> all, Map<String, List<Entry>> byArea, Map<String, Coords> areaCenters) {
            this.all = all;
            this.byArea = byArea;
            this.areaCenters = areaCenters;
        }
    }

    private static final Object LOCK = new Object();
    private static volatile Snapshot cached;

    static void warmUp(Context context) {
        if (cached != null) return;
        Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                load(app);
            } catch (IOException ignored) {
                // Lazy load will retry on demand if warm-up fails.
            }
        }, "travel-place-index").start();
    }

    static List<Entry> search(Context context, String area, String category, String query) throws IOException {
        Snapshot data = load(context);
        String key = PlaceFeed.areaKey(area);
        String search = TravelCatalog.fold(query == null ? "" : query.trim());
        List<String> searchKeys = searchAreaKeys(key);
        List<Entry> localPlaces = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String areaKey : searchKeys) {
            List<Entry> areaEntries = data.byArea.get(areaKey);
            if (areaEntries == null) continue;
            for (Entry entry : areaEntries) {
                if (!PlaceFeed.matchesCategory(category, entry.category())) continue;
                if (!search.isEmpty() && !entry.foldedTitle().contains(search)) continue;
                if (seen.add(entry.foldedTitle())) localPlaces.add(entry);
            }
        }
        if (!localPlaces.isEmpty()) {
            rankEntries(localPlaces, category, search);
            return localPlaces;
        }
        if (search.length() < 3) return localPlaces;

        List<Entry> otherAreas = new ArrayList<>();
        String searchFolded = search.replaceAll("[^a-z0-9 ]", " ").trim();
        for (Entry entry : data.all) {
            if (searchKeys.contains(entry.areaKey())) continue;
            if (!PlaceFeed.matchesCategory(category, entry.category())) continue;
            boolean matchTitle = entry.foldedTitle().contains(search);
            boolean matchArea = !searchFolded.isEmpty() && (entry.areaKey().contains(searchFolded)
                    || TravelCatalog.fold(entry.area()).contains(searchFolded));
            if (!matchTitle && !matchArea) continue;
            otherAreas.add(entry);
            if (otherAreas.size() >= 80) break;
        }
        rankEntries(otherAreas, category, search);
        return otherAreas;
    }

    private static List<String> searchAreaKeys(String areaKey) {
        List<String> keys = new ArrayList<>(2);
        keys.add(areaKey);
        String childCity = switch (areaKey) {
            case "lam dong" -> "da lat";
            case "khanh hoa" -> "nha trang";
            case "kien giang" -> "phu quoc";
            case "quang nam" -> "hoi an";
            case "lao cai" -> "sa pa";
            case "binh dinh" -> "quy nhon";
            case "binh thuan" -> "mui ne";
            default -> "";
        };
        if (!childCity.isEmpty()) keys.add(childCity);
        return keys;
    }

    static void rankEntries(List<Entry> entries, String category, String search) {
        boolean allCategory = "Tất cả".equals(category);
        entries.sort(Comparator.comparingInt((Entry e) -> scoreEntry(e, allCategory, search)).reversed());
    }

    private static int scoreEntry(Entry e, boolean allCategory, String search) {
        int score = 0;
        if (!e.osm()) score += 120;
        if (!e.illustration().isEmpty()) score += 45;
        if (!e.description().isEmpty()) score += 25;
        if (e.hasLocation()) score += 10;
        // Boost descriptive Vietnamese food/stay names over obscure single-word OSM names
        if (e.osm()) {
            String f = e.foldedTitle();
            if (f.length() >= 8 && f.contains(" ")) score += 6;
            if (e.category().contains("Ăn uống") && (f.contains("pho") || f.contains("bun") || f.contains("banh")
                    || f.contains("com") || f.contains("hai san") || f.contains("lau") || f.contains("nem") || f.contains("mi "))) {
                score += 12;
            }
        }
        if (allCategory && (e.category().contains("Tham quan") || e.category().contains("Thiên nhiên")
                || e.category().contains("Biển") || e.category().contains("Lịch sử"))) {
            score += 5;
        }
        if (!search.isEmpty()) {
            if (e.foldedTitle().equals(search)) score += 60;
            else if (e.foldedTitle().startsWith(search)) score += 25;
        }
        return score;
    }

    static Coords lookup(Context context, String area, String title) {
        if (title == null || title.trim().isEmpty()) return null;
        TravelCatalog.Place catalogPlace = TravelCatalog.place(area == null ? "" : area, title);
        if (catalogPlace != null) return new Coords(catalogPlace.lat(), catalogPlace.lon());

        Snapshot data;
        try {
            data = load(context);
        } catch (IOException error) {
            return null;
        }
        String folded = TravelCatalog.fold(title);
        if (folded.isEmpty()) return null;

        Set<String> candidateAreas = relatedAreaKeys(area);

        // Pass 1: exact title match inside the trip's area (or paired city/province)
        for (String areaKey : candidateAreas) {
            List<Entry> list = data.byArea.get(areaKey);
            if (list == null) continue;
            for (Entry entry : list) {
                if (entry.hasLocation() && entry.foldedTitle().equals(folded)) {
                    return new Coords(entry.lat(), entry.lon());
                }
            }
        }

        // Pass 2: exact title match across all 10,528 places
        for (Entry entry : data.all) {
            if (entry.hasLocation() && entry.foldedTitle().equals(folded)) {
                return new Coords(entry.lat(), entry.lon());
            }
        }

        // Pass 3: careful word-boundary match inside the trip's area for phrases like "Ghé Chợ Đà Lạt"
        if (folded.length() >= 5) {
            String paddedTitle = " " + folded.replaceAll("[^a-z0-9 ]", " ") + " ";
            Entry bestContained = null;
            Entry bestContaining = null;
            for (String areaKey : candidateAreas) {
                List<Entry> list = data.byArea.get(areaKey);
                if (list == null) continue;
                for (Entry entry : list) {
                    if (!entry.hasLocation() || entry.foldedTitle().length() < 5) continue;
                    String paddedEntry = " " + entry.foldedTitle().replaceAll("[^a-z0-9 ]", " ") + " ";
                    if (paddedTitle.contains(paddedEntry)) {
                        if (bestContained == null || entry.foldedTitle().length() > bestContained.foldedTitle().length()) {
                            bestContained = entry;
                        }
                    } else if (paddedEntry.contains(paddedTitle)) {
                        if (bestContaining == null || entry.foldedTitle().length() < bestContaining.foldedTitle().length()) {
                            bestContaining = entry;
                        }
                    }
                }
            }
            Entry match = bestContained != null ? bestContained : bestContaining;
            if (match != null) return new Coords(match.lat(), match.lon());
        }
        return null;
    }

    static Coords areaCenter(Context context, String area) {
        if (area == null || area.trim().isEmpty()) return null;
        TravelCatalog.Destination dest = TravelCatalog.destination(area);
        if (dest != null) return new Coords(dest.lat(), dest.lon());
        try {
            Snapshot data = load(context);
            for (String areaKey : relatedAreaKeys(area)) {
                Coords center = data.areaCenters.get(areaKey);
                if (center != null) return center;
            }
        } catch (IOException ignored) {
            return null;
        }
        return null;
    }

    static Coords centroid(Context context, String area, Iterable<String> stopTitles) {
        double sumLat = 0;
        double sumLon = 0;
        int count = 0;
        if (stopTitles != null) {
            for (String title : stopTitles) {
                Coords c = lookup(context, area, title);
                if (c != null) {
                    sumLat += c.lat();
                    sumLon += c.lon();
                    count++;
                }
            }
        }
        if (count > 0) return new Coords(sumLat / count, sumLon / count);
        return areaCenter(context, area);
    }

    static List<NearbyPlace> nearest(Context context, String area, String category,
                                     double lat, double lon, double maxMeters, int limit,
                                     Set<String> excludeFoldedTitles) {
        List<NearbyPlace> all = new ArrayList<>();
        try {
            List<Entry> entries = search(context, area, category, "");
            float[] dist = new float[1];
            for (Entry entry : entries) {
                if (!entry.hasLocation()) continue;
                if (excludeFoldedTitles != null && excludeFoldedTitles.contains(entry.foldedTitle())) continue;
                Location.distanceBetween(lat, lon, entry.lat(), entry.lon(), dist);
                all.add(new NearbyPlace(entry, dist[0]));
            }
        } catch (IOException ignored) {
            return all;
        }
        all.sort(Comparator.comparingDouble(NearbyPlace::distanceMeters));
        if (maxMeters > 0) {
            List<NearbyPlace> within = new ArrayList<>();
            for (NearbyPlace item : all) {
                if (item.distanceMeters() <= maxMeters) {
                    within.add(item);
                    if (within.size() >= limit) break;
                }
            }
            if (!within.isEmpty()) return within;
        }
        return all.subList(0, Math.min(limit, all.size()));
    }

    static List<NearbyPlace> nearestGlobal(Context context, String category, double lat, double lon, int limit) {
        List<NearbyPlace> all = new ArrayList<>();
        try {
            Snapshot data = load(context);
            float[] dist = new float[1];
            Set<String> seen = new java.util.HashSet<>();
            for (Entry entry : data.all) {
                if (!entry.hasLocation()) continue;
                if (!PlaceFeed.matchesCategory(category, entry.category())) continue;
                if (!seen.add(entry.foldedTitle() + "@" + entry.areaKey())) continue;
                Location.distanceBetween(lat, lon, entry.lat(), entry.lon(), dist);
                all.add(new NearbyPlace(entry, dist[0]));
            }
        } catch (IOException ignored) {
            return all;
        }
        all.sort(Comparator.comparingDouble(NearbyPlace::distanceMeters));
        return all.subList(0, Math.min(limit, all.size()));
    }

    private static Set<String> relatedAreaKeys(String area) {
        Set<String> keys = new LinkedHashSet<>();
        if (area == null || area.trim().isEmpty()) return keys;
        String key = PlaceFeed.areaKey(area);
        keys.add(key);
        String paired = switch (key) {
            case "da lat" -> "lam dong";
            case "lam dong" -> "da lat";
            case "nha trang" -> "khanh hoa";
            case "khanh hoa" -> "nha trang";
            case "phu quoc" -> "kien giang";
            case "kien giang" -> "phu quoc";
            case "hoi an" -> "quang nam";
            case "quang nam" -> "hoi an";
            case "sa pa" -> "lao cai";
            case "lao cai" -> "sa pa";
            case "quy nhon" -> "binh dinh";
            case "binh dinh" -> "quy nhon";
            case "mui ne" -> "binh thuan";
            case "binh thuan" -> "mui ne";
            default -> "";
        };
        if (!paired.isEmpty()) keys.add(paired);
        return keys;
    }

    private static Snapshot load(Context context) throws IOException {
        Snapshot current = cached;
        if (current != null) return current;
        synchronized (LOCK) {
            if (cached != null) return cached;
            List<Entry> all = new ArrayList<>(10600);
            Map<String, List<Entry>> byArea = new HashMap<>(96);
            Map<String, List<Double>> latsByArea = new HashMap<>(96);
            Map<String, List<Double>> lonsByArea = new HashMap<>(96);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    context.getAssets().open("places-vn.tsv"), StandardCharsets.UTF_8))) {
                String line;
                String currentArea = "";
                String currentAreaKey = "";
                List<Entry> currentList = null;
                while ((line = reader.readLine()) != null) {
                    String[] fields = line.split("\t", -1);
                    if (fields.length < 3) continue;
                    String area = fields[0];
                    if (!area.equals(currentArea)) {
                        currentArea = area;
                        currentAreaKey = PlaceFeed.areaKey(area);
                        currentList = byArea.computeIfAbsent(currentAreaKey, k -> new ArrayList<>());
                    }
                    String category = fields[1];
                    String title = fields[2];
                    String description = fields.length > 3 ? fields[3] : "";
                    String illustration = fields.length > 4 ? fields[4] : "";
                    boolean osm = fields.length > 5 && "osm".equals(fields[5]);
                    double lat = 0;
                    double lon = 0;
                    boolean hasLocation = false;
                    if (fields.length > 7 && !fields[6].isEmpty() && !fields[7].isEmpty()) {
                        try {
                            lat = Double.parseDouble(fields[6]);
                            lon = Double.parseDouble(fields[7]);
                            hasLocation = true;
                        } catch (NumberFormatException ignored) {
                            // Keep entry without coordinates if malformed.
                        }
                    }
                    Entry entry = new Entry(area, currentAreaKey, category, title, TravelCatalog.fold(title),
                            description, illustration, osm, lat, lon, hasLocation);
                    all.add(entry);
                    currentList.add(entry);
                    if (hasLocation) {
                        latsByArea.computeIfAbsent(currentAreaKey, k -> new ArrayList<>()).add(lat);
                        lonsByArea.computeIfAbsent(currentAreaKey, k -> new ArrayList<>()).add(lon);
                    }
                }
            }
            Map<String, Coords> centers = new HashMap<>(latsByArea.size());
            for (Map.Entry<String, List<Double>> item : latsByArea.entrySet()) {
                List<Double> lats = item.getValue();
                List<Double> lons = lonsByArea.get(item.getKey());
                if (lats.isEmpty() || lons == null || lons.isEmpty()) continue;
                Collections.sort(lats);
                Collections.sort(lons);
                centers.put(item.getKey(), new Coords(lats.get(lats.size() / 2), lons.get(lons.size() / 2)));
            }
            cached = new Snapshot(all, byArea, centers);
            return cached;
        }
    }

    private PlaceIndex() {}
}
