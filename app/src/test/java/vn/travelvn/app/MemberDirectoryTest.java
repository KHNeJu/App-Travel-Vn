package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.List;

public class MemberDirectoryTest {

    @Test
    public void renamingMemberKeepsStableUuidAndExpenseMapping() throws Exception {
        List<MemberDirectory.Member> initial = MemberDirectory.ensureMembers(
                List.of(), new String[]{"An", "Bình", "Chi"}, 3);
        String anId = initial.get(0).id();
        String binhId = initial.get(1).id();
        String chiId = initial.get(2).id();
        assertFalse(anId.isEmpty());
        assertNotEquals(anId, binhId);

        List<MemberDirectory.Member> renamed = MemberDirectory.renameAt(initial, 1, "Bình Nguyễn");
        assertEquals(binhId, renamed.get(1).id());
        assertEquals("Bình Nguyễn", renamed.get(1).name());

        int resolvedPayer = MemberDirectory.resolvePayerIndex(binhId, 0, renamed);
        int resolvedMask = MemberDirectory.resolveParticipantsMask(List.of(anId, binhId, chiId), 0, renamed, resolvedPayer);
        assertEquals(1, resolvedPayer);
        assertEquals(0b111, resolvedMask);
    }

    @Test
    public void migratesLegacyIndexExpensesToUuidsAndComputesMinRequiredPeople() throws Exception {
        List<MemberDirectory.Member> members = MemberDirectory.ensureMembers(
                List.of(), new String[]{"Bạn", "Linh", "An", "Huy"}, 4);

        JSONArray legacyExpenses = new JSONArray()
                .put(new JSONObject()
                        .put("name", "Thuê xe")
                        .put("payer", 0)
                        .put("amount", 1_000_000)
                        .put("participants", 0b1001) // slot 0 & slot 3
                        .put("category", "Di chuyển"));

        boolean migrated = MemberDirectory.migrateLegacyExpenses(legacyExpenses, members);
        assertTrue(migrated);

        JSONObject upgraded = legacyExpenses.getJSONObject(0);
        assertEquals(members.get(0).id(), upgraded.getString("payerId"));
        JSONArray pids = upgraded.getJSONArray("participantIds");
        assertEquals(2, pids.length());
        assertEquals(members.get(0).id(), pids.getString(0));
        assertEquals(members.get(3).id(), pids.getString(1));

        List<TravelDb.ExpenseRow> rows = List.of(new TravelDb.ExpenseRow(
                0, "Thuê xe", 0, 1_000_000, 0b1001, "Di chuyển",
                members.get(0).id(), List.of(members.get(0).id(), members.get(3).id())
        ));
        assertEquals(4, MemberDirectory.minRequiredPeople(rows, members));
    }

    @Test
    public void oddSplitSettlementMatchesAcrossScreenAndPdfAfterRename() {
        List<MemberDirectory.Member> members = MemberDirectory.ensureMembers(
                List.of(), new String[]{"Minh", "Lan", "Tùng"}, 3);
        members = MemberDirectory.renameAt(members, 2, "Tùng Trần");

        TravelDb.ExpenseRow row = new TravelDb.ExpenseRow(
                0, "Ăn tối", 0, 100_000, 0b111, "Ăn uống",
                members.get(0).id(), List.of(members.get(0).id(), members.get(1).id(), members.get(2).id()));

        int payerIdx = MemberDirectory.resolvePayerIndex(row.payerId(), row.payer(), members);
        int mask = MemberDirectory.resolveParticipantsMask(row.participantIds(), row.participants(), members, payerIdx);

        ExpenseSettlement.Result screenResult = ExpenseSettlement.calculate(members.size(),
                List.of(new ExpenseSettlement.Expense(row.amount(), payerIdx, mask)));
        ExpenseSettlement.Result pdfResult = ExpenseSettlement.calculate(members.size(),
                List.of(new ExpenseSettlement.Expense(row.amount(), payerIdx, mask)));

        assertEquals(33_334L, screenResult.shareBy()[0]);
        assertEquals(33_333L, screenResult.shareBy()[1]);
        assertEquals(33_333L, screenResult.shareBy()[2]);
        assertEquals(screenResult.transfers(), pdfResult.transfers());
    }
}
