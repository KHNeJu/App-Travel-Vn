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

    private static List<Long> asList(long[] values) {
        return java.util.Arrays.stream(values).boxed().toList();
    }
}
