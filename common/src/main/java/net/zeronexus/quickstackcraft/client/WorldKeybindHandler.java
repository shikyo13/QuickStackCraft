package net.zeronexus.quickstackcraft.client;

import net.zeronexus.quickstackcraft.network.ModNetworking;

import net.minecraft.client.Minecraft;
import net.zeronexus.quickstackcraft.compat.ExternalSlotLocks;
import net.zeronexus.quickstackcraft.network.InventoryActionC2SPacket;
import net.zeronexus.quickstackcraft.network.StorageListActionC2SPacket;

/**
 * Handles global keybinds while no GUI screen is open.
 */
public final class WorldKeybindHandler {

    private WorldKeybindHandler() {}

    public static void tick(Minecraft minecraft) {
        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }

        while (ModKeybinds.QUICK_STACK.consumeClick()) {
            sendInventoryAction(InventoryActionC2SPacket.Action.QUICK_STACK);
        }
        while (ModKeybinds.RESTOCK.consumeClick()) {
            sendInventoryAction(InventoryActionC2SPacket.Action.RESTOCK);
        }
        while (ModKeybinds.DUMP_ALL.consumeClick()) {
            sendInventoryAction(InventoryActionC2SPacket.Action.DUMP);
        }
        while (ModKeybinds.PREVIEW_STORAGE.consumeClick()) {
            ModNetworking.sendToServer(new StorageListActionC2SPacket(
                    StorageListActionC2SPacket.Action.SHOW_NEARBY));
        }
        while (ModKeybinds.CYCLE_STORAGE_LIST.consumeClick()) {
            ModNetworking.sendToServer(new StorageListActionC2SPacket(
                    StorageListActionC2SPacket.Action.CYCLE_LOOKED_AT));
        }
        while (ModKeybinds.FIND_ITEMS.consumeClick()) {
            NearbyItemsScreen.open(null);
        }
        while (ModKeybinds.CONFIG.consumeClick()) {
            QuickStackConfigScreen.open(null);
        }
    }

    private static void sendInventoryAction(InventoryActionC2SPacket.Action action) {
        ModNetworking.sendToServer(new InventoryActionC2SPacket(action, ExternalSlotLocks.snapshot()));
    }
}
