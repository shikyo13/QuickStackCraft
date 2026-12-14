package net.zeronexus.quickstackcraft.compat;

import dev.architectury.networking.NetworkManager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.zeronexus.quickstackcraft.client.ClientFavoritesCache;
import net.zeronexus.quickstackcraft.client.NearbyItemsCache;
import net.zeronexus.quickstackcraft.logic.ChoiceAllocator;
import net.zeronexus.quickstackcraft.logic.StackGroups;
import net.zeronexus.quickstackcraft.network.NearbyItemsScanC2SPacket;
import net.zeronexus.quickstackcraft.util.InventoryUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RecipeViewerTransferHelper {

    private RecipeViewerTransferHelper() {}

    public static void requestNearbyRefreshIfNeeded(Player player) {
        long tick = player.level().getGameTime();
        if (NearbyItemsCache.needsRefresh(tick)) {
            NearbyItemsCache.markQueried(tick);
            NetworkManager.sendToServer(new NearbyItemsScanC2SPacket());
        }
    }

    /**
     * Returns the indexes of {@code choices} that cannot be filled from the player's inventory,
     * crafting grid and nearby storage. Entries without any choice are ignored.
     */
    public static List<Integer> missingIngredientSlots(List<List<ItemStack>> choices, Player player) {
        long externalLockedMask = ExternalSlotLocks.snapshot();
        StackGroups groups = collectAvailableItems(player, externalLockedMask);
        List<List<Integer>> allocationOptions = new ArrayList<>();
        List<Integer> requiredSlots = new ArrayList<>();

        for (int slot = 0; slot < choices.size(); slot++) {
            List<ItemStack> slotChoices = choices.get(slot);
            if (slotChoices.stream().noneMatch(stack -> !stack.isEmpty())) {
                continue;
            }

            List<Integer> matchingGroups = new ArrayList<>();
            for (int groupIndex = 0; groupIndex < groups.size(); groupIndex++) {
                ItemStack available = groups.stack(groupIndex);
                if (slotChoices.stream().anyMatch(choice -> !choice.isEmpty()
                        && ItemStack.isSameItemSameComponents(available, choice))) {
                    matchingGroups.add(groupIndex);
                }
            }
            allocationOptions.add(matchingGroups);
            requiredSlots.add(slot);
        }

        Map<Integer, Integer> available = new HashMap<>();
        for (int i = 0; i < groups.size(); i++) {
            available.put(i, groups.count(i));
        }
        return ChoiceAllocator.allocate(allocationOptions, available, 1).missing().stream()
                .map(requiredSlots::get)
                .toList();
    }

    private static StackGroups collectAvailableItems(Player player, long externalLockedMask) {
        StackGroups available = new StackGroups();

        Inventory inventory = player.getInventory();
        for (int slot = InventoryUtil.HOTBAR_START; slot < InventoryUtil.MAIN_INV_END; slot++) {
            if (isProtectedInventorySlot(slot, externalLockedMask)) {
                continue;
            }
            available.add(inventory.getItem(slot));
        }

        if (player.containerMenu instanceof CraftingMenu craftingMenu) {
            for (int slot = 1; slot <= 9; slot++) {
                available.add(craftingMenu.getSlot(slot).getItem());
            }
        } else {
            for (int slot = 1; slot <= 4; slot++) {
                available.add(player.inventoryMenu.getSlot(slot).getItem());
            }
        }

        NearbyItemsCache.forEachItem((item, count) ->
                available.add(new ItemStack(item, count)));
        return available;
    }

    public static boolean isProtectedInventorySlot(int slot, long externalLockedMask) {
        return ClientFavoritesCache.isFavorited(slot) || SlotMask.contains(externalLockedMask, slot);
    }
}
