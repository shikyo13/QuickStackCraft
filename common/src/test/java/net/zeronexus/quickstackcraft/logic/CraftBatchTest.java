package net.zeronexus.quickstackcraft.logic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CraftBatchTest {
    @Test
    void boundsSharedStockAndPreservesConstrainedChoices() {
        var choices = List.of(List.of(0, 1), List.of(0), List.of(0));
        var stock = Map.of(0, 17, 1, 36);
        assertEquals(new CraftBatch.Result(8, List.of(1, 0, 0), 0),
                CraftBatch.plan(choices, stock, new int[]{64, 64}, 64));
        assertEquals(1, CraftBatch.plan(choices, stock, new int[]{64, 64}, 1).crafts());
    }

    @Test
    void respectsSlotLimitsAndDoesNotCombineVariantsInOneSlot() {
        var choices = List.of(List.of(0, 1));
        assertEquals(new CraftBatch.Result(16, List.of(1), 0),
                CraftBatch.plan(choices, Map.of(0, 80, 1, 60), new int[]{1, 16}, 64));
        assertEquals(9, CraftBatch.plan(choices, Map.of(0, 9, 1, 8), new int[]{64, 64}, 64).crafts());
    }

    @Test
    void reportsOnlySlotsThatCannotBeFilledForOneCraft() {
        var choices = List.of(List.of(0), List.of(0), List.<Integer>of(), List.of(1));
        assertEquals(new CraftBatch.Result(0, List.of(), 2),
                CraftBatch.plan(choices, Map.of(0, 1, 1, 5), new int[]{64, 16}, 64));
        assertEquals(0, CraftBatch.plan(List.of(), Map.of(), new int[0], 64).crafts());
    }
}
