package vn.travelvn.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Fair integer-VND split and minimum-transfer settlement logic, independent from Android UI. */
final class ExpenseSettlement {
    record Expense(long amount, int payer, int participants) {}
    record Transfer(int from, int to, long amount) {}
    record Result(long[] paidBy, long[] shareBy, long[] balanceBy, List<Transfer> transfers) {
        Result {
            paidBy = paidBy.clone();
            shareBy = shareBy.clone();
            balanceBy = balanceBy.clone();
            transfers = Collections.unmodifiableList(new ArrayList<>(transfers));
        }
        @Override public long[] paidBy() { return paidBy.clone(); }
        @Override public long[] shareBy() { return shareBy.clone(); }
        @Override public long[] balanceBy() { return balanceBy.clone(); }
    }

    static Result calculate(int peopleCount, List<Expense> expenses) {
        if (peopleCount < 1 || peopleCount > 31) throw new IllegalArgumentException("peopleCount must be 1..31");
        long[] paid = new long[peopleCount];
        long[] shares = new long[peopleCount];
        long[] balances = new long[peopleCount];
        int validMask = peopleCount == 31 ? Integer.MAX_VALUE : (1 << peopleCount) - 1;

        if (expenses != null) for (Expense expense : expenses) {
            if (expense == null || expense.amount() <= 0 || expense.payer() < 0 || expense.payer() >= peopleCount) continue;
            int participants = expense.participants() & validMask;
            int count = Integer.bitCount(participants);
            if (count == 0) continue;

            paid[expense.payer()] = Math.addExact(paid[expense.payer()], expense.amount());
            balances[expense.payer()] = Math.addExact(balances[expense.payer()], expense.amount());
            long baseShare = expense.amount() / count;
            long remainder = expense.amount() % count;
            for (int person = 0; person < peopleCount; person++) {
                int bit = 1 << person;
                if ((participants & bit) == 0) continue;
                int position = Integer.bitCount(participants & (bit - 1));
                long share = baseShare + (position < remainder ? 1 : 0);
                shares[person] = Math.addExact(shares[person], share);
                balances[person] = Math.subtractExact(balances[person], share);
            }
        }

        long[] snapshot = balances.clone();
        List<Transfer> transfers = new ArrayList<>();
        while (true) {
            int sender = -1;
            int receiver = -1;
            for (int i = 0; i < peopleCount; i++) {
                if (sender < 0 || balances[i] < balances[sender]) sender = i;
                if (receiver < 0 || balances[i] > balances[receiver]) receiver = i;
            }
            if (sender < 0 || balances[sender] >= 0 || balances[receiver] <= 0) break;
            long amount = Math.min(Math.negateExact(balances[sender]), balances[receiver]);
            transfers.add(new Transfer(sender, receiver, amount));
            balances[sender] += amount;
            balances[receiver] -= amount;
        }
        return new Result(paid, shares, snapshot, transfers);
    }

    /**
     * Masks a participant bitmask to the current member count (1..31).
     * If all previous participants were removed on resize, falls back to the payer so the expense is never silently lost.
     */
    static int sanitizeParticipants(int participants, int peopleCount, int payer) {
        if (peopleCount < 1 || peopleCount > 31) return 0;
        int validMask = peopleCount == 31 ? Integer.MAX_VALUE : (1 << peopleCount) - 1;
        int masked = participants & validMask;
        if (masked == 0 && payer >= 0 && payer < peopleCount) {
            return 1 << payer;
        }
        return masked;
    }

    /**
     * Computes the minimum number of trip members required so no existing expense payer or participant is truncated.
     */
    static int minRequiredPeople(List<Expense> expenses) {
        int min = 1;
        if (expenses == null) return min;
        for (Expense expense : expenses) {
            if (expense == null || expense.amount() <= 0) continue;
            if (expense.payer() >= 0 && expense.payer() + 1 > min) {
                min = expense.payer() + 1;
            }
            int mask = expense.participants();
            if (mask > 0) {
                int highestParticipant = 32 - Integer.numberOfLeadingZeros(mask);
                if (highestParticipant > min) min = highestParticipant;
            }
        }
        return Math.min(31, min);
    }

    private ExpenseSettlement() {}
}
