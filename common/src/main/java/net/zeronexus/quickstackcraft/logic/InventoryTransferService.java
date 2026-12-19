package net.zeronexus.quickstackcraft.logic;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.zeronexus.quickstackcraft.util.ContainerAccess;
import net.zeronexus.quickstackcraft.util.InventoryUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Moves item stacks from an explicit set of sources into nearby storage endpoints.
 */
public final class InventoryTransferService {

    public enum DepositMode {
        MATCHING_STORAGE,
        ANY_STORAGE
    }

    private InventoryTransferService() {}

    public static TransferResult movePlayerInventory(
            Player player,
            List<ContainerAccess> destinations,
            boolean preserveHotbar,
            IntPredicate protectedSlot,
            DepositMode mode) {
        return moveInventory(player.getInventory(), destinations, preserveHotbar, protectedSlot, mode);
    }

    static TransferResult moveInventory(Inventory inventory, List<ContainerAccess> destinations,
                                        boolean preserveHotbar, IntPredicate protectedSlot, DepositMode mode) {
        int firstSlot = preserveHotbar ? InventoryUtil.MAIN_INV_START : InventoryUtil.HOTBAR_START;
        Transfer transfer = new Transfer(destinations, mode);
        for (int index = firstSlot; index < InventoryUtil.MAIN_INV_END; index++) {
            if (protectedSlot.test(index)) continue;
            ItemStack stack = inventory.getItem(index);
            if (stack.isEmpty() || !transfer.prepare(stack)) continue;

            // The destination may invoke callbacks that change a live source stack.
            int offered = stack.getCount();
            ItemStack remainder = transfer.deposit(stack.copy());
            int accepted = offered - remainder.getCount();
            if (accepted > 0) inventory.removeItem(index, accepted);
        }
        return transfer.result();
    }

    public static TransferResult moveOpenContainer(
            Player player,
            List<Slot> menuSlots,
            List<ContainerAccess> destinations,
            DepositMode mode) {
        if (destinations.isEmpty()) return TransferResult.EMPTY;

        // Controllers and other adapters may expose the same live stacks at unrelated
        // positions. Exclude the entire view before moving the first stack.
        Set<ItemStack> contents = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Slot slot : menuSlots) {
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty()) contents.add(stack);
        }
        if (contents.isEmpty()) return TransferResult.EMPTY;
        List<ContainerAccess> separate = destinations.stream()
                .filter(target -> !sharesStacks(target, contents)).toList();
        Transfer transfer = new Transfer(separate, mode);
        // Reserve the normal first pull for every slot. Share extra pulls across
        // the whole click so very large upgrades cannot monopolize a server tick.
        int retries = 255;
        for (Slot slot : menuSlots) {
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || !slot.mayPickup(player) || !transfer.prepare(stack)) continue;

            ItemStack original = stack.copy();
            int remaining = original.getCount();
            while (remaining > 0) {
                int request = Math.min(remaining, original.getMaxStackSize());
                ItemStack extracted = slot.remove(request);
                ItemStack current = slot.getItem();
                if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(original, current)) {
                    // A different stack replaced the source during extraction.
                    if (!extracted.isEmpty()) restore(player, slot, extracted.copy());
                    break;
                }
                int debit = remaining - current.getCount();
                if (debit <= 0) break;
                if (debit > request || debit != extracted.getCount()
                        || !ItemStack.isSameItemSameComponents(original, extracted)) {
                    // A handler may return a copy without removing that quantity.
                    restore(player, slot, original.copyWithCount(debit));
                    break;
                }

                ItemStack remainder = transfer.deposit(extracted.copy());
                int accepted = debit - remainder.getCount();
                if (!remainder.isEmpty()) restore(player, slot, remainder);
                if (accepted > 0) slot.onTake(player, original.copyWithCount(accepted));
                remaining -= debit;
                if (accepted < debit || remaining == 0 || retries == 0 || !slot.mayPickup(player)) break;
                // Re-read after callbacks. Never follow refills or a changed item.
                current = slot.getItem();
                if (current.getCount() != remaining || !ItemStack.isSameItemSameComponents(original, current)) break;
                retries--;
            }
        }
        return transfer.result();
    }

    private static boolean sharesStacks(ContainerAccess target, Set<ItemStack> contents) {
        var container = target.container();
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (contents.contains(container.getItem(i))) return true;
        }
        return false;
    }

    private static void restore(Player player, Slot slot, ItemStack remainder) {
        ItemStack current = slot.getItem();
        if (current.isEmpty() || ItemStack.isSameItemSameComponents(current, remainder)) {
            int before = current.getCount();
            int space = slot.getMaxStackSize(remainder) - before;
            if (space > 0) slot.set(remainder.copyWithCount(before + Math.min(space, remainder.getCount())));
            ItemStack stored = slot.getItem();
            if (ItemStack.isSameItemSameComponents(stored, remainder)) {
                remainder.shrink(Math.max(0, stored.getCount() - before));
            }
        }
        if (!remainder.isEmpty()) player.getInventory().placeItemBackInInventory(remainder);
    }

    private static final class Transfer {
        private final List<ContainerAccess> destinations;
        private final DepositMode mode;
        private final Set<ContainerAccess> changed = new LinkedHashSet<>();
        private final TransferSample.Collector samples = new TransferSample.Collector();
        private final List<RankedDestination> matches = new ArrayList<>();
        private int movedItems;

        Transfer(List<ContainerAccess> destinations, DepositMode mode) {
            this.destinations = destinations;
            this.mode = mode;
        }

        boolean prepare(ItemStack stack) {
            if (mode == DepositMode.ANY_STORAGE) return !destinations.isEmpty();
            matches.clear();
            for (ContainerAccess destination : destinations) {
                int count = destination.countItem(stack);
                if (count > 0) matches.add(new RankedDestination(destination, count));
            }
            // Stable ties preserve the scanner's nearest-first order.
            matches.sort(MOST_ITEMS_FIRST);
            return !matches.isEmpty();
        }

        ItemStack deposit(ItemStack offered) {
            ItemStack remainder = offered;
            int size = mode == DepositMode.MATCHING_STORAGE ? matches.size() : destinations.size();
            for (int index = 0; index < size && !remainder.isEmpty(); index++) {
                ContainerAccess destination = mode == DepositMode.MATCHING_STORAGE
                        ? matches.get(index).storage() : destinations.get(index);
                int before = remainder.getCount();
                remainder = destination.insertItem(remainder);
                int accepted = before - remainder.getCount();
                if (accepted > 0) {
                    movedItems += accepted;
                    changed.add(destination);
                    samples.accepted(offered, destination);
                }
            }
            return remainder;
        }

        TransferResult result() {
            return TransferResult.fromChangedContainers(movedItems, changed, samples.result());
        }
    }

    private record RankedDestination(ContainerAccess storage, int count) {}

    private static final Comparator<RankedDestination> MOST_ITEMS_FIRST =
            Comparator.comparingInt(RankedDestination::count).reversed();

}
