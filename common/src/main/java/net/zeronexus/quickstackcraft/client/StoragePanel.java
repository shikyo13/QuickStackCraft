package net.zeronexus.quickstackcraft.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.GuiGraphics;

public final class StoragePanel {
    public static final int GOLD = 0xFFFFD477;
    public static final int AQUA = 0xFF71E4E8;
    public static final int CORAL = 0xFFFF927C;
    public static final int PAPER = 0xFFF2F1E7;
    public static final int LABEL = 0xFFB1C1CA;
    public static final int EDGE = 0xFF080D11;
    public static final int SLOTS = 0xFF10191F;

    public static void draw(GuiGraphics g, int x, int y, int width, int height) {
        int r = x + width, b = y + height;
        g.fill(x + 2, y + 3, r + 2, b + 3, 0x64000000);
        g.fill(x, y, r, b, EDGE);
        g.fill(x + 1, y + 1, r - 1, b - 1, 0xFF405059);
        g.fill(x + 2, y + 2, r - 2, b - 3, 0xFF1B272E);
        g.fill(x + 2, y + 2, r - 2, y + 21, 0xFF293841);
        g.fill(x + 2, y + 21, r - 2, y + 22, EDGE);
        g.fill(x + 1, y + 1, r - 1, y + 2, 0xFF798892);
        stud(g, x + 5, y + 10);
        stud(g, r - 8, y + 10);
    }

    private static void stud(GuiGraphics g, int x, int y) {
        g.fill(x, y + 1, x + 3, y + 4, EDGE);
        g.fill(x, y, x + 3, y + 3, 0xFFBD7950);
        g.fill(x, y, x + 2, y + 1, 0xFFFFD69B);
    }

    public static void key(GuiGraphics g, int x, int y, int w, int h, int tint, boolean lit) {
        g.fill(x, y, x + w, y + h, lit ? tint : EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, lit ? 0xFF3C4F59 : 0xFF26353F);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, lit ? 0xFF80919C : 0xFF566A76);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF111C23);
    }

    public static void lens(GuiGraphics g, int x, int y) {
        g.fill(x + 1, y + 1, x + 6, y + 6, 0xFF24788D);
        g.fill(x + 1, y, x + 6, y + 1, AQUA);
        g.fill(x, y + 1, x + 1, y + 6, AQUA);
        g.fill(x + 6, y + 1, x + 7, y + 6, AQUA);
        g.fill(x + 1, y + 6, x + 6, y + 7, AQUA);
        g.fill(x + 2, y + 2, x + 4, y + 3, PAPER);
        g.fill(x + 6, y + 6, x + 8, y + 8, 0xFFCE8047);
        g.fill(x + 7, y + 7, x + 9, y + 9, GOLD);
    }

    public static void tab(GuiGraphics g, Font font, int x, int y, int width, Component label,
                           int color, boolean selected, boolean hovered) {
        key(g, x, y, width, 19, selected ? color : PAPER, selected || hovered);
        if (selected) g.fill(x + 2, y + 16, x + width - 2, y + 18, color);
        g.drawCenteredString(font, label, x + width / 2, y + 5, selected ? color : PAPER);
    }

    static void right(GuiGraphics g, Font font, Component value, int x, int y, int color) {
        g.drawString(font, value, x - font.width(value), y, color, false);
    }

    public static void columns(GuiGraphics g, Font font, int left, int top, int width, boolean history, boolean source) {
        int right = left + width - 18;
        lens(g, left + 15, top + 55);
        g.drawString(font, Component.translatable("quickstackcraft.find.item"), left + 16, top + 74, LABEL, false);
        if (history) {
            right(g, font, Component.translatable(source ? "quickstackcraft.find.source"
                    : "quickstackcraft.find.destination"), right, top + 74, LABEL);
        } else {
            right(g, font, Component.translatable("quickstackcraft.find.held"), right - 60, top + 74, LABEL);
            right(g, font, Component.translatable("quickstackcraft.find.stored"), right, top + 74, AQUA);
        }
    }

    public static void row(GuiGraphics g, Font font, int x, int y, int width, ItemStack icon,
                           Component label, Component held, Component stored, boolean lit) {
        int right = x + width;
        int color = held == null ? GOLD : AQUA;
        g.fill(x, y, right, y + 20, lit ? 0xFF284856 : SLOTS);
        if (lit) g.fill(x, y, x + 2, y + 20, color);
        g.renderItem(icon, x + 4, y + 2);
        g.drawString(font, label, x + 25, y + 6, PAPER, false);
        if (held != null) right(g, font, held, right - 66, y + 6, LABEL);
        right(g, font, stored, right - 6, y + 6, color);
    }

    public static Button tab(Font font, int x, int y, int width, Component label, Button.OnPress press) {
        return new Button(x, y, width, 19, label, press, message -> message.get()) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
                StoragePanel.tab(g, font, getX(), getY(), getWidth(), getMessage(),
                        AQUA, !active, isHoveredOrFocused());
            }
        };
    }

    private StoragePanel() {}
}
