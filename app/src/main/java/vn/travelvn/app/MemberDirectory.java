package vn.travelvn.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * S4 — Quản lý danh sách thành viên với UUID ổn định và chuyển đổi dữ liệu khoản chi cũ (chỉ số -> UUID).
 * Giữ tương thích hai chiều: mỗi khoản chi lưu đồng thời payerId/participantIds lẫn payer/participants.
 */
final class MemberDirectory {
    record Member(String id, String name) {}

    private MemberDirectory() {}

    static List<Member> fromJson(JSONArray array) {
        List<Member> out = new ArrayList<>();
        if (array == null) return out;
        Set<String> seen = new LinkedHashSet<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject obj = array.optJSONObject(i);
            if (obj == null) continue;
            String id = obj.optString("id", "").trim();
            String name = obj.optString("name", "").trim();
            if (id.isEmpty() || !seen.add(id)) continue;
            out.add(new Member(id, name.isEmpty() ? ("Thành viên " + (out.size() + 1)) : name));
        }
        return out;
    }

    static JSONArray toJson(List<Member> members) throws JSONException {
        JSONArray out = new JSONArray();
        if (members == null) return out;
        for (Member member : members) {
            out.put(new JSONObject().put("id", member.id()).put("name", member.name()));
        }
        return out;
    }

    /**
     * Đảm bảo mỗi vị trí thành viên 0..targetCount-1 có một UUID ổn định.
     * - Giữ nguyên UUID của các thành viên đã có kể cả khi đổi tên.
     * - Cập nhật tên hiển thị theo legacyNames nếu có.
     * - Sinh UUID mới khi tăng số thành viên.
     */
    static List<Member> ensureMembers(List<Member> existing, String[] legacyNames, int targetCount) {
        int count = Math.max(1, targetCount);
        List<Member> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String legacyName = legacyNames != null && i < legacyNames.length && legacyNames[i] != null
                    ? legacyNames[i].trim() : "";
            if (existing != null && i < existing.size()) {
                Member prev = existing.get(i);
                String finalName = !legacyName.isEmpty() ? legacyName : prev.name();
                result.add(new Member(prev.id(), finalName));
            } else {
                String fallback = !legacyName.isEmpty() ? legacyName : (i == 0 ? "Bạn" : "Thành viên " + (i + 1));
                result.add(new Member(UUID.randomUUID().toString(), fallback));
            }
        }
        return result;
    }

    /** Đổi tên thành viên theo chỉ số mà vẫn giữ nguyên UUID ổn định. */
    static List<Member> renameAt(List<Member> existing, int index, String newName) {
        List<Member> copy = new ArrayList<>(existing);
        if (index >= 0 && index < copy.size() && newName != null && !newName.trim().isEmpty()) {
            copy.set(index, new Member(copy.get(index).id(), newName.trim()));
        }
        return copy;
    }

    static String[] namesOf(List<Member> members) {
        String[] names = new String[members.size()];
        for (int i = 0; i < members.size(); i++) names[i] = members.get(i).name();
        return names;
    }

    static int indexOfId(List<Member> members, String memberId) {
        if (members == null || memberId == null || memberId.isEmpty()) return -1;
        for (int i = 0; i < members.size(); i++) {
            if (memberId.equals(members.get(i).id())) return i;
        }
        return -1;
    }

    static int resolvePayerIndex(String payerId, int legacyPayer, List<Member> members) {
        if (members == null || members.isEmpty()) return -1;
        int byId = indexOfId(members, payerId);
        if (byId >= 0) return byId;
        if (legacyPayer >= 0 && legacyPayer < members.size()) return legacyPayer;
        return -1;
    }

    static int resolveParticipantsMask(List<String> participantIds, int legacyMask,
                                       List<Member> members, int resolvedPayer) {
        if (members == null || members.isEmpty()) return 0;
        if (participantIds != null && !participantIds.isEmpty()) {
            Map<String, Integer> indexMap = new HashMap<>();
            for (int i = 0; i < members.size(); i++) indexMap.put(members.get(i).id(), i);
            int mask = 0;
            for (String pid : participantIds) {
                Integer idx = indexMap.get(pid);
                if (idx != null && idx >= 0 && idx < 31) mask |= (1 << idx);
            }
            if (mask != 0) return mask;
        }
        return ExpenseSettlement.sanitizeParticipants(legacyMask, members.size(), resolvedPayer);
    }

    static List<String> idsFromMask(int mask, List<Member> members) {
        List<String> ids = new ArrayList<>();
        if (members == null) return ids;
        for (int i = 0; i < members.size() && i < 31; i++) {
            if ((mask & (1 << i)) != 0) ids.add(members.get(i).id());
        }
        return ids;
    }

    static List<String> parseIdList(JSONArray array) {
        List<String> ids = new ArrayList<>();
        if (array == null) return ids;
        for (int i = 0; i < array.length(); i++) {
            String s = array.optString(i, "").trim();
            if (!s.isEmpty()) ids.add(s);
        }
        return ids;
    }

    /**
     * Chuyển đổi danh sách khoản chi cũ (chỉ có payer/participants dạng chỉ số) sang lưu kèm payerId/participantIds.
     * Trả về true nếu có ít nhất 1 khoản chi được nâng cấp.
     */
    static boolean migrateLegacyExpenses(JSONArray rawExpenses, List<Member> members) throws JSONException {
        if (rawExpenses == null || members == null || members.isEmpty()) return false;
        boolean changed = false;
        for (int i = 0; i < rawExpenses.length(); i++) {
            JSONObject obj = rawExpenses.optJSONObject(i);
            if (obj == null) continue;
            String payerId = obj.optString("payerId", "").trim();
            int legacyPayer = obj.optInt("payer", 0);
            int resolvedPayer = resolvePayerIndex(payerId, legacyPayer, members);
            if (resolvedPayer >= 0) {
                String expectedPayerId = members.get(resolvedPayer).id();
                if (!expectedPayerId.equals(payerId)) {
                    obj.put("payerId", expectedPayerId);
                    changed = true;
                }
                if (obj.optInt("payer", -1) != resolvedPayer) {
                    obj.put("payer", resolvedPayer);
                    changed = true;
                }
            }
            JSONArray existingPids = obj.optJSONArray("participantIds");
            List<String> parsedPids = parseIdList(existingPids);
            int legacyMask = obj.optInt("participants", 0);
            if (parsedPids.isEmpty() && resolvedPayer >= 0) {
                int sanitized = ExpenseSettlement.sanitizeParticipants(legacyMask, members.size(), resolvedPayer);
                List<String> migratedIds = idsFromMask(sanitized, members);
                obj.put("participantIds", new JSONArray(migratedIds));
                obj.put("participants", sanitized);
                changed = true;
            } else if (!parsedPids.isEmpty() && resolvedPayer >= 0) {
                int resolvedMask = resolveParticipantsMask(parsedPids, legacyMask, members, resolvedPayer);
                if (resolvedMask != legacyMask) {
                    obj.put("participants", resolvedMask);
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** Tính số thành viên tối thiểu cần giữ dựa trên cả UUID thành viên và chỉ số cũ. */
    static int minRequiredPeople(List<TravelDb.ExpenseRow> rows, List<Member> members) {
        int min = 1;
        if (rows == null) return min;
        for (TravelDb.ExpenseRow row : rows) {
            if (row == null || row.amount() <= 0) continue;
            int payerIdx = resolvePayerIndex(row.payerId(), row.payer(), members);
            if (payerIdx >= 0) min = Math.max(min, payerIdx + 1);
            int mask = resolveParticipantsMask(row.participantIds(), row.participants(), members,
                    Math.max(0, payerIdx));
            if (mask > 0) {
                int highestSlot = 32 - Integer.numberOfLeadingZeros(mask);
                min = Math.max(min, highestSlot);
            }
        }
        return min;
    }
}
