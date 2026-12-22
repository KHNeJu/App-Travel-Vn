package vn.travelvn.app;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;

public class ExpenseSettlementTest {
    @Test
    public void splitsRemainderDeterministicallyAndBalancesEveryone() {
        ExpenseSettlement.Result result = ExpenseSettlement.calculate(3, List.of(
                new ExpenseSettlement.Expense(1_000, 0, 0b111)));

        assertEquals(List.of(334L, 333L, 333L), asList(result.shareBy()));
        assertEquals(List.of(666L, -333L, -333L), asList(result.balanceBy()));
        assertEquals(2, result.transfers().size());
        assertEquals(666L, result.transfers().stream().mapToLong(ExpenseSettlement.Transfer::amount).sum());
    }

    @Test
    public void onlySelectedPeopleShareAndInvalidExpensesAreIgnored() {
        ExpenseSettlement.Result result = ExpenseSettlement.calculate(3, List.of(
                new ExpenseSettlement.Expense(101, 0, 0b101),
                new ExpenseSettlement.Expense(-5, 0, 0b111),
                new ExpenseSettlement.Expense(400, 7, 0b111)));

        assertEquals(List.of(51L, 0L, 50L), asList(result.shareBy()));
        assertEquals(List.of(50L, 0L, -50L), asList(result.balanceBy()));
        assertEquals(new ExpenseSettlement.Transfer(2, 0, 50), result.transfers().get(0));
    }

    @Test
    public void rejectsImpossibleGroupSizes() {
        try {
            ExpenseSettlement.calculate(0, List.of());
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("expected invalid group size to be rejected");
    }

    @Test
    public void minRequiredPeopleTracksBothPayerAndHighestParticipantBit() {
        int min = ExpenseSettlement.minRequiredPeople(List.of(
                new ExpenseSettlement.Expense(300_000, 0, 0b1001), // person index 3 participates -> needs >= 4
                new ExpenseSettlement.Expense(150_000, 1, 0b0011)
        ));
        assertEquals(4, min);
    }

    @Test
    public void sanitizeParticipantsTrimsOutOfRangeBitsAndFallsBackToPayer() {
        // Mask has bit 3 (index 3) only, resized to 2 members with payer 1 -> fallback to payer bit (0b10)
        assertEquals(0b10, ExpenseSettlement.sanitizeParticipants(0b1000, 2, 1));
        // Mask has bits 0 and 3, resized to 3 members -> keeps bit 0 (0b001)
        assertEquals(0b001, ExpenseSettlement.sanitizeParticipants(0b1001, 3, 0));
    }

    private static List<Long> asList(long[] values) {
        return java.util.Arrays.stream(values).boxed().toList();
    }
}
