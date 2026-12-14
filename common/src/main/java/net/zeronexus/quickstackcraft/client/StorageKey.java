package net.zeronexus.quickstackcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.zeronexus.quickstackcraft.client.tutorial.TutorialHover;

public final class StorageKey extends Button {
    private final int index;

    private StorageKey(int x, int y, int index, Component label, OnPress press) {
        super(x, y, 12, 12, label, press, DEFAULT_NARRATION);
        this.index = index;
    }

    public static StorageKey letter(int x, int y, int index, String text, OnPress press) {
        return new StorageKey(x, y, index, Component.literal(text), press);
    }

    public static StorageKey find(int x, int y, OnPress press) {
        Component label = Component.translatable("quickstackcraft.find.open");
        var button = new StorageKey(x, y, 3, label, press);
        button.setTooltip(Tooltip.create(label.copy().append("\n")
                .append(Component.translatable("quickstackcraft.find.help")).append("\n").append(TutorialHover.hint())));
        return button;
    }

    public static int accent(int index) {
        return switch (index) {
            case 0 -> StoragePanel.GOLD;
            case 2 -> StoragePanel.CORAL;
            default -> StoragePanel.AQUA;
        };
    }

    public static StorageKey settings(int x, int y, OnPress press) {
        return new StorageKey(x, y, 4, Component.translatable("quickstackcraft.button.config"), press);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = getX(), y = getY();
        boolean hover = isHoveredOrFocused();
        int color = index == 4 ? 0xFFE1E9ED : accent(index);
        StoragePanel.key(g, x, y, getWidth(), getHeight(), color, hover);
        if (index == 4) UiIcon.SETTINGS.render(g, x, y, color);
        else if (index == 3) StoragePanel.lens(g, x + 1, y + 1);
        else g.drawCenteredString(Minecraft.getInstance().font, getMessage(), x + 6, y + 2, color);
    }
}
