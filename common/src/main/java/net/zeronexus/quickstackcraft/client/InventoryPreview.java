package net.zeronexus.quickstackcraft.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.InventoryMenu;
import net.zeronexus.quickstackcraft.client.tutorial.TutorialHover;
import net.zeronexus.quickstackcraft.compat.ExternalSlotLocks;
import net.zeronexus.quickstackcraft.compat.RecipeViewerTransferHelper;

/** A type match is a candidate. The server checks stack data, access and free space. */
public final class InventoryPreview {
    private int action = -1;
    private int previousCount = -1;
    private long candidates;
    private long tick = Long.MIN_VALUE;

    static boolean eligible(int action, int slot, long locked, int size, int limit, boolean available) {
        if (slot < 0 || slot >= 36 || size <= 0 || (locked & 1L << slot) != 0) return false;
        return switch (action) {
            case 0 -> slot >= 9 && available;
            case 1 -> available && size < limit;
            case 2 -> slot >= 9;
            default -> false;
        };
    }

    public void update(Button[] keys, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        int selected = -1;
        if (mc.player != null && keys != null && keys[0].visible) {
            for (int i = 0; i < 3; i++) {
                if (keys[i].isMouseOver(mouseX, mouseY)
                        || (keys[i].isFocused() && mc.getLastInputType().isKeyboard())) {
                    selected = i;
                    break;
                }
            }
        }
        if (selected < 0) { action = -1; return; }
        long now = mc.player.level().getGameTime();
        boolean changed = action != selected;
        if (!changed && tick == now) return;
        tick = now;
        action = selected;
        if (action != 2) RecipeViewerTransferHelper.requestNearbyRefreshIfNeeded(mc.player);
        boolean pending = action != 2 && !NearbyItemsCache.received();
        candidates = 0;
        if (!pending) {
            var inventory = mc.player.getInventory();
            long locked = ExternalSlotLocks.renderSnapshot();
            for (int slot = 0; slot < 36; slot++) {
                var stack = inventory.getItem(slot);
                if (stack.isEmpty() || ClientFavoritesCache.isFavorited(slot)) continue;
                if (eligible(action, slot, locked, stack.getCount(), stack.getMaxStackSize(),
                        action == 2 || NearbyItemsCache.getAvailable(stack.getItem()) > 0)) {
                    candidates |= 1L << slot;
                }
            }
        }
        int count = pending ? -1 : Long.bitCount(candidates);
        if (!changed && count == previousCount) return;
        previousCount = count;
        String key = action == 0 ? "quick_stack" : action == 1 ? "restock" : "dump_all";
        var label = Component.translatable("quickstackcraft.button." + key);
        var result = pending ? Component.translatable("quickstackcraft.find.loading")
                : Component.translatable("quickstackcraft.preview." + key + (count == 1 ? ".one" : ""), count);
        keys[action].setTooltip(Tooltip.create(label.append("\n").append(result.withStyle(ChatFormatting.AQUA))
                .append("\n").append(Component.translatable("quickstackcraft.preview.rule_" + key))
                .append("\n").append(TutorialHover.hint())));
    }

    public void draw(GuiGraphics g, InventoryMenu menu, int left, int top) {
        if (action < 0 || candidates == 0) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        int color = StorageKey.accent(action);
        g.pose().pushPose();
        g.pose().translate(0, 0, 235);
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            int n = slot.getContainerSlot();
            if (slot.container != player.getInventory() || n < 0 || n >= 36
                    || (candidates & (1L << n)) == 0 || !slot.hasItem()) continue;
            mark(g, left + slot.x, top + slot.y, color);
        }
        g.pose().popPose();
    }

    public static void mark(GuiGraphics g, int x, int y, int color) {
        g.fill(x, y, x + 16, y + 16, 0x30000000 | (color & 0xFFFFFF));
        g.fill(x, y, x + 6, y + 2, color);
        g.fill(x, y + 2, x + 2, y + 6, color);
        g.fill(x + 10, y + 14, x + 16, y + 16, color);
        g.fill(x + 14, y + 10, x + 16, y + 14, color);
    }
}
