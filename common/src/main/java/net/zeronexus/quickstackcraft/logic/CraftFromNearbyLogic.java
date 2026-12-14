package net.zeronexus.quickstackcraft.logic;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.zeronexus.quickstackcraft.util.ContainerAccess;
import net.zeronexus.quickstackcraft.util.InventoryUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Resolves and places a server-owned crafting recipe from inventory and nearby storage.
 */
public final class CraftFromNearbyLogic {

    private static final int MAX_TRANSFER_COUNT = 64;

    private CraftFromNearbyLogic() {}

    public static boolean clearGridForPreview(Player player, List<Slot> craftSlots,
                                              IntPredicate isProtected) {
        Inventory inventory = player.getInventory();
        if (!canClearGrid(inventory, craftSlots, isProtected)
                || !clearGrid(inventory, craftSlots, isProtected)) {
            return false;
        }
        inventory.setChanged();
        return true;
    }

    public static CraftResult execute(Player player, List<Optional<Ingredient>> ingredients,
                                      List<Slot> craftSlots, List<ContainerAccess> containers,
                                      IntPredicate isProtected, boolean maxTransfer) {
        Plan plan = createPlan(ingredients, craftSlots,
                collectAvailable(player, craftSlots, containers, isProtected), maxTransfer);
        int needed = plan.gridSlots().size();
        if (plan.amount() == 0) {
            return new CraftResult(0, needed, 0, plan.missing(), false);
        }

        if (craftSlots.stream().anyMatch(Slot::hasItem)) {
            if (!clearGridForPreview(player, craftSlots, isProtected)) {
                return new CraftResult(0, needed, 0, 0, true);
            }
            // Moving the old grid into inventory can change which variants have priority.
            plan = createPlan(ingredients, craftSlots,
                    collectAvailable(player, craftSlots, containers, isProtected), maxTransfer);
            if (plan.amount() == 0) {
                return new CraftResult(0, needed, 0, plan.missing(), false);
            }
        }

        Set<ContainerAccess> usedContainers = new HashSet<>();
        List<ItemStack> extracted = new ArrayList<>(plan.stacks().size());
        for (ItemStack selected : plan.stacks()) {
            int pulled = extractSelected(player.getInventory(), containers, selected,
                    plan.amount(), isProtected, usedContainers);
            if (pulled != plan.amount()) {
                if (pulled > 0) {
                    extracted.add(selected.copyWithCount(pulled));
                }
                restoreExtracted(player, craftSlots, extracted, isProtected);
                markChanged(usedContainers);
                return new CraftResult(0, needed);
            }
            extracted.add(selected);
        }

        for (int i = 0; i < plan.gridSlots().size(); i++) {
            craftSlots.get(plan.gridSlots().get(i)).set(extracted.get(i));
        }
        player.getInventory().setChanged();
        markChanged(usedContainers);

        return new CraftResult(needed, needed, plan.amount(), 0, false);
    }

    private static Plan createPlan(List<Optional<Ingredient>> ingredients, List<Slot> craftSlots,
                                   StackGroups groups, boolean maxTransfer) {
        List<Integer> requiredGridSlots = new ArrayList<>();
        for (int i = 0; i < Math.min(ingredients.size(), craftSlots.size()); i++) {
            Optional<Ingredient> ingredient = ingredients.get(i);
            if (ingredient.isPresent() && !ingredient.get().isEmpty()) {
                requiredGridSlots.add(i);
            }
        }

        Map<Integer, Integer> available = new HashMap<>();
        int[] limits = new int[groups.size()];
        for (int i = 0; i < groups.size(); i++) {
            available.put(i, groups.count(i));
            limits[i] = groups.stack(i).getMaxStackSize();
        }

        List<List<Integer>> options = new ArrayList<>(requiredGridSlots.size());
        for (int gridSlot : requiredGridSlots) {
            Ingredient ingredient = ingredients.get(gridSlot).orElseThrow();
            List<Integer> matches = new ArrayList<>();
            for (int group = 0; group < groups.size(); group++) {
                if (ingredient.test(groups.stack(group))) matches.add(group);
            }
            options.add(matches);
        }

        var batch = CraftBatch.plan(options, available, limits, maxTransfer ? MAX_TRANSFER_COUNT : 1);
        List<ItemStack> selected = new ArrayList<>(batch.selected().size());
        for (int group : batch.selected()) {
            selected.add(groups.stack(group).copyWithCount(batch.crafts()));
        }
        return new Plan(requiredGridSlots, selected, batch.crafts(), batch.missingSlots());
    }

    private static StackGroups collectAvailable(Player player, List<Slot> craftSlots,
                                                     List<ContainerAccess> containers,
                                                     IntPredicate isProtected) {
        StackGroups groups = new StackGroups();
        Inventory inventory = player.getInventory();
        for (int slot = InventoryUtil.HOTBAR_START; slot < InventoryUtil.MAIN_INV_END; slot++) {
            if (!isProtected.test(slot)) {
                groups.add(inventory.getItem(slot));
            }
        }
        for (Slot craftSlot : craftSlots) {
            groups.add(craftSlot.getItem());
        }
        for (ContainerAccess access : containers) {
            Container container = access.container();
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                groups.add(container.getItem(slot));
            }
        }
        return groups;
    }

    private static boolean canClearGrid(Inventory inventory, List<Slot> craftSlots,
                                        IntPredicate isProtected) {
        List<ItemStack> simulated = new ArrayList<>(InventoryUtil.MAIN_INV_END);
        for (int slot = InventoryUtil.HOTBAR_START; slot < InventoryUtil.MAIN_INV_END; slot++) {
            simulated.add(inventory.getItem(slot).copy());
        }
        for (Slot craftSlot : craftSlots) {
            if (!insertIntoInventory(simulated, craftSlot.getItem(), isProtected).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static boolean clearGrid(Inventory inventory, List<Slot> craftSlots,
                                     IntPredicate isProtected) {
        for (Slot craftSlot : craftSlots) {
            if (!craftSlot.hasItem()) {
                continue;
            }
            ItemStack removed = craftSlot.remove(craftSlot.getItem().getCount());
            ItemStack remainder = insertIntoInventory(inventory, removed, isProtected);
            if (!remainder.isEmpty()) {
                craftSlot.set(remainder);
                return false;
            }
        }
        return true;
    }

    private static int extractSelected(Inventory inventory, List<ContainerAccess> containers,
                                       ItemStack selected, int amount, IntPredicate isProtected,
                                       Set<ContainerAccess> usedContainers) {
        int remaining = amount;
        for (int slot = InventoryUtil.HOTBAR_START;
             slot < InventoryUtil.MAIN_INV_END && remaining > 0; slot++) {
            if (isProtected.test(slot)) {
                continue;
            }
            ItemStack existing = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(existing, selected)) {
                ItemStack removed = inventory.removeItem(slot, Math.min(existing.getCount(), remaining));
                remaining -= removed.getCount();
            }
        }

        for (ContainerAccess access : containers) {
            if (remaining == 0) {
                break;
            }
            int before = remaining;
            remaining = extractFromContainer(access.container(), selected, remaining);
            if (remaining < before) {
                usedContainers.add(access);
            }
        }
        return amount - remaining;
    }

    private static int extractFromContainer(Container container, ItemStack selected, int remaining) {
        for (int slot = 0; slot < container.getContainerSize() && remaining > 0; slot++) {
            ItemStack existing = container.getItem(slot);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, selected)) {
                ItemStack removed = container.removeItem(slot, Math.min(existing.getCount(), remaining));
                remaining -= removed.getCount();
            }
        }
        return remaining;
    }

    private static ItemStack insertIntoInventory(Inventory inventory, ItemStack stack,
                                                 IntPredicate isProtected) {
        ItemStack remaining = stack.copy();
        for (int slot = InventoryUtil.HOTBAR_START;
             slot < InventoryUtil.MAIN_INV_END && !remaining.isEmpty(); slot++) {
            if (isProtected.test(slot)) {
                continue;
            }
            ItemStack existing = inventory.getItem(slot);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                int moved = Math.min(existing.getMaxStackSize() - existing.getCount(), remaining.getCount());
                if (moved > 0) {
                    existing.grow(moved);
                    remaining.shrink(moved);
                }
            }
        }
        for (int slot = InventoryUtil.HOTBAR_START;
             slot < InventoryUtil.MAIN_INV_END && !remaining.isEmpty(); slot++) {
            if (isProtected.test(slot) || !inventory.getItem(slot).isEmpty()) {
                continue;
            }
            int moved = Math.min(remaining.getMaxStackSize(), remaining.getCount());
            inventory.setItem(slot, remaining.copyWithCount(moved));
            remaining.shrink(moved);
        }
        return remaining;
    }

    private static ItemStack insertIntoInventory(List<ItemStack> inventory, ItemStack stack,
                                                 IntPredicate isProtected) {
        ItemStack remaining = stack.copy();
        for (int slot = 0; slot < inventory.size() && !remaining.isEmpty(); slot++) {
            if (isProtected.test(slot)) {
                continue;
            }
            ItemStack existing = inventory.get(slot);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                int moved = Math.min(existing.getMaxStackSize() - existing.getCount(), remaining.getCount());
                if (moved > 0) {
                    existing.grow(moved);
                    remaining.shrink(moved);
                }
            }
        }
        for (int slot = 0; slot < inventory.size() && !remaining.isEmpty(); slot++) {
            if (isProtected.test(slot) || !inventory.get(slot).isEmpty()) {
                continue;
            }
            int moved = Math.min(remaining.getMaxStackSize(), remaining.getCount());
            inventory.set(slot, remaining.copyWithCount(moved));
            remaining.shrink(moved);
        }
        return remaining;
    }

    private static void restoreExtracted(Player player, List<Slot> craftSlots,
                                         List<ItemStack> extracted, IntPredicate isProtected) {
        Inventory inventory = player.getInventory();
        for (ItemStack stack : extracted) {
            ItemStack remainder = insertIntoInventory(inventory, stack, isProtected);
            for (Slot craftSlot : craftSlots) {
                if (remainder.isEmpty()) {
                    break;
                }
                if (!craftSlot.hasItem()) {
                    craftSlot.set(remainder);
                    remainder = ItemStack.EMPTY;
                }
            }
            if (!remainder.isEmpty()) {
                player.drop(remainder, false);
            }
        }
    }

    private static void markChanged(Set<ContainerAccess> containers) {
        for (ContainerAccess container : containers) {
            container.container().setChanged();
        }
    }

    private record Plan(List<Integer> gridSlots, List<ItemStack> stacks, int amount, int missing) {}

    public record CraftResult(int placed, long needed, int crafts, int missing, boolean gridFull) {
        public CraftResult(int placed, long needed) {
            this(placed, needed, placed > 0 && placed == needed ? 1 : 0, 0, false);
        }

        public boolean isComplete() {
            return crafts > 0 && placed == needed;
        }
    }
}
