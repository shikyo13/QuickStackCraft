package net.zeronexus.quickstackcraft.client.tutorial;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.zeronexus.quickstackcraft.client.InventoryToolbarLayout;
import net.zeronexus.quickstackcraft.client.StorageHighlightPalette;
import net.zeronexus.quickstackcraft.client.UiIcon;
import net.zeronexus.quickstackcraft.client.ToolbarPreferences;
import net.zeronexus.quickstackcraft.logic.StorageListState;

import java.util.ArrayList;
import java.util.List;

public final class TutorialScenes {

    private static final TutorialScene QUICK_STACK = new QuickStackScene();
    private static final TutorialScene RESTOCK = new RestockScene();
    private static final TutorialScene DUMP_AND_LOCKS = new DumpAndLocksScene();
    private static final TutorialScene WHITELIST_BLACKLIST = new WhitelistBlacklistScene();
    private static final TutorialScene STORAGE_PREVIEW = new StoragePreviewScene();
    private static final TutorialScene HOVERED_STACK = new HoveredStackScene();

    static double restockStart() { return QUICK_STACK.durationSeconds(); }
    static double dumpStart() { return restockStart() + RESTOCK.durationSeconds(); }
    static double buttonsStart() { return HOVERED_STACK.durationSeconds(); }

    private static final List<TutorialScene> SCENES = List.of(
            new CombinedScene("inventory_management", QUICK_STACK, RESTOCK, DUMP_AND_LOCKS),
            new SearchScene(),
            new CraftNearbyScene(),
            new CombinedScene(
                    "whitelist_blacklist_preview", WHITELIST_BLACKLIST, STORAGE_PREVIEW),
            new CombinedScene("controls", HOVERED_STACK, new ButtonSettingsScene()));

    private TutorialScenes() {}

    public static List<TutorialScene> all() {
        return SCENES;
    }

    private abstract static class BaseScene implements TutorialScene {
        private final String key;
        private final double duration;

        private BaseScene(String key, double duration) {
            this.key = key;
            this.duration = duration;
        }

        @Override
        public Component title() {
            return Component.translatable("quickstackcraft.tutorial." + key + ".title");
        }

        @Override
        public double durationSeconds() {
            return duration;
        }

        protected Component caption(int step) {
            return Component.translatable("quickstackcraft.tutorial." + key + ".caption." + step);
        }

        protected static TutorialRenderContext.SlotItem slot(int slot, ItemStack stack) {
            return new TutorialRenderContext.SlotItem(slot, stack, false);
        }

        protected static TutorialRenderContext.SlotItem locked(int slot, ItemStack stack) {
            return new TutorialRenderContext.SlotItem(slot, stack, true);
        }

        protected static double lerp(double from, double to, double progress) {
            return TutorialTimeline.lerp(from, to, progress);
        }

        protected static double curve(
                double start, double control1, double control2, double end, double progress) {
            return TutorialTimeline.cubicBezier(start, control1, control2, end, progress);
        }
    }

    private static final class CombinedScene extends BaseScene {
        private final List<TutorialScene> segments;

        private CombinedScene(String key, TutorialScene... segments) {
            super(key, totalDuration(segments));
            this.segments = List.of(segments);
        }

        @Override
        public Component caption(double time) {
            int index = segmentIndex(time);
            return segments.get(index).caption(localTime(time, index));
        }

        @Override
        public void render(TutorialRenderContext context, double time) {
            int index = segmentIndex(time);
            segments.get(index).render(context, localTime(time, index));
        }

        private int segmentIndex(double time) {
            double remaining = Math.max(0.0D, time);
            for (int index = 0; index < segments.size() - 1; index++) {
                double duration = segments.get(index).durationSeconds();
                if (remaining < duration) {
                    return index;
                }
                remaining -= duration;
            }
            return segments.size() - 1;
        }

        private double localTime(double time, int segmentIndex) {
            double local = Math.max(0.0D, time);
            for (int index = 0; index < segmentIndex; index++) {
                local -= segments.get(index).durationSeconds();
            }
            return Math.max(0.0D, local);
        }

        private static double totalDuration(TutorialScene[] segments) {
            double total = 0.0D;
            for (TutorialScene segment : segments) {
                total += segment.durationSeconds();
            }
            return total;
        }
    }

    private static final class HoveredStackScene extends BaseScene {
        private HoveredStackScene() { super("hovered_stack", 20); }

        @Override public Component caption(double time) {
            return caption(time < 5 ? 1 : time < 10 ? 2 : time < 15 ? 3 : 4);
        }

        @Override public void render(TutorialRenderContext context, double time) {
            context.beginScene(0, 0, 1);
            context.renderWorldBackdrop();
            boolean moved = time >= 12;
            var items = new ArrayList<TutorialRenderContext.SlotItem>();
            if (time < 10) items.add(slot(9, new ItemStack(Items.COBBLESTONE, 32)));
            items.add(slot(10, new ItemStack(Items.COBBLESTONE, 16)));
            items.add(locked(11, new ItemStack(Items.DIAMOND, 3)));
            context.renderInventoryGui(138, 8, 0.78F, items);
            context.renderInventorySlotHighlight(138, 8, 0.78F, moved ? 10 : 9, 0xFF80D9EF);
            context.renderChest(385, 147, 43, 1, moved ? StorageHighlightPalette.destinationArgb() : 0);
            if (!moved) context.renderCursor(156, 78, false);
            if (time >= 10 && time < 12) {
                double progress = context.transition(time, 10, 12);
                context.renderItem(new ItemStack(Items.COBBLESTONE),
                        curve(151, 205, 315, 384, progress), curve(79, 10, 10, 116, progress), 0.9F);
            }
            context.renderBadge(213, 149, Component.translatable(moved
                            ? "quickstackcraft.tutorial.hovered_stack.moved"
                            : "quickstackcraft.tutorial.hovered_stack.badge"),
                    0xFF80D9EF, null);
            context.endScene();
        }
    }

    private static final class ButtonSettingsScene extends BaseScene {
        private ButtonSettingsScene() { super("button_settings", 20); }

        @Override public Component caption(double time) {
            return caption(time < 5 ? 1 : time < 10 ? 2 : time < 15 ? 3 : 4);
        }

        @Override public void render(TutorialRenderContext context, double time) {
            context.beginScene(0, 0, 1);
            context.renderWorldBackdrop();
            boolean visible = time < 11.5 || time >= 15.5;
            var layout = new ToolbarPreferences(visible, 0, 0, time >= 5.8 && time < 17.8);
            context.renderButtonSettings(54, 22, layout);
            context.renderInventoryGui(266, 18, 0.82F,
                    List.of(slot(9, new ItemStack(Items.COBBLESTONE, 32))), layout);
            double placement = context.transition(time, 4.0, 5.5);
            double hide = context.transition(time, 9.5, 11);
            double reset = context.transition(time, 16.2, 17.4);
            double cursorX = lerp(lerp(lerp(98, 180, placement), 98, hide), 139, reset);
            double cursorY = lerp(lerp(47, 66, placement), 128, reset);
            context.renderCursor(cursorX, cursorY, time >= 5.5 && time < 6 || time >= 11.2 && time < 11.7
                    || time >= 15.2 && time < 15.7 || time >= 17.5 && time < 18);
            context.renderBadge(240, 153, Component.translatable("quickstackcraft.tutorial.button_settings.badge"),
                    0xFFFFD34E, UiIcon.SETTINGS);
            context.endScene();
        }
    }

    private static final class QuickStackScene extends BaseScene {
        private QuickStackScene() {
            super("quick_stack", 18.0D);
        }

        @Override
        public Component caption(double time) {
            if (time < 4.5D) return caption(1);
            if (time < 9.0D) return caption(2);
            if (time < 13.5D) return caption(3);
            return caption(4);
        }

        @Override
        public void render(TutorialRenderContext context, double time) {
            double focus = context.transition(time, 5.5D, 7.5D);
            double zoom = lerp(1.0D, 1.07D, focus);
            context.beginScene(lerp(0.0D, -8.0D, focus), 0.0D, zoom);
            context.renderWorldBackdrop();

            float chestOpen = (float) (time < 15.5D
                    ? context.transition(time, 0.8D, 2.0D)
                    : 1.0D - context.transition(time, 15.5D, 17.0D));
            int chestOutline = time >= 11.95D
                    ? StorageHighlightPalette.destinationArgb() : 0;
            context.renderChest(392, 144, 44.0F, chestOpen, chestOutline);

            if (time < 4.5D) {
                context.renderChestGui(148, 6, 0.96F, List.of(
                        slot(0, new ItemStack(Items.COBBLESTONE, 24)),
                        slot(1, new ItemStack(Items.OAK_PLANKS, 18))));
            } else {
                boolean transferred = time >= 9.0D;
                List<TutorialRenderContext.SlotItem> inventory = transferred
                        ? List.of(
                                locked(12, new ItemStack(Items.DIAMOND_PICKAXE)),
                                slot(13, new ItemStack(Items.APPLE, 3)))
                        : List.of(
                                slot(9, new ItemStack(Items.COBBLESTONE, 32)),
                                slot(10, new ItemStack(Items.OAK_PLANKS, 16)),
                                locked(12, new ItemStack(Items.DIAMOND_PICKAXE)),
                                slot(13, new ItemStack(Items.APPLE, 3)));
                int inventoryX = 142;
                int inventoryY = 8;
                float inventoryScale = 0.72F;
                context.renderInventoryGui(inventoryX, inventoryY, inventoryScale, inventory);
                boolean pressed = time >= 7.5D && time < 8.2D;
                context.renderInventoryToolbar(inventoryX, inventoryY, inventoryScale,
                        TutorialRenderContext.InventoryAction.QUICK_STACK, pressed);
                if (time >= 7.35 && time < 9) {
                    context.renderCandidate(inventoryX, inventoryY, inventoryScale, 9, 0);
                    context.renderCandidate(inventoryX, inventoryY, inventoryScale, 10, 0);
                }
                double cursorMove = context.transition(time, 6.0D, 7.5D);
                context.renderCursor(
                        lerp(224, InventoryToolbarLayout.scaledButtonCenterX(
                                inventoryX, inventoryScale, 0), cursorMove),
                        lerp(31, InventoryToolbarLayout.scaledButtonCenterY(
                                inventoryY, inventoryScale), cursorMove),
                        pressed);

                double travel = context.transition(time, 9.0D, 12.0D);
                if (travel > 0.0D && travel < 1.0D) {
                    context.renderItem(new ItemStack(Items.COBBLESTONE, 32),
                            curve(154, 154, 320, 382, travel),
                            curve(74, 138, 142, 116, travel), 1.0F);
                    context.renderItem(new ItemStack(Items.OAK_PLANKS, 16),
                            curve(167, 167, 328, 390, travel),
                            curve(74, 142, 146, 124, travel), 1.0F);
                }
            }
            context.endScene();
        }
    }

    private static final class RestockScene extends BaseScene {
        private RestockScene() {
            super("restock", 18.0D);
        }

        @Override
        public Component caption(double time) {
            if (time < 4.5D) return caption(1);
            if (time < 9.0D) return caption(2);
            if (time < 13.5D) return caption(3);
            return caption(4);
        }

        @Override
        public void render(TutorialRenderContext context, double time) {
            double focus = context.transition(time, 5.5D, 7.5D);
            context.beginScene(lerp(0.0D, -8.0D, focus), 0.0D, lerp(1.0D, 1.07D, focus));
            context.renderWorldBackdrop();

            int sourceOutline = time >= 9.0D
                    ? StorageHighlightPalette.sourceArgb() : 0;
            float chestOpen = (float) (time < 15.5D
                    ? context.transition(time, 0.8D, 2.0D)
                    : 1.0D - context.transition(time, 15.5D, 17.0D));
            context.renderChest(392, 144, 44.0F, chestOpen, sourceOutline);

            if (time < 4.5D) {
                context.renderChestGui(148, 6, 0.96F, List.of(
                        slot(0, new ItemStack(Items.COBBLESTONE, 44)),
                        slot(1, new ItemStack(Items.OAK_PLANKS, 56)),
                        slot(2, new ItemStack(Items.COOKED_BEEF, 60))));
            } else {
                boolean restored = time >= 12.0D;
                List<TutorialRenderContext.SlotItem> inventory = List.of(
                        slot(9, new ItemStack(Items.COBBLESTONE, restored ? 64 : 20)),
                        slot(1, new ItemStack(Items.OAK_PLANKS, restored ? 64 : 8)),
                        locked(11, new ItemStack(Items.COOKED_BEEF, 4)));
                int inventoryX = 142;
                int inventoryY = 8;
                float inventoryScale = 0.72F;
                context.renderInventoryGui(inventoryX, inventoryY, inventoryScale, inventory);
                boolean pressed = time >= 7.5D && time < 8.2D;
                context.renderInventoryToolbar(inventoryX, inventoryY, inventoryScale,
                        TutorialRenderContext.InventoryAction.RESTOCK, pressed);
                if (time >= 7.35 && time < 9) {
                    context.renderCandidate(inventoryX, inventoryY, inventoryScale, 9, 1);
                    context.renderCandidate(inventoryX, inventoryY, inventoryScale, 1, 1);
                }
                double cursorMove = context.transition(time, 6.0D, 7.5D);
                context.renderCursor(
                        lerp(224, InventoryToolbarLayout.scaledButtonCenterX(
                                inventoryX, inventoryScale, 1), cursorMove),
                        lerp(31, InventoryToolbarLayout.scaledButtonCenterY(
                                inventoryY, inventoryScale), cursorMove),
                        pressed);

                double travel = context.transition(time, 9.0D, 12.0D);
                if (travel > 0.0D && travel < 1.0D) {
                    context.renderItem(new ItemStack(Items.COBBLESTONE, 44),
                            curve(382, 320, 210, 154, travel),
                            curve(116, 142, 140, 74, travel), 1.0F);
                    context.renderItem(new ItemStack(Items.OAK_PLANKS, 56),
                            curve(390, 328, 220, 167, travel),
                            curve(124, 146, 144, 116, travel), 1.0F);
                }
            }
            context.endScene();
        }
    }

    private static final class SearchScene extends BaseScene {
        private static final int LEFT = 69;
        private static final int RIGHT = 411;
        private static final int INVENTORY = 152;
        private SearchScene() { super("search", 48); }

        @Override public Component caption(double time) {
            return caption(Math.min(8, 1 + (int) (time / 6)));
        }

        @Override public void render(TutorialRenderContext context, double time) {
            context.beginScene(0, 0, 1);
            context.renderWorldBackdrop();
            if (time >= 6 && time < 13.5 || time >= 24 && time < 32 || time >= 36 && time < 40) {
                showSearch(context, time);
            } else {
                showContainers(context, time);
            }
            context.endScene();
        }

        private void showSearch(TutorialRenderContext context, double time) {
            boolean after = time >= 24;
            boolean history = time >= 27;
            boolean all = time >= 36;
            int letters = after ? 0 : (int) (3 * context.transition(time, 6.7, 8));
            double tab = context.transition(time, 25, 26.5);
            double move = all ? context.transition(time, 36.5, 38.4)
                    : after ? context.transition(time, 28, 29.8) : context.transition(time, 10, 11.6);
            context.renderSearch(letters, after, history, move >= 1 && !all, move >= 1 && all);
            double x = all ? 240 : after ? lerp(186, 316, tab) : 183;
            double y = all ? 88 : after ? lerp(69, 35, tab) : 57;
            context.renderCursor(lerp(x, all ? 276 : 222, move), lerp(y, all ? 159 : 88, move),
                    time >= 12.8 && time < 13.5 || time >= 26.5 && time < 27
                    || time >= 31.3 && time < 32 || time >= 39.3);
        }

        private void showContainers(TutorialRenderContext context, double time) {
            int source = StorageHighlightPalette.sourceArgb();
            int destination = StorageHighlightPalette.destinationArgb();
            boolean locate = time >= 13.5 && time < 18;
            boolean left = time >= 21.7;
            boolean right = time >= 22.8 && time < 24 || time >= 40;
            context.renderChest(LEFT, 142, 44, time >= 20.3 && time < 23 ? 1 : 0, left ? destination : 0);
            context.renderChest(RIGHT, 142, 44, time >= 21.4 && time < 24 ? 1 : 0,
                    locate ? source : right ? destination : 0);
            if (locate) {
                context.renderBadge(RIGHT, 48, Component.translatable("quickstackcraft.tutorial.search.stored"), source, null);
            } else if (time >= 32) {
                context.renderBadge(LEFT, 48, Component.literal("10, -60, 8"), destination, null);
                if (right) context.renderBadge(RIGHT, 48, Component.literal("14, -60, 8"), destination, null);
            }

            var items = new ArrayList<TutorialRenderContext.SlotItem>();
            if (time < 20.5) items.add(slot(9, new ItemStack(Items.IRON_INGOT, 17)));
            if (time < 21.6) items.add(slot(10, new ItemStack(Items.DIAMOND, 6)));
            items.add(slot(11, new ItemStack(Items.APPLE, 3)));
            context.renderInventoryGui(INVENTORY, 7, 1, items);
            if (time < 6 || time >= 18 && time < 20.5) {
                boolean find = time < 6;
                double move = context.transition(time, find ? 1 : 18, find ? 3 : 19.3);
                context.renderInventoryToolbar(INVENTORY, 7, 1, find ? TutorialRenderContext.InventoryAction.FIND
                        : TutorialRenderContext.InventoryAction.QUICK_STACK, move >= 1);
                if (!find && move >= 1) {
                    context.renderCandidate(INVENTORY, 7, 1, 9, 0);
                    context.renderCandidate(INVENTORY, 7, 1, 10, 0);
                }
                context.renderCursor(lerp(214, find ? 302 : 286, move), lerp(35, find ? 19 : 77, move),
                        find ? time >= 5 && time < 5.7 : time >= 20);
            } else if (time >= 20.5 && time < 22.8) {
                boolean iron = time < 21.6;
                double p = iron ? context.transition(time, 20.5, 21.6) : context.transition(time, 21.6, 22.8);
                context.renderItem(iron ? new ItemStack(Items.IRON_INGOT, 17) : new ItemStack(Items.DIAMOND, 6),
                        lerp(iron ? 168 : 186, iron ? LEFT : RIGHT, p), curve(99, 16, 30, 109, p), 1);
            }
        }
    }

    private static final class CraftNearbyScene extends BaseScene {
        private CraftNearbyScene() {
            super("craft_nearby", 36.0D);
        }

        @Override
        public Component caption(double time) {
            if (time < 5.0D) return caption(1);
            if (time < 10.0D) return caption(2);
            if (time < 15.0D) return caption(3);
            if (time < 20.0D) return caption(4);
            if (time < 25.0D) return caption(5);
            if (time < 30.0D) return caption(6);
            return caption(7);
        }

        @Override
        public void render(TutorialRenderContext context, double time) {
            if (time >= 25) {
                renderBatch(context, time);
                return;
            }
            double camera = context.transition(time, 8.5D, 10.0D);
            context.beginScene(lerp(0.0D, 8.0D, camera), 0.0D, lerp(1.0D, 1.06D, camera));
            context.renderWorldBackdrop();

            float chestOpen;
            if (time < 4.2D) {
                chestOpen = (float) context.transition(time, 0.8D, 1.8D);
            } else {
                chestOpen = (float) (1.0D - context.transition(time, 4.2D, 5.2D));
            }
            context.renderChest(388, 144, 44.0F, chestOpen, 0);
            if (time >= 5.0D && time < 10.2D) {
                context.renderBlock(new ItemStack(Blocks.CRAFTING_TABLE), 309, 128, 2.6F,
                        time >= 8.5D
                                ? StorageHighlightPalette.listStateArgb(StorageListState.DEFAULT) : 0);
            }

            if (time < 5.0D) {
                context.renderChestGui(148, 6, 0.96F, List.of(
                        slot(0, new ItemStack(Items.IRON_INGOT, 3)),
                        slot(1, new ItemStack(Items.STICK, 2))));
            } else if (time < 10.2D) {
                context.renderInventoryGui(150, 7, 0.74F, List.of());
            } else {
                int[] gridSlots = {0, 1, 2, 4, 7};
                double[] targetX = {176, 190, 204, 190, 190};
                double[] targetY = {25, 25, 25, 39, 53};
                ItemStack[] stacks = {
                        new ItemStack(Items.IRON_INGOT),
                        new ItemStack(Items.IRON_INGOT),
                        new ItemStack(Items.IRON_INGOT),
                        new ItemStack(Items.STICK),
                        new ItemStack(Items.STICK)
                };
                double travel = context.transition(time, 15.5D, 18.5D);
                double[] ingredientProgress = new double[stacks.length];
                List<TutorialRenderContext.SlotItem> grid = new ArrayList<>();
                for (int i = 0; i < stacks.length; i++) {
                    ingredientProgress[i] = TutorialTimeline.clamp(travel * 2.1D - i * 0.275D);
                    if (ingredientProgress[i] >= 1.0D) {
                        grid.add(slot(gridSlots[i], stacks[i]));
                    }
                }
                ItemStack result = time >= 19.5D
                        ? new ItemStack(Items.IRON_PICKAXE) : ItemStack.EMPTY;
                context.renderCraftingGui(146, 5, 0.78F, grid, result);
                boolean recipeSelected = time >= 14.0D;
                context.renderRecipeBook(31, 5, 0.78F,
                        new ItemStack(Items.IRON_PICKAXE), recipeSelected);

                if (time >= 20.0D) {
                    context.renderCursor(249, 38, false);
                    context.renderBadge(186, 149, Component.translatable(
                            "quickstackcraft.message.craft_ready.one_item"), 0xFF71E4E8, null);
                }
                if (time >= 12.0D && time < 15.5D) {
                    double cursorMove = context.transition(time, 12.0D, 14.0D);
                    context.renderCursor(lerp(98, 95, cursorMove), lerp(15, 39, cursorMove),
                            time >= 14.0D && time < 14.7D);
                }

                if (travel > 0.0D && travel < 1.0D) {
                    for (int i = 0; i < stacks.length; i++) {
                        double progress = ingredientProgress[i];
                        if (progress > 0.0D && progress < 1.0D) {
                            context.renderItem(stacks[i],
                                    curve(386, 350, 292, targetX[i], progress),
                                    curve(117, 117, targetY[i], targetY[i], progress), 0.9F);
                        }
                    }
                }
            }
            context.endScene();
        }

        private void renderBatch(TutorialRenderContext context, double time) {
            context.beginScene(0, 0, 1);
            context.renderWorldBackdrop();
            boolean filled = time >= 31.4;
            context.renderChest(388, 144, 44, 1, 0);
            if (time < 29.2) {
                context.renderChestGui(148, 6, 0.96F, List.of(
                        slot(0, new ItemStack(Items.IRON_INGOT, 9)),
                        slot(1, new ItemStack(Items.STICK, 6))));
            } else {
                List<TutorialRenderContext.SlotItem> grid = new ArrayList<>();
                if (filled) {
                    for (int i = 0; i < 3; i++) grid.add(slot(i, new ItemStack(Items.IRON_INGOT, 3)));
                    grid.add(slot(4, new ItemStack(Items.STICK, 3)));
                    grid.add(slot(7, new ItemStack(Items.STICK, 3)));
                }
                context.renderRecipeBook(31, 5, 0.78F, new ItemStack(Items.IRON_PICKAXE), filled);
                context.renderCraftingGui(146, 5, 0.78F, grid,
                        filled ? new ItemStack(Items.IRON_PICKAXE) : ItemStack.EMPTY);
                if (!filled) {
                    double progress = context.transition(time, 29.2, 30.6);
                    context.renderCursor(lerp(110, 95, progress), lerp(12, 39, progress), time > 30.8);
                }
                context.renderBadge(186, 149, filled
                        ? Component.translatable("quickstackcraft.message.craft_ready", 3)
                        : Component.translatable("quickstackcraft.tutorial.craft_nearby.shift"), 0xFF71E4E8, null);
            }
            context.endScene();
        }
    }

    private static final class DumpAndLocksScene extends BaseScene {
        private DumpAndLocksScene() {
            super("dump_locks", 18.0D);
        }

        @Override
        public Component caption(double time) {
            if (time < 6.0D) return caption(1);
            if (time < 12.0D) return caption(2);
            return caption(3);
        }

        @Override
        public void render(TutorialRenderContext context, double time) {
            context.beginScene(0.0D, 0.0D, 1.0D);
            context.renderWorldBackdrop();
            int destinationColor = time >= 12.5D
                    ? StorageHighlightPalette.destinationArgb() : 0;
            context.renderChest(392, 145, 42.0F,
                    (float) context.transition(time, 9.5D, 11.0D), destinationColor);
            context.renderBlock(new ItemStack(Blocks.BARREL), 333, 128, 2.45F,
                    destinationColor);

            boolean locked = time >= 4.6D;
            boolean dumped = time >= 9.8D;
            List<TutorialRenderContext.SlotItem> inventory = dumped
                    ? List.of(locked(12, new ItemStack(Items.NETHERITE_PICKAXE)))
                    : List.of(
                            slot(9, new ItemStack(Items.DIRT, 32)),
                            slot(10, new ItemStack(Items.REDSTONE, 18)),
                            slot(11, new ItemStack(Items.OAK_LOG, 12)),
                            locked
                                    ? locked(12, new ItemStack(Items.NETHERITE_PICKAXE))
                                    : slot(12, new ItemStack(Items.NETHERITE_PICKAXE)));
            int inventoryX = 126;
            int inventoryY = 7;
            float inventoryScale = 0.75F;
            context.renderInventoryGui(inventoryX, inventoryY, inventoryScale, inventory);

            if (time < 6.8D) {
                double lockMove = context.transition(time, 2.0D, 4.0D);
                context.renderCursor(lerp(205, 176, lockMove), lerp(28, 76, lockMove),
                        time >= 4.0D && time < 4.6D);
            } else {
                boolean pressed = time >= 9.0D && time < 9.6D;
                context.renderInventoryToolbar(inventoryX, inventoryY, inventoryScale,
                        TutorialRenderContext.InventoryAction.DUMP, pressed);
                if (time >= 8.8 && time < 9.8) {
                    context.renderCandidate(inventoryX, inventoryY, inventoryScale, 9, 2);
                    context.renderCandidate(inventoryX, inventoryY, inventoryScale, 10, 2);
                    context.renderCandidate(inventoryX, inventoryY, inventoryScale, 11, 2);
                }
                double dumpMove = context.transition(time, 6.8D, 9.0D);
                context.renderCursor(
                        lerp(211, InventoryToolbarLayout.scaledButtonCenterX(
                                inventoryX, inventoryScale, 2), dumpMove),
                        lerp(30, InventoryToolbarLayout.scaledButtonCenterY(
                                inventoryY, inventoryScale), dumpMove),
                        pressed);
            }

            double travel = context.transition(time, 9.8D, 12.5D);
            if (travel > 0.0D && travel < 1.0D) {
                context.renderItem(new ItemStack(Items.DIRT, 32),
                        curve(138, 138, 326, 390, travel),
                        curve(76, 140, 144, 119, travel), 1.0F);
                context.renderItem(new ItemStack(Items.REDSTONE, 18),
                        curve(152, 152, 280, 333, travel),
                        curve(76, 142, 142, 119, travel), 1.0F);
                context.renderItem(new ItemStack(Items.OAK_LOG, 12),
                        curve(165, 165, 318, 382, travel),
                        curve(76, 144, 146, 124, travel), 1.0F);
            }
            context.endScene();
        }
    }

    private static final class StoragePreviewScene extends BaseScene {
        private StoragePreviewScene() {
            super("storage_preview", 15.0D);
        }

        @Override
        public Component caption(double time) {
            if (time < 5.0D) return caption(1);
            if (time < 10.0D) return caption(2);
            return caption(3);
        }

        @Override
        public void render(TutorialRenderContext context, double time) {
            context.beginScene(0.0D, 0.0D, 1.04D);
            context.renderWorldBackdrop();

            boolean activated = time >= 5.2D;
            int previewColor = StorageHighlightPalette.destinationArgb();
            int outlineColor = activated ? previewColor : 0;
            Component badge = Component.translatable(activated
                    ? "quickstackcraft.tutorial.storage_preview.eligible"
                    : "quickstackcraft.tutorial.storage_preview.hotkey");

            context.renderChest(360, 140, 46.0F, 0.0F, outlineColor);
            context.renderBlock(new ItemStack(Blocks.BARREL), 278, 128, 2.7F,
                    outlineColor);
            context.renderBadge(330, 20, badge,
                    activated ? previewColor
                            : StorageHighlightPalette.listStateArgb(StorageListState.DEFAULT),
                    activated ? UiIcon.CHECK : UiIcon.PLAY);
            context.endScene();
        }
    }

    private static final class WhitelistBlacklistScene extends BaseScene {
        private WhitelistBlacklistScene() {
            super("whitelist_blacklist", 20.0D);
        }

        @Override
        public Component caption(double time) {
            if (time < 5.0D) return caption(1);
            if (time < 10.0D) return caption(2);
            if (time < 15.0D) return caption(3);
            return caption(4);
        }

        @Override
        public void render(TutorialRenderContext context, double time) {
            context.beginScene(0.0D, 0.0D, 1.04D);
            context.renderWorldBackdrop();

            StorageListState state;
            Component badge;
            UiIcon badgeIcon;
            if (time < 5.0D) {
                state = StorageListState.DEFAULT;
                badge = Component.translatable(
                        "quickstackcraft.tutorial.whitelist_blacklist.hotkey");
                badgeIcon = UiIcon.PLAY;
            } else if (time < 10.0D) {
                state = StorageListState.WHITELISTED;
                badge = Component.translatable(
                        "quickstackcraft.tutorial.whitelist_blacklist.whitelisted");
                badgeIcon = UiIcon.CHECK;
            } else if (time < 15.0D) {
                state = StorageListState.BLACKLISTED;
                badge = Component.translatable(
                        "quickstackcraft.tutorial.whitelist_blacklist.blacklisted");
                badgeIcon = UiIcon.BLOCKED;
            } else {
                state = StorageListState.DEFAULT;
                badge = Component.translatable(
                        "quickstackcraft.tutorial.whitelist_blacklist.default");
                badgeIcon = UiIcon.REPLAY;
            }

            int stateColor = StorageHighlightPalette.listStateArgb(state);
            context.renderChest(360, 140, 46.0F, 0.0F, stateColor);
            context.renderBlock(new ItemStack(Blocks.BARREL), 278, 128, 2.7F, 0);
            context.renderBadge(330, 20, badge, stateColor, badgeIcon);
            context.endScene();
        }
    }

}
