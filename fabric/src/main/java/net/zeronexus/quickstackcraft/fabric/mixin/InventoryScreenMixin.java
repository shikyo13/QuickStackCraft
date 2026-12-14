package net.zeronexus.quickstackcraft.fabric.mixin;

import dev.architectury.networking.NetworkManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.InventoryMenu;
import net.zeronexus.quickstackcraft.client.InventoryPreview;
import net.zeronexus.quickstackcraft.client.NearbyItemsScreen;
import net.zeronexus.quickstackcraft.client.StorageKey;
import net.zeronexus.quickstackcraft.client.InventoryToolbarLayout;
import net.zeronexus.quickstackcraft.client.ClientPreferences;
import net.zeronexus.quickstackcraft.client.ToolbarPreferences;
import net.zeronexus.quickstackcraft.client.tutorial.TutorialHover;
import net.zeronexus.quickstackcraft.client.QuickStackConfigScreen;
import net.zeronexus.quickstackcraft.compat.ExternalSlotLocks;
import net.zeronexus.quickstackcraft.network.InventoryActionC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends AbstractContainerScreen<InventoryMenu> {

    private InventoryScreenMixin() { super(null, null, Component.empty()); }

    @Unique private int quickstackcraft$lastLeft = Integer.MIN_VALUE;
    @Unique private int quickstackcraft$lastTop;
    @Unique private ToolbarPreferences quickstackcraft$lastPreferences;
    @Unique private boolean quickstackcraft$lastHidden;
    @Unique private boolean quickstackcraft$longTitle;

    @Unique private Button quickstackcraft$findButton;
    @Unique private Button[] quickstackcraft$toolbar;
    @Unique private InventoryPreview quickstackcraft$preview;
    @Unique private Button quickstackcraft$quickStackButton;
    @Unique private Button quickstackcraft$restockButton;
    @Unique private Button quickstackcraft$dumpButton;
    @Unique private Button quickstackcraft$configButton;

    @Inject(method = "init", at = @At("TAIL"))
    private void quickstackcraft$addButtons(CallbackInfo ci) {
        quickstackcraft$lastLeft = Integer.MIN_VALUE;
        quickstackcraft$longTitle = this.font.width(Component.translatable("container.crafting")) > 44;
        int btnY = InventoryToolbarLayout.buttonY(this.topPos);

        quickstackcraft$quickStackButton = StorageKey.letter(
                InventoryToolbarLayout.buttonX(this.leftPos, 0), btnY, 0, InventoryToolbarLayout.QUICK_STACK_LABEL,
                        btn -> net.zeronexus.quickstackcraft.network.ModNetworking.sendToServer(new InventoryActionC2SPacket(
                                InventoryActionC2SPacket.Action.QUICK_STACK, ExternalSlotLocks.snapshot())));
        quickstackcraft$quickStackButton.setTooltip(Tooltip.create(
                Component.translatable("quickstackcraft.button.quick_stack").append("\n").append(TutorialHover.hint())));
        quickstackcraft$quickStackButton.setTooltipDelay(250);

        quickstackcraft$restockButton = StorageKey.letter(
                InventoryToolbarLayout.buttonX(this.leftPos, 1), btnY, 1, InventoryToolbarLayout.RESTOCK_LABEL,
                        btn -> net.zeronexus.quickstackcraft.network.ModNetworking.sendToServer(new InventoryActionC2SPacket(
                                InventoryActionC2SPacket.Action.RESTOCK, ExternalSlotLocks.snapshot())));
        quickstackcraft$restockButton.setTooltip(Tooltip.create(
                Component.translatable("quickstackcraft.button.restock").append("\n").append(TutorialHover.hint())));
        quickstackcraft$restockButton.setTooltipDelay(250);

        quickstackcraft$dumpButton = StorageKey.letter(
                InventoryToolbarLayout.buttonX(this.leftPos, 2), btnY, 2, InventoryToolbarLayout.DUMP_LABEL,
                        btn -> net.zeronexus.quickstackcraft.network.ModNetworking.sendToServer(new InventoryActionC2SPacket(
                                InventoryActionC2SPacket.Action.DUMP, ExternalSlotLocks.snapshot())));
        quickstackcraft$dumpButton.setTooltip(Tooltip.create(
                Component.translatable("quickstackcraft.button.dump_all").append("\n").append(TutorialHover.hint())));
        quickstackcraft$dumpButton.setTooltipDelay(250);

        quickstackcraft$configButton = StorageKey.settings(0, 0, btn -> QuickStackConfigScreen.open(this));
        quickstackcraft$findButton = StorageKey.find(0, 0, btn -> NearbyItemsScreen.open(this));
        this.addRenderableWidget(quickstackcraft$findButton);
        quickstackcraft$preview = new InventoryPreview();
        quickstackcraft$toolbar = new Button[] {quickstackcraft$quickStackButton, quickstackcraft$restockButton,
                quickstackcraft$dumpButton, quickstackcraft$configButton};
        this.addRenderableWidget(quickstackcraft$quickStackButton);
        this.addRenderableWidget(quickstackcraft$restockButton);
        this.addRenderableWidget(quickstackcraft$dumpButton);
        quickstackcraft$configButton.setTooltip(Tooltip.create(
                Component.translatable("quickstackcraft.button.config").append("\n").append(TutorialHover.hint())));
        this.addRenderableWidget(quickstackcraft$configButton);
        quickstackcraft$positionButtons();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void quickstackcraft$updateButtons(GuiGraphics graphics, int mouseX, int mouseY,
                                               float delta, CallbackInfo ci) {
        quickstackcraft$positionButtons();
        if (quickstackcraft$preview != null) quickstackcraft$preview.update(quickstackcraft$toolbar, mouseX, mouseY);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void quickstackcraft$hoverLesson(GuiGraphics graphics, int mouseX, int mouseY,
                                            float delta, CallbackInfo ci) {
        int chapter = -1;
        if (quickstackcraft$quickStackButton != null && quickstackcraft$quickStackButton.visible) {
            if (quickstackcraft$findButton.isMouseOver(mouseX, mouseY)) chapter = TutorialHover.SEARCH;
            else if (quickstackcraft$quickStackButton.isMouseOver(mouseX, mouseY)) chapter = TutorialHover.STACK;
            else if (quickstackcraft$restockButton.isMouseOver(mouseX, mouseY)) chapter = TutorialHover.RESTOCK;
            else if (quickstackcraft$dumpButton.isMouseOver(mouseX, mouseY)) chapter = TutorialHover.DUMP;
            else if (quickstackcraft$configButton.isMouseOver(mouseX, mouseY)) chapter = TutorialHover.BUTTONS;
        }
        if (quickstackcraft$preview != null) {
            quickstackcraft$preview.draw(graphics, this.menu, this.leftPos, this.topPos);
        }
        TutorialHover.update(this, graphics, mouseX, mouseY, chapter);
    }

    @Unique
    private void quickstackcraft$positionButtons() {
        if (quickstackcraft$quickStackButton == null) {
            return;
        }
        ToolbarPreferences preferences = ClientPreferences.inventoryToolbar();
        boolean hidden = !preferences.visible();
        if (this.width < 379) {
            for (var child : this.children()) {
                if (child instanceof net.minecraft.client.gui.screens.recipebook.RecipeBookComponent book
                        && book.isVisible()) {
                    hidden = true;
                    break;
                }
            }
        }
        if (quickstackcraft$lastLeft == leftPos && quickstackcraft$lastTop == topPos
                && quickstackcraft$lastPreferences == preferences && quickstackcraft$lastHidden == hidden) return;
        quickstackcraft$lastLeft = leftPos;
        quickstackcraft$lastTop = topPos;
        quickstackcraft$lastPreferences = preferences;
        quickstackcraft$lastHidden = hidden;
        var position = InventoryToolbarLayout.inventoryPosition(
                this.leftPos, this.topPos, this.width, this.height, preferences, quickstackcraft$longTitle);
        Button[] buttons = quickstackcraft$toolbar;
        quickstackcraft$findButton.setPosition(position.searchX(), position.utilityY());
        quickstackcraft$findButton.visible = !hidden;
        quickstackcraft$findButton.active = !hidden;
        for (int index = 0; index < buttons.length; index++) {
            if (index == 3) {
                buttons[index].setPosition(position.settingsX(), position.utilityY());
            } else {
                buttons[index].setPosition(position.x() + index * (InventoryToolbarLayout.BUTTON_SIZE
                        + InventoryToolbarLayout.BUTTON_GAP), position.y());
            }
            buttons[index].visible = !hidden;
            buttons[index].active = !hidden;
        }
    }
}
