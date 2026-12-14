package net.zeronexus.quickstackcraft.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Plans a whole number of crafts without splitting one grid slot between stack variants. */
final class CraftBatch {
    private CraftBatch() {}

    record Result(int crafts, List<Integer> selected, int missingSlots) {}

    static Result plan(List<List<Integer>> choices, Map<Integer, Integer> stock, int[] limits, int cap) {
        if (choices.isEmpty() || cap <= 0) return new Result(0, List.of(), 0);
        int upper = cap;
        for (List<Integer> slot : choices) {
            int capacity = 0;
            for (int group : slot) {
                int count = Math.min(stock.getOrDefault(group, 0), limits[group]);
                capacity = Math.max(capacity, count);
            }
            upper = Math.min(upper, capacity);
        }

        // Always try one craft on a shortfall to count the missing slots, including shared choices.
        int amount = Math.max(1, upper);
        int lower = 1;
        Result best = null;
        do {
            var allocation = allocate(choices, stock, limits, amount);
            if (allocation.complete()) {
                best = new Result(amount, allocation.selected(), 0);
                lower = amount + 1;
            } else {
                if (amount == 1) return new Result(0, List.of(), allocation.missing().size());
                upper = amount - 1;
            }
            // Any complete assignment also works with fewer items per slot.
            amount = lower + (upper - lower) / 2;
        } while (lower <= upper);
        return best;
    }

    private static ChoiceAllocator.Allocation<Integer> allocate(
            List<List<Integer>> choices, Map<Integer, Integer> stock, int[] limits, int amount) {
        if (amount == 1) return ChoiceAllocator.allocate(choices, stock, amount);
        List<List<Integer>> options = new ArrayList<>(choices.size());
        for (List<Integer> slot : choices) {
            List<Integer> eligible = new ArrayList<>();
            for (Integer group : slot) {
                if (limits[group] >= amount && stock.getOrDefault(group, 0) >= amount) {
                    eligible.add(group);
                }
            }
            options.add(eligible);
        }
        return ChoiceAllocator.allocate(options, stock, amount);
    }
}
