package net.zeronexus.quickstackcraft.client.tutorial;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.zeronexus.quickstackcraft.client.InventoryPreview;
import net.zeronexus.quickstackcraft.client.StoragePanel;
import net.zeronexus.quickstackcraft.client.StorageKey;
import net.zeronexus.quickstackcraft.client.InventoryToolbarLayout;
import net.zeronexus.quickstackcraft.client.UiIcon;
import net.zeronexus.quickstackcraft.client.ToolbarPreferences;

import java.util.List;

final class MinecraftTutorialRenderContext implements TutorialRenderContext {

    private static final ResourceLocation CHEST_GUI =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final ResourceLocation INVENTORY_GUI =
            ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png");
    private static final ResourceLocation CRAFTING_GUI =
            ResourceLocation.withDefaultNamespace("textures/gui/container/crafting_table.png");
    private static final ResourceLocation TUTORIAL_BACKDROP =
            ResourceLocation.fromNamespaceAndPath(
                    "quickstackcraft", "textures/gui/tutorial_forest.png");
    private static final int BACKDROP_WIDTH = 3440;
    private static final int BACKDROP_HEIGHT = 1440;
    private static final int BACKDROP_CENTER_Y = 620;
    private static final ResourceLocation RECIPE_BOOK_GUI =
            ResourceLocation.withDefaultNamespace("textures/gui/recipe_book.png");
    private static final ResourceLocation RECIPE_BOOK_BUTTON =
            ResourceLocation.withDefaultNamespace("recipe_book/button");
    private static final ResourceLocation RECIPE_SLOT =
            ResourceLocation.withDefaultNamespace("recipe_book/slot_craftable");
    private static final ResourceLocation RECIPE_TAB =
            ResourceLocation.withDefaultNamespace("recipe_book/tab");
    private static final ResourceLocation RECIPE_TAB_SELECTED =
            ResourceLocation.withDefaultNamespace("recipe_book/tab_selected");
    private static final ResourceLocation FILTER_DISABLED =
            ResourceLocation.withDefaultNamespace("recipe_book/filter_disabled");
    private static final Button FIND_BUTTON = StorageKey.find(InventoryToolbarLayout.SEARCH_X, InventoryToolbarLayout.UTILITIES_Y, button -> {});
    private static final Button QUICK_STACK_BUTTON =
            textToolbarButton(InventoryToolbarLayout.QUICK_STACK_LABEL, 0);
    private static final Button RESTOCK_BUTTON =
            textToolbarButton(InventoryToolbarLayout.RESTOCK_LABEL, 1);
    private static final Button DUMP_BUTTON =
            textToolbarButton(InventoryToolbarLayout.DUMP_LABEL, 2);
    private static final Button SETTINGS_BUTTON = StorageKey.settings(
            InventoryToolbarLayout.SETTINGS_X, InventoryToolbarLayout.UTILITIES_Y, button -> {});
    private static EditBox recipeSearch;

    private final GuiGraphics graphics;
    private final Minecraft minecraft;
    private final Bounds viewport;
    private double sceneFit = 1.0D;
    private double scenePanX;
    private double sceneZoom = 1.0D;

    MinecraftTutorialRenderContext(GuiGraphics graphics, Bounds viewport) {
        this.graphics = graphics;
        this.minecraft = Minecraft.getInstance();
        this.viewport = viewport;
    }

    @Override
    public Bounds viewport() {
        return viewport;
    }

    @Override
    public double transition(double time, double start, double end) {
        return TutorialTimeline.transition(time, start, end);
    }

    @Override
    public void beginScene(double panX, double panY, double zoom) {
        graphics.flush();
        graphics.enableScissor(viewport.x(), viewport.y(),
                viewport.x() + viewport.width(), viewport.y() + viewport.height());
        double fit = Math.min(viewport.width() / (double) DESIGN_WIDTH,
                viewport.height() / (double) DESIGN_HEIGHT);
        sceneFit = fit;
        scenePanX = panX;
        sceneZoom = zoom;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(viewport.x() + viewport.width() / 2.0D,
                viewport.y() + viewport.height() / 2.0D, 0.0D);
        pose.scale((float) (fit * zoom), (float) (fit * zoom), 1.0F);
        pose.translate(-DESIGN_WIDTH / 2.0D + panX, -DESIGN_HEIGHT / 2.0D + panY, 0.0D);
    }

    @Override
    public void endScene() {
        graphics.flush();
        graphics.pose().popPose();
        graphics.disableScissor();
        TutorialGraphicsBridge.resetDepth(graphics);
    }

    @Override
    public void renderWorldBackdrop() {
        int visibleWidth = Math.max(DESIGN_WIDTH,
                (int) Math.ceil(viewport.width() / (sceneFit * sceneZoom)) + 4);
        int left = (int) Math.floor(DESIGN_WIDTH / 2.0D - scenePanX - visibleWidth / 2.0D);
        int sourceHeight = Math.min(BACKDROP_HEIGHT,
                Math.max(1, (int) Math.round(BACKDROP_WIDTH
                        * (DESIGN_HEIGHT / (double) visibleWidth))));
        int sourceY = Math.max(0,
                Math.min(BACKDROP_HEIGHT - sourceHeight, BACKDROP_CENTER_Y - sourceHeight / 2));

        TutorialGraphicsBridge.blitRegionScaled(
                graphics,
                TUTORIAL_BACKDROP,
                left,
                0,
                visibleWidth,
                DESIGN_HEIGHT,
                0,
                sourceY,
                BACKDROP_WIDTH,
                sourceHeight,
                BACKDROP_WIDTH,
                BACKDROP_HEIGHT);
        graphics.fill(left, 0, left + visibleWidth, DESIGN_HEIGHT, 0x38000000);
    }

    @Override
    public void renderBlock(ItemStack stack, int centerX, int centerY, float scale, int outlineColor) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX, centerY, 100.0F);
        pose.scale(scale, scale, 1.0F);
        graphics.renderItem(stack, -8, -8);
        if (stack.getCount() > 1) graphics.renderItemDecorations(minecraft.font, stack, -8, -8);
        pose.popPose();
        TutorialGraphicsBridge.resetDepth(graphics);
        if (outlineColor != 0) {
            int left = (int) Math.floor(centerX - 8.0F * scale);
            int top = (int) Math.floor(centerY - 8.0F * scale);
            int right = (int) Math.ceil(centerX + 8.0F * scale);
            int bottom = (int) Math.ceil(centerY + 8.0F * scale);
            graphics.renderOutline(left, top, right - left, bottom - top, outlineColor);
        }
    }

    @Override
    public void renderChest(int centerX, int groundY, float size, float openness, int outlineColor) {
        Bounds bounds = TutorialGraphicsBridge.renderChest(
                graphics, centerX, groundY, size, openness);
        if (outlineColor != 0) {
            graphics.renderOutline(
                    bounds.x(), bounds.y(), bounds.width(), bounds.height(), outlineColor);
        }
    }

    @Override
    public void renderChestGui(int x, int y, float scale, List<SlotItem> items) {
        withGuiScale(x, y, scale, () -> {
            TutorialGraphicsBridge.blit(graphics, CHEST_GUI,
                    0, 0, 0, 0, 176, 72, 256, 256);
            TutorialGraphicsBridge.blit(graphics, CHEST_GUI,
                    0, 72, 0, 126, 176, 96, 256, 256);
            graphics.drawString(minecraft.font, Component.translatable("container.chest"),
                    8, 6, 0xFF404040, false);
            graphics.drawString(minecraft.font, Component.translatable("container.inventory"),
                    8, 73, 0xFF404040, false);
            for (SlotItem item : items) {
                int slotX = 8 + (item.slot() % 9) * 18;
                int slotY = 18 + (item.slot() / 9) * 18;
                renderSlotItem(item, slotX, slotY);
            }
        });
    }

    @Override
    public void renderInventoryGui(int x, int y, float scale, List<SlotItem> items) {
        renderInventoryGui(x, y, scale, items, ToolbarPreferences.DEFAULT);
    }

    @Override
    public void renderInventoryGui(int x, int y, float scale, List<SlotItem> items, ToolbarPreferences toolbar) {
        renderGuiTexture(INVENTORY_GUI, x, y, scale, 176, 166);
        withGuiScale(x, y, scale, () -> {
            graphics.drawString(minecraft.font, Component.translatable("container.crafting"),
                    97, 8, 0xFF404040, false);
            renderPlayer();
            TutorialGraphicsBridge.blitSprite(graphics, RECIPE_BOOK_BUTTON, 104, 61, 20, 18);
            for (SlotItem item : items) {
                int slot = item.slot();
                int slotX;
                int slotY;
                if (slot >= 0 && slot < 9) {
                    slotX = 8 + slot * 18;
                    slotY = 142;
                } else {
                    int main = Math.max(0, slot - 9);
                    slotX = 8 + (main % 9) * 18;
                    slotY = 84 + (main / 9) * 18;
                }
                renderSlotItem(item, slotX, slotY);
            }
            if (toolbar.visible()) {
                graphics.pose().pushPose();
                var position = InventoryToolbarLayout.inventoryPosition(0, 20, 176, 186, toolbar, false);
                graphics.pose().translate(position.x() - InventoryToolbarLayout.OFFSET_X,
                        position.y() - 20 - InventoryToolbarLayout.OFFSET_Y, 0);
                renderActions(null, false);
                graphics.pose().popPose();
                graphics.pose().pushPose();
                graphics.pose().translate(position.searchX() - InventoryToolbarLayout.SEARCH_X,
                        position.utilityY() - 20 - InventoryToolbarLayout.UTILITIES_Y, 0);
                renderTools(null, false);
                graphics.pose().popPose();
            }
        });
    }

    private void renderPlayer() {
        if (minecraft.player == null || minecraft.player.isSleeping()) return;
        // The portrait's clipping rectangle and its model must use the same screen coordinates.
        PoseStack pose = graphics.pose();
        var matrix = pose.last().pose();
        float x = matrix.m30(), y = matrix.m31(), sx = matrix.m00(), sy = matrix.m11();
        int size = Math.max(1, Math.round(30 * sy));
        pose.pushPose();
        try {
            // Keep the inventory layer's depth when converting its x and y to screen coordinates.
            pose.setIdentity();
            pose.translate(0, 0, matrix.m32());
            net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(
                    graphics, Math.round(x + 26 * sx), Math.round(y + 8 * sy),
                    Math.round(x + 75 * sx), Math.round(y + 78 * sy),
                    size, 0.0625F, x + 51 * sx + 22, y + 43 * sy, minecraft.player);
        } finally {
            pose.popPose();
        }
    }

    @Override
    public void renderInventorySlotHighlight(int x, int y, float scale, int slot, int color) {
        withGuiScale(x, y, scale, () -> {
            int slotX = 8 + (slot % 9) * 18;
            int slotY = slot < 9 ? 142 : 84 + ((slot - 9) / 9) * 18;
            graphics.renderOutline(slotX - 1, slotY - 1, 18, 18, color);
        });
    }

    @Override
    public void renderButtonSettings(int x, int y, ToolbarPreferences toolbar) {
        withGuiScale(x, y, 0.75F, () -> {
            graphics.fill(0, 0, 228, 168, 0xF0111315);
            graphics.renderOutline(0, 0, 228, 168, 0xFF7A7A7A);
            graphics.drawCenteredString(minecraft.font,
                    Component.translatable("quickstackcraft.config.section.buttons"), 114, 8, 0xFFFFFFFF);
            StoragePanel.tab(graphics, minecraft.font, 8, 25, 104,
                    Component.translatable("quickstackcraft.config.inventory_buttons"), StoragePanel.AQUA, true, false);
            StoragePanel.tab(graphics, minecraft.font, 114, 25, 106,
                    Component.translatable("quickstackcraft.config.storage_buttons"), StoragePanel.AQUA, false, false);
            demoButton(8, 49, 104, toolbar.visible() ? "quickstackcraft.config.buttons_shown"
                    : "quickstackcraft.config.buttons_hidden", true);
            demoButton(114, 49, 106, toolbar.above() ? "quickstackcraft.config.above"
                    : "quickstackcraft.config.inside", toolbar.visible());
            graphics.drawString(minecraft.font, Component.translatable("quickstackcraft.config.button_offset_x"),
                    8, 82, 0xFFE4E4E4, false);
            graphics.drawString(minecraft.font, Component.translatable("quickstackcraft.config.button_offset_y"),
                    8, 107, 0xFFE4E4E4, false);
            for (int row = 0; row < 2; row++) {
                int top = 76 + row * 25;
                graphics.fill(161, top, 220, top + 20, 0xFF000000);
                graphics.renderOutline(161, top, 59, 20, 0xFFA0A0A0);
                graphics.drawString(minecraft.font, Integer.toString(row == 0 ? toolbar.offsetX() : toolbar.offsetY()),
                        165, top + 6, 0xFFE4E4E4, false);
            }
            demoButton(8, 132, 212, "quickstackcraft.config.reset_button_position", true);
        });
    }

    private void demoButton(int x, int y, int width, String key, boolean active) {
        Button button = Button.builder(Component.translatable(key), ignored -> {}).bounds(x, y, width, 20).build();
        button.active = active;
        button.render(graphics, -1000, -1000, 0);
    }

    @Override
    public void renderCraftingGui(
            int x, int y, float scale, List<SlotItem> gridItems, ItemStack result) {
        renderGuiTexture(CRAFTING_GUI, x, y, scale, 176, 166);
        withGuiScale(x, y, scale, () -> {
            graphics.drawString(minecraft.font, Component.translatable("container.crafting"),
                    29, 6, 0xFF404040, false);
            graphics.drawString(minecraft.font, Component.translatable("container.inventory"),
                    8, 72, 0xFF404040, false);
            TutorialGraphicsBridge.blitSprite(graphics, RECIPE_BOOK_BUTTON, 5, 31, 20, 18);
            for (SlotItem item : gridItems) {
                int slotX = 30 + (item.slot() % 3) * 18;
                int slotY = 17 + (item.slot() / 3) * 18;
                renderSlotItem(item, slotX, slotY);
            }
            if (!result.isEmpty()) {
                graphics.renderItem(result, 124, 35);
            }
        });
    }

    @Override
    public void renderRecipeBook(
            int x, int y, float scale, ItemStack recipe, boolean highlighted) {
        withGuiScale(x, y, scale, () -> {
            TutorialGraphicsBridge.blit(
                    graphics, RECIPE_BOOK_GUI, 0, 0, 1, 1, 147, 166, 256, 256);
            recipeSearch().render(graphics, -1000, -1000, 0.0F);
            TutorialGraphicsBridge.blitSprite(graphics, FILTER_DISABLED, 110, 12, 26, 16);
            renderRecipeTab(3, true, new ItemStack(Items.COMPASS));
            renderRecipeTab(30, false, new ItemStack(Items.IRON_AXE));
            renderRecipeTab(57, false, new ItemStack(Items.BRICKS));
            renderRecipeTab(84, false, new ItemStack(Items.LAVA_BUCKET));
            renderRecipeTab(111, false, new ItemStack(Items.REDSTONE));

            List<ItemStack> results = List.of(
                    new ItemStack(Items.WOODEN_PICKAXE),
                    new ItemStack(Items.STONE_PICKAXE),
                    recipe,
                    new ItemStack(Items.GOLDEN_PICKAXE),
                    new ItemStack(Items.DIAMOND_PICKAXE));
            for (int index = 0; index < results.size(); index++) {
                int slotX = 11 + (index % 4) * 29;
                int slotY = 31 + (index / 4) * 29;
                TutorialGraphicsBridge.blitSprite(graphics, RECIPE_SLOT, slotX, slotY, 25, 25);
                graphics.renderItem(results.get(index), slotX + 4, slotY + 4);
                if (highlighted && index == 2) {
                    graphics.renderOutline(slotX, slotY, 25, 25, 0xFFFFD34E);
                }
            }
            graphics.drawCenteredString(minecraft.font, "1/1", 73, 142, 0xFF404040);
        });
    }

    @Override
    public void renderItem(ItemStack stack, double centerX, double centerY, float scale) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX, centerY, 220.0D);
        pose.scale(scale, scale, 1.0F);
        graphics.renderItem(stack, -8, -8);
        if (stack.getCount() > 1) graphics.renderItemDecorations(minecraft.font, stack, -8, -8);
        pose.popPose();
        TutorialGraphicsBridge.resetDepth(graphics);
    }

    @Override
    public void renderCursor(double x, double y, boolean pressed) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 420);
        int px = (int) Math.round(x);
        int py = (int) Math.round(y);
        int shadow = 0xFF202020;
        int white = 0xFFFFFFFF;
        graphics.fill(px, py, px + 2, py + 12, shadow);
        graphics.fill(px + 2, py + 2, px + 4, py + 10, shadow);
        graphics.fill(px + 4, py + 4, px + 7, py + 8, shadow);
        graphics.fill(px + 1, py + 1, px + 2, py + 10, white);
        graphics.fill(px + 2, py + 2, px + 3, py + 8, white);
        graphics.fill(px + 3, py + 4, px + 5, py + 7, white);
        if (pressed) {
            graphics.renderOutline(px - 4, py - 4, 18, 18, 0xFFFFD36A);
        }
        graphics.pose().popPose();
    }

    @Override
    public void renderInventoryToolbar(
            int x, int y, float scale, InventoryAction action, boolean pressed) {
        withGuiScale(x, y, scale, () -> renderInventoryToolbarLocal(action, pressed));
    }

    @Override
    public void renderCandidate(int x, int y, float scale, int slot, int action) {
        withGuiScale(x, y, scale, () -> {
            graphics.pose().translate(0, 0, 230);
            InventoryPreview.mark(graphics, 8 + (slot % 9) * 18,
                    slot < 9 ? 142 : 84 + ((slot - 9) / 9) * 18, StorageKey.accent(action));
        });
    }

    private static Component findText(String name, Object... args) {
        return Component.translatable("quickstackcraft.find." + name, args);
    }

    @Override
    public void renderSearch(int letters, boolean after, boolean history, boolean hovered, boolean highlightAll) {
        withGuiScale(86, 5, 0.87F, () -> {
            Font font = minecraft.font;
            StoragePanel.draw(graphics, 0, 0, 354, 193);
            graphics.drawCenteredString(font, findText("title"), 177, 8, StoragePanel.PAPER);
            StoragePanel.tab(graphics, font, 12, 26, 164, findText("live"), StoragePanel.AQUA, !history, false);
            StoragePanel.tab(graphics, font, 178, 26, 164, findText("last"), StoragePanel.GOLD, history, false);
            StoragePanel.columns(graphics, font, 0, 0, 354, history, false);
            graphics.fill(29, 52, 322, 68, StoragePanel.PAPER);
            graphics.fill(30, 53, 321, 67, 0xFF080A0C);
            graphics.drawString(font, letters == 0 ? findText("search") : Component.literal("dia".substring(0, letters)),
                    37, 56, letters == 0 ? StoragePanel.LABEL : StoragePanel.PAPER, false);
            if (letters > 0) {
                StoragePanel.key(graphics, 324, 52, 18, 16, StoragePanel.PAPER, false);
                graphics.drawCenteredString(font, "×", 333, 56, StoragePanel.PAPER);
            }
            ItemStack diamond = new ItemStack(Items.DIAMOND);
            ItemStack iron = new ItemStack(Items.IRON_INGOT);
            if (history) {
                StoragePanel.row(graphics, font, 12, 85, 330, iron, iron.getHoverName(),
                        null, Component.literal("10, -60, 8"), hovered);
                StoragePanel.row(graphics, font, 12, 106, 330, diamond, diamond.getHoverName(),
                        null, Component.literal("14, -60, 8"), false);
                StoragePanel.key(graphics, 169, 168, 99, 18, StoragePanel.GOLD, highlightAll);
                graphics.drawCenteredString(font, findText("all"), 218, 173, StoragePanel.PAPER);
            } else {
                StoragePanel.row(graphics, font, 12, 85, 330, diamond, diamond.getHoverName(),
                        Component.literal(after ? "0" : "6"), Component.literal(after ? "15" : "9"), hovered);
                if (letters == 0) {
                    StoragePanel.row(graphics, font, 12, 106, 330, iron, iron.getHoverName(),
                            Component.literal(after ? "0" : "17"), Component.literal(after ? "38" : "21"), false);
                }
            }
            graphics.drawCenteredString(font, findText(history ? "choose" : "select"), 177, 153, StoragePanel.LABEL);
            graphics.drawString(font, findText(history ? "samples" : "types", letters == 0 ? 2 : 1),
                    14, 173, StoragePanel.LABEL, false);
            StoragePanel.key(graphics, 272, 168, 70, 18, StoragePanel.PAPER, false);
            graphics.drawCenteredString(font, Component.translatable("gui.back"), 307, 173, StoragePanel.PAPER);
        });
    }

    @Override
    public void renderBadge(int centerX, int y, Component text, int color, UiIcon icon) {
        Font font = minecraft.font;
        int textOffset = icon == null ? 6 : 19;
        int width = font.width(text) + textOffset + 7;
        int left = centerX - width / 2;
        graphics.fill(left, y, left + width, y + 18, 0xE0181A1C);
        graphics.renderOutline(left, y, width, 18, color);
        if (icon != null) icon.render(graphics, left + 3, y + 3, color);
        graphics.drawString(font, text, left + textOffset, y + 5, 0xFFFFFFFF, false);
    }

    private void renderGuiTexture(ResourceLocation texture, int x, int y, float scale, int width, int height) {
        withGuiScale(x, y, scale, () -> TutorialGraphicsBridge.blit(
                graphics, texture, 0, 0, 0, 0, width, height, 256, 256));
    }

    private void withGuiScale(int x, int y, float scale, Runnable action) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 150.0F);
        pose.scale(scale, scale, 1.0F);
        action.run();
        pose.popPose();
    }

    private void renderSlotItem(SlotItem item, int x, int y) {
        graphics.renderItem(item.stack(), x, y);
        graphics.renderItemDecorations(minecraft.font, item.stack(), x, y);
        if (item.locked()) {
            graphics.renderOutline(x, y, 16, 16, 0xFFF2C14E);
            UiIcon.renderLock(graphics, x + 9, y + 1, 0xFFF9D36A);
        }
    }

    private EditBox recipeSearch() {
        if (recipeSearch == null) {
            recipeSearch = new EditBox(minecraft.font, 25, 13, 81, 14,
                    Component.translatable("itemGroup.search"));
            recipeSearch.setMaxLength(50);
            recipeSearch.setTextColor(0xFFFFFF);
            recipeSearch.setValue("pickaxe");
            recipeSearch.setFocused(false);
        }
        return recipeSearch;
    }

    private void renderRecipeTab(int y, boolean selected, ItemStack icon) {
        TutorialGraphicsBridge.blitSprite(
                graphics, selected ? RECIPE_TAB_SELECTED : RECIPE_TAB, -28, y, 35, 27);
        graphics.renderItem(icon, -23, y + 5);
    }

    private void renderInventoryToolbarLocal(InventoryAction action, boolean pressed) {
        renderTools(action, pressed);
        renderActions(action, pressed);
    }

    private void renderTools(InventoryAction action, boolean pressed) {
        renderToolbarWidget(FIND_BUTTON, pressed && action == InventoryAction.FIND);
        renderToolbarWidget(SETTINGS_BUTTON, false);
    }

    private void renderActions(InventoryAction action, boolean pressed) {
        renderToolbarWidget(QUICK_STACK_BUTTON, pressed && action == InventoryAction.QUICK_STACK);
        renderToolbarWidget(RESTOCK_BUTTON, pressed && action == InventoryAction.RESTOCK);
        renderToolbarWidget(DUMP_BUTTON, pressed && action == InventoryAction.DUMP);
    }

    private void renderToolbarWidget(Button button, boolean hovered) {
        int mouseX = hovered ? button.getX() + button.getWidth() / 2 : -1000;
        int mouseY = hovered ? button.getY() + button.getHeight() / 2 : -1000;
        button.render(graphics, mouseX, mouseY, 0.0F);
    }

    private static Button textToolbarButton(String text, int index) {
        return StorageKey.letter(InventoryToolbarLayout.buttonX(0, index),
                InventoryToolbarLayout.OFFSET_Y, index, text, button -> {});
    }
}
