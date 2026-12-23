package vn.travelvn.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Khách đồng bộ chuyến đi nhóm với Travel VN Backend:
 * CRUD chuyến đi, tạo/thu hồi mã mời, tham gia bằng mã, phân quyền, xử lý xung đột phiên bản (409) & xóa dữ liệu tài khoản.
 */
final class GroupSyncClient {

    record SyncOutcome(boolean ok, boolean conflict, String message, JSONObject trip, int currentVersion) {}

    static JSONObject buildTripPayload(Context context, SharedPreferences prefs, TripRepository repo,
                                       TripRepository.TripValues trip, String[] memberNames) throws JSONException {
        JSONObject plans = new JSONObject();
        JSONObject done = new JSONObject();
        for (int d = 0; d < trip.days(); d++) {
            List<String> acts = repo.hasSavedActivities(trip.id(), d)
                    ? repo.loadActivities(trip.id(), d)
                    : parseStringList(prefs.getString("plan:" + trip.id() + ":" + d, "[]"));
            plans.put(Integer.toString(d), new JSONArray(acts));
            done.put(Integer.toString(d), new JSONArray(repo.loadDoneStops(trip.id(), d)));
        }
        JSONArray expArr = new JSONArray();
        for (TravelDb.ExpenseRow row : repo.loadExpenses(trip.id())) {
            expArr.put(new JSONObject()
                    .put("name", row.name())
                    .put("payer", row.payer())
                    .put("payerId", row.payerId())
                    .put("amount", row.amount())
                    .put("participants", row.participants())
                    .put("participantIds", new JSONArray(row.participantIds()))
                    .put("category", row.category()));
        }
        JSONArray namesArr = new JSONArray();
        if (memberNames != null) for (String n : memberNames) namesArr.put(n);
        JSONArray memberDirArr = MemberDirectory.toJson(repo.loadTripMembers(trip.id()));

        return new JSONObject()
                .put("title", trip.title())
                .put("destination", trip.destination())
                .put("days", trip.days())
                .put("people", trip.people())
                .put("budget", trip.budget())
                .put("interests", trip.interests())
                .put("startAt", trip.startAt())
                .put("stops", new JSONArray(trip.stops()))
                .put("manual", trip.manual())
                .put("plans", plans)
                .put("done", done)
                .put("expenses", expArr)
                .put("memberNames", namesArr)
                .put("memberDirectory", memberDirArr)
                .put("packing", parseArray(prefs.getString("packing_items:" + trip.id(), "[]")));
    }

    static SyncOutcome pushTrip(Context context, SharedPreferences prefs, TripRepository repo,
                                TripRepository.TripValues trip, String[] memberNames, int forceVersion) {
        try {
            TravelDb.SyncMetaRow meta = repo.loadSyncMeta(trip.id());
            JSONObject data = buildTripPayload(context, prefs, repo, trip, memberNames);
            TravelCloud.Response res;
            if (meta == null || meta.cloudId().isEmpty()) {
                res = TravelCloud.backendRequest(context, "POST", "/api/trips",
                        new JSONObject().put("id", trip.id()).put("data", data));
            } else {
                int ver = forceVersion > 0 ? forceVersion : Math.max(1, meta.version());
                res = TravelCloud.backendRequest(context, "PUT", "/api/trips/" + meta.cloudId(),
                        new JSONObject().put("version", ver).put("data", data));
            }
            if (res.status() == 200 || res.status() == 201) {
                JSONObject cloudTrip = res.body().optJSONObject("trip");
                if (cloudTrip != null) saveCloudMeta(repo, trip.id(), cloudTrip, "synced");
                repo.markSyncQueueDoneForTrip(trip.id());
                return new SyncOutcome(true, false, "Đã đồng bộ lên máy chủ (v"
                        + (cloudTrip != null ? cloudTrip.optInt("version", 1) : 1) + ").", cloudTrip,
                        cloudTrip != null ? cloudTrip.optInt("version", 1) : 1);
            }
            if (res.status() == 409) {
                int curVer = res.body().optInt("currentVersion", 1);
                JSONObject serverTrip = res.body().optJSONObject("trip");
                if (meta != null) {
                    repo.saveSyncMeta(new TravelDb.SyncMetaRow(trip.id(), meta.cloudId(), meta.version(),
                            meta.role(), "conflict", meta.inviteCode(), meta.membersJson(), meta.lastSyncedAt()));
                }
                return new SyncOutcome(false, true,
                        res.body().optString("error", "Phát hiện xung đột phiên bản trên máy chủ."),
                        serverTrip, curVer);
            }
            return new SyncOutcome(false, false,
                    res.body().optString("error", "Chưa đồng bộ được (HTTP " + res.status() + ")."), null, 0);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Không thể kết nối máy chủ đồng bộ.", null, 0);
        }
    }

    static SyncOutcome pullSingleTrip(Context context, TripRepository repo, String tripId) {
        try {
            TravelDb.SyncMetaRow meta = repo.loadSyncMeta(tripId);
            String cloudId = (meta != null && !meta.cloudId().isEmpty()) ? meta.cloudId() : tripId;
            TravelCloud.Response res = TravelCloud.backendRequest(context, "GET", "/api/trips/" + cloudId, null);
            if (res.status() == 200) {
                JSONObject cloudTrip = res.body().optJSONObject("trip");
                return new SyncOutcome(true, false, "Đã tải bản mới nhất.", cloudTrip,
                        cloudTrip != null ? cloudTrip.optInt("version", 1) : 1);
            }
            return new SyncOutcome(false, false, res.body().optString("error", "Chưa tải được chuyến đi."), null, 0);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Mất kết nối máy chủ.", null, 0);
        }
    }

    static SyncOutcome deleteCloudTrip(Context context, String cloudId) {
        if (cloudId == null || cloudId.trim().isEmpty()) {
            return new SyncOutcome(true, false, "Không có mã chuyến Cloud cần xóa.", null, 0);
        }
        try {
            TravelCloud.Response res = TravelCloud.backendRequest(context, "DELETE",
                    "/api/trips/" + URLEncoder.encode(cloudId.trim(), "UTF-8"), null);
            if (res.status() == 200 || res.status() == 204 || res.status() == 404) {
                return new SyncOutcome(true, false, "Đã xóa chuyến đi trên Cloud.", null, 0);
            }
            return new SyncOutcome(false, false,
                    res.body().optString("error", "Chưa xóa được chuyến trên Cloud (HTTP " + res.status() + ")."),
                    null, 0);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Mất kết nối khi xóa chuyến trên Cloud.", null, 0);
        }
    }

    static SyncOutcome pullAllCloudTrips(Context context, SharedPreferences prefs, TripRepository repo) {
        try {
            TravelCloud.Response res = TravelCloud.backendRequest(context, "GET", "/api/trips", null);
            if (res.status() != 200) {
                return new SyncOutcome(false, false,
                        res.body().optString("error", "Chưa tải được danh sách chuyến đi (HTTP " + res.status() + ")."),
                        null, 0);
            }
            JSONArray list = res.body().optJSONArray("trips");
            if (list == null || list.length() == 0) {
                return new SyncOutcome(true, false, "Tài khoản chưa có chuyến đi nào trên Cloud.", null, 0);
            }
            java.util.Set<String> dirtyIds = new java.util.HashSet<>();
            for (SyncQueueLogic.QueueItem q : repo.loadSyncQueue(false)) {
                if (!SyncQueueLogic.STATUS_DONE.equals(q.status())) dirtyIds.add(q.tripId());
            }
            int applied = 0;
            int skippedDirty = 0;
            for (int i = 0; i < list.length(); i++) {
                JSONObject cloudTrip = list.optJSONObject(i);
                if (cloudTrip == null) continue;
                String id = cloudTrip.optString("id", "");
                if (id.isEmpty()) continue;
                if (dirtyIds.contains(id)) {
                    skippedDirty++;
                    continue;
                }
                applyCloudTripToLocal(context, prefs, repo, cloudTrip);
                applied++;
            }
            String msg = "Đã tải " + applied + " chuyến đi từ Cloud."
                    + (skippedDirty > 0 ? " (Giữ nguyên " + skippedDirty + " chuyến đang có thay đổi chờ gửi.)" : "");
            return new SyncOutcome(true, false, msg, null, applied);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Không thể kết nối máy chủ để tải chuyến đi.",
                    null, 0);
        }
    }

    static SyncOutcome createInvite(Context context, TripRepository repo, String tripId, String role) {
        try {
            TravelDb.SyncMetaRow meta = repo.loadSyncMeta(tripId);
            String cloudId = (meta != null && !meta.cloudId().isEmpty()) ? meta.cloudId() : tripId;
            TravelCloud.Response res = TravelCloud.backendRequest(context, "POST",
                    "/api/trips/" + cloudId + "/invites", new JSONObject().put("role", role));
            if (res.status() == 201) {
                JSONObject invite = res.body().optJSONObject("invite");
                String code = invite != null ? invite.optString("code", "") : "";
                if (meta != null && !code.isEmpty()) {
                    repo.saveSyncMeta(new TravelDb.SyncMetaRow(tripId, meta.cloudId(), meta.version(),
                            meta.role(), meta.syncState(), code, meta.membersJson(), System.currentTimeMillis()));
                }
                return new SyncOutcome(true, false, code, invite, 0);
            }
            return new SyncOutcome(false, false, res.body().optString("error", "Chưa tạo được mã mời."), null, 0);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Không thể kết nối máy chủ.", null, 0);
        }
    }

    static SyncOutcome revokeInvite(Context context, TripRepository repo, String tripId, String code) {
        try {
            TravelDb.SyncMetaRow meta = repo.loadSyncMeta(tripId);
            String cloudId = (meta != null && !meta.cloudId().isEmpty()) ? meta.cloudId() : tripId;
            TravelCloud.Response res = TravelCloud.backendRequest(context, "DELETE",
                    "/api/trips/" + cloudId + "/invites/" + code.trim().toUpperCase(java.util.Locale.ROOT), null);
            if (res.status() == 200) {
                if (meta != null) {
                    repo.saveSyncMeta(new TravelDb.SyncMetaRow(tripId, meta.cloudId(), meta.version(),
                            meta.role(), meta.syncState(), "", meta.membersJson(), System.currentTimeMillis()));
                }
                return new SyncOutcome(true, false, "Đã thu hồi mã mời " + code + ".", null, 0);
            }
            return new SyncOutcome(false, false, res.body().optString("error", "Chưa thu hồi được mã mời."), null, 0);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Mất kết nối máy chủ.", null, 0);
        }
    }

    static SyncOutcome joinByCode(Context context, String code) {
        try {
            String clean = code.trim().toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]", "");
            if (clean.length() < 4) return new SyncOutcome(false, false, "Mã mời không hợp lệ.", null, 0);
            TravelCloud.Response res = TravelCloud.backendRequest(context, "POST",
                    "/api/invites/" + clean + "/join", new JSONObject());
            if (res.status() == 200) {
                JSONObject cloudTrip = res.body().optJSONObject("trip");
                return new SyncOutcome(true, false, "Đã tham gia chuyến đi thành công!", cloudTrip,
                        cloudTrip != null ? cloudTrip.optInt("version", 1) : 1);
            }
            return new SyncOutcome(false, false, res.body().optString("error", "Không tham gia được bằng mã này."), null, 0);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Không thể kết nối máy chủ.", null, 0);
        }
    }

    static SyncOutcome updateMemberRole(Context context, TripRepository repo, String tripId, String memberUid, String role) {
        try {
            TravelDb.SyncMetaRow meta = repo.loadSyncMeta(tripId);
            String cloudId = (meta != null && !meta.cloudId().isEmpty()) ? meta.cloudId() : tripId;
            TravelCloud.Response res = TravelCloud.backendRequest(context, "PATCH",
                    "/api/trips/" + cloudId + "/members/" + URLEncoder.encode(memberUid, "UTF-8"),
                    new JSONObject().put("role", role));
            if (res.status() == 200) {
                JSONObject cloudTrip = res.body().optJSONObject("trip");
                if (cloudTrip != null) saveCloudMeta(repo, tripId, cloudTrip, "synced");
                return new SyncOutcome(true, false, "Đã cập nhật quyền thành viên.", cloudTrip,
                        cloudTrip != null ? cloudTrip.optInt("version", 1) : 1);
            }
            return new SyncOutcome(false, false, res.body().optString("error", "Không đổi được quyền thành viên."), null, 0);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Mất kết nối máy chủ.", null, 0);
        }
    }

    static SyncOutcome removeOrLeaveMember(Context context, TripRepository repo, String tripId, String memberUid) {
        try {
            TravelDb.SyncMetaRow meta = repo.loadSyncMeta(tripId);
            String cloudId = (meta != null && !meta.cloudId().isEmpty()) ? meta.cloudId() : tripId;
            TravelCloud.Response res = TravelCloud.backendRequest(context, "DELETE",
                    "/api/trips/" + cloudId + "/members/" + URLEncoder.encode(memberUid, "UTF-8"), null);
            if (res.status() == 200) {
                JSONObject cloudTrip = res.body().optJSONObject("trip");
                if (cloudTrip != null) saveCloudMeta(repo, tripId, cloudTrip, "synced");
                return new SyncOutcome(true, false,
                        res.body().optBoolean("left") ? "Bạn đã rời khỏi chuyến đi." : "Đã xóa thành viên khỏi chuyến.",
                        cloudTrip, cloudTrip != null ? cloudTrip.optInt("version", 1) : 0);
            }
            return new SyncOutcome(false, false, res.body().optString("error", "Không thể thực hiện thao tác."), null, 0);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Mất kết nối máy chủ.", null, 0);
        }
    }

    static SyncOutcome deleteAccountData(Context context) {
        try {
            TravelCloud.Response res = TravelCloud.backendRequest(context, "DELETE", "/api/account/data", null);
            if (res.status() == 200) {
                return new SyncOutcome(true, false, "Đã xóa dữ liệu tài khoản trên máy chủ an toàn.", res.body(), 0);
            }
            return new SyncOutcome(false, false, res.body().optString("error", "Chưa xóa được dữ liệu trên máy chủ."), null, 0);
        } catch (Exception error) {
            return new SyncOutcome(false, false,
                    error.getMessage() != null ? error.getMessage() : "Không thể kết nối máy chủ.", null, 0);
        }
    }

    static String applyCloudTripToLocal(Context context, SharedPreferences prefs, TripRepository repo, JSONObject cloudTrip)
            throws JSONException {
        String id = cloudTrip.getString("id");
        JSONObject data = cloudTrip.getJSONObject("data");
        List<String> stops = parseStringList(data.optJSONArray("stops"));
        int days = Math.max(1, data.optInt("days", 3));
        int people = Math.max(1, data.optInt("people", 1));
        JSONArray membersArr = cloudTrip.optJSONArray("members");
        if (membersArr != null && membersArr.length() > people) people = membersArr.length();

        TravelDb.TripRow row = new TravelDb.TripRow(
                id,
                data.optString("title", "Chuyến đi nhóm"),
                data.optString("destination", "Việt Nam"),
                days,
                people,
                data.optLong("budget", 0),
                data.optString("interests", ""),
                data.optLong("startAt", 0),
                stops,
                data.optBoolean("manual", false)
        );
        repo.upsertTrip(row);

        SharedPreferences.Editor ed = prefs.edit();
        JSONObject plans = data.optJSONObject("plans");
        if (plans != null) {
            Iterator<String> keys = plans.keys();
            while (keys.hasNext()) {
                String dKey = keys.next();
                try {
                    int dIdx = Integer.parseInt(dKey);
                    List<String> acts = parseStringList(plans.optJSONArray(dKey));
                    repo.saveActivities(id, dIdx, acts);
                    ed.putString("plan:" + id + ":" + dIdx, new JSONArray(acts).toString());
                } catch (NumberFormatException ignored) {}
            }
        }
        JSONArray memberDir = data.optJSONArray("memberDirectory");
        if (memberDir != null && memberDir.length() > 0) {
            List<MemberDirectory.Member> restoredMembers = MemberDirectory.fromJson(memberDir);
            if (!restoredMembers.isEmpty()) {
                repo.saveTripMembers(id, prefs, restoredMembers);
            }
        }
        JSONArray expenses = data.optJSONArray("expenses");
        if (expenses != null) {
            repo.saveExpenses(id, expenses);
            ed.putString("expenses:" + id, expenses.toString());
        }
        JSONArray names = data.optJSONArray("memberNames");
        if (names != null && names.length() > 0) {
            ed.putString("members:" + id, names.toString());
        } else if (membersArr != null && membersArr.length() > 0) {
            JSONArray derived = new JSONArray();
            for (int i = 0; i < membersArr.length(); i++) {
                JSONObject m = membersArr.optJSONObject(i);
                if (m != null) derived.put(m.optString("name", "Thành viên " + (i + 1)));
            }
            ed.putString("members:" + id, derived.toString());
        }
        JSONArray packing = data.optJSONArray("packing");
        if (packing != null) {
            ed.putString("packing_items:" + id, packing.toString());
            repo.saveAuxArray("packing_items:" + id, packing);
        }
        ed.apply();
        repo.markSyncQueueDoneForTrip(id);

        // Mirror trip list in SharedPreferences for TripBackup compatibility
        JSONArray tripsArr = new JSONArray();
        for (TravelDb.TripRow t : repo.loadTrips()) {
            tripsArr.put(new JSONObject().put("id", t.id()).put("title", t.title())
                    .put("destination", t.destination()).put("days", t.days()).put("people", t.people())
                    .put("budget", t.budget()).put("interests", t.interests()).put("startAt", t.startAt())
                    .put("stops", new JSONArray(t.stops())).put("manual", t.manual()));
        }
        prefs.edit().putString("trips", tripsArr.toString()).apply();

        saveCloudMeta(repo, id, cloudTrip, "synced");
        return id;
    }

    static void saveCloudMeta(TripRepository repo, String tripId, JSONObject cloudTrip, String state) {
        JSONArray invites = cloudTrip.optJSONArray("invites");
        String code = (invites != null && invites.length() > 0 && invites.optJSONObject(0) != null)
                ? invites.optJSONObject(0).optString("code", "") : "";
        JSONArray members = cloudTrip.optJSONArray("members");
        repo.saveSyncMeta(new TravelDb.SyncMetaRow(
                tripId,
                cloudTrip.optString("id", tripId),
                cloudTrip.optInt("version", 1),
                cloudTrip.optString("role", "owner"),
                state,
                code,
                members != null ? members.toString() : "[]",
                System.currentTimeMillis()
        ));
    }

    private static List<String> parseStringList(String raw) {
        return parseStringList(parseArray(raw));
    }

    private static List<String> parseStringList(JSONArray arr) {
        List<String> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i).trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    private static JSONArray parseArray(String raw) {
        try { return new JSONArray(raw); }
        catch (JSONException error) { return new JSONArray(); }
    }

    private GroupSyncClient() {}
}
