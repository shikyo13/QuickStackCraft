package net.zeronexus.quickstackcraft.client;

import dev.architectury.networking.NetworkManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.zeronexus.quickstackcraft.compat.RecipeViewerTransferHelper;
import net.zeronexus.quickstackcraft.network.LocateItemC2SPacket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static net.zeronexus.quickstackcraft.client.StoragePanel.*;

public final class NearbyItemsScreen extends LayeredScreen {
    private final Screen parent;
    private final List<Entry> index = new ArrayList<>();
    private final List<Entry> visible = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private EditBox search;
    private Button previous, next, clear, highlightAll;
    private int left, top, panelWidth, panelHeight, page;
    private boolean history, supported;
    private long revision = -1;
    private int inventoryRevision = -1;
    private String query = "";
    private Component paging = Component.empty();

    private record Entry(ItemStack icon, String title, String haystack, int count, RecentTransfer.Example example) {
        static Entry create(ItemStack icon, int count, RecentTransfer.Example example) {
            String title = icon.getHoverName().getString();
            String id = BuiltInRegistries.ITEM.getKey(icon.getItem()).toString();
            return new Entry(icon, title, (title + " " + id).toLowerCase(Locale.ROOT), count, example);
        }
    }

    private NearbyItemsScreen(Screen parent) {
        super(text("title"));
        this.parent = parent;
    }

    public static void open(Screen parent) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.player.containerMenu != mc.player.inventoryMenu) return;
        if (!mc.player.inventoryMenu.getCarried().isEmpty()) {
            mc.player.displayClientMessage(Component.translatable("quickstackcraft.message.cursor_occupied"), true);
            return;
        }
        mc.setScreen(new NearbyItemsScreen(parent));
    }

    private static Component text(String key, Object... values) {
        return Component.translatable("quickstackcraft.find." + key, values);
    }

    private int capacity() {
        int fitting = Math.max(2, Math.min(9, (height - 142) / 21));
        int items = Math.max(RecentTransfer.examples().size(), NearbyItemsCache.size());
        return Math.min(fitting, Math.max(3, items));
    }

    @Override
    protected void init() {
        rows.clear();
        panelWidth = Math.min(354, width - 12);
        int count = capacity();
        panelHeight = 130 + count * 21;
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        int inner = panelWidth - 24;
        supported = NetworkManager.canServerReceive(LocateItemC2SPacket.TYPE.id());
        addRenderableWidget(new ViewTab(12, inner / 2 - 1, false));
        addRenderableWidget(new ViewTab(13 + inner / 2, inner / 2 - 1, true));
        search = new EditBox(font, left + 29, top + 52, inner - 37, 16, text("search"));
        search.setMaxLength(72);
        search.setValue(query);
        search.setResponder(value -> { query = value; page = 0; filter(); });
        addRenderableWidget(search);
        clear = button(panelWidth - 29, 51, 17, Component.literal("×"), b -> {
            search.setValue("");
            setFocused(search);
        });
        clear.setTooltip(Tooltip.create(text("clear")));
        for (int i = 0; i < count; i++) rows.add(addRenderableWidget(new Row(i)));
        previous = button(12, panelHeight - 25, 24, Component.literal("<"), b -> turn(-1));
        next = button(92, panelHeight - 25, 24, Component.literal(">"), b -> turn(1));
        previous.setTooltip(Tooltip.create(text("previous")));
        next.setTooltip(Tooltip.create(text("next")));
        highlightAll = button(panelWidth - 185, panelHeight - 25, 99, text("all"), b -> {
            int shown = RecentTransfer.showAll();
            if (shown == 0 || minecraft.player == null) return;
            String key = RecentTransfer.fromStorage() ? "all_sources" : "all_destinations";
            minecraft.player.displayClientMessage(text(key, shown), true);
            minecraft.setScreen(null);
        });
        highlightAll.setTooltip(Tooltip.create(text("all_help")));
        button(panelWidth - 82, panelHeight - 25, 70, Component.translatable("gui.back"), b -> onClose());
        setInitialFocus(search);
        refresh(true);
    }

    private Button button(int x, int y, int w, Component label, Button.OnPress press) {
        return addRenderableWidget(Button.builder(label, press).bounds(left + x, top + y, w, 18).build());
    }

    private void switchView(boolean showHistory) {
        if (history == showHistory) return;
        history = showHistory;
        page = 0;
        refresh(true);
    }

    @Override
    public void tick() {
        if (minecraft.player == null || !minecraft.player.isAlive()) { minecraft.setScreen(null); return; }
        if (rows.size() < capacity()) {
            rebuildWidgets();
            return;
        }
        refresh(false);
    }

    private void refresh(boolean force) {
        if (minecraft.player == null) return;
        if (!history) RecipeViewerTransferHelper.requestNearbyRefreshIfNeeded(minecraft.player);
        long current = history ? RecentTransfer.revision() : NearbyItemsCache.revision();
        int changed = minecraft.player.getInventory().getTimesChanged();
        if (force || current != revision) {
            revision = current;
            index.clear();
            if (history) {
                for (var e : RecentTransfer.examples()) index.add(Entry.create(e.icon(), 0, e));
            } else {
                NearbyItemsCache.forEachItem((item, count) -> {
                    if (count > 0) index.add(Entry.create(new ItemStack(item), count, null));
                });
                index.sort(Comparator.comparing(Entry::title, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Entry::haystack));
            }
            filter();
        } else if (changed != inventoryRevision || history && minecraft.player.tickCount % 10 == 0
                && index.stream().anyMatch(e -> e.example.pos() == null)) {
            bindRows();
        }
        inventoryRevision = changed;
    }

    private void filter() {
        String term = query.strip().toLowerCase(Locale.ROOT);
        visible.clear();
        for (Entry entry : index) if (entry.haystack.contains(term)) visible.add(entry);
        bindRows();
    }

    private int pages() {
        return Math.max(1, (visible.size() + rows.size() - 1) / rows.size());
    }

    private void turn(int direction) {
        page += direction;
        bindRows();
    }

    private void bindRows() {
        page = Math.max(0, Math.min(pages() - 1, page));
        highlightAll.active = highlightAll.visible = history && RecentTransfer.locations() > 1;
        clear.visible = clear.active = !query.isEmpty();
        previous.visible = next.visible = pages() > 1;
        previous.active = page > 0;
        next.active = page + 1 < pages();
        paging = Component.literal((page + 1) + " / " + pages());
        for (int i = 0; i < rows.size(); i++) {
            int n = i + page * rows.size();
            rows.get(i).bind(n < visible.size() ? visible.get(n) : null);
        }
    }

    private long inventoryCount(Item item) {
        var inv = minecraft.player.getInventory();
        long count = 0;
        for (int i = 0; i < 36; ++i) {
            var stack = inv.getItem(i);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    private void select(Entry entry) {
        if (entry == null) return;
        if (entry.example != null) {
            var location = entry.example.location();
            if (location == null || minecraft.player == null) return;
            RecentTransfer.show(entry.example);
            minecraft.player.displayClientMessage(text(RecentTransfer.fromStorage() ? "taken" : "sent",
                    entry.title, location.toShortString()), true);
        } else {
            if (!supported) return;
            NearbyItemsCache.invalidate();
            NetworkManager.sendToServer(new LocateItemC2SPacket(BuiltInRegistries.ITEM.getKey(entry.icon.getItem())));
        }
        minecraft.setScreen(null);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy != 0 && x >= left && x < left + panelWidth && y >= top + 70 && y < top + panelHeight - 38) {
            turn(dy < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == 256 && !query.isEmpty()) { search.setValue(""); return true; }
        if (key == 266 || key == 267) { turn(key == 266 ? -1 : 1); return true; }
        if ((key == 257 || key == 335) && search.isFocused() && visible.size() == 1) { select(visible.get(0)); return true; }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        StoragePanel.draw(g, left, top, panelWidth, panelHeight);
        g.drawCenteredString(font, title, width / 2, top + 8, PAPER);
        StoragePanel.columns(g, font, left, top, panelWidth, history, RecentTransfer.fromStorage());
        if (visible.isEmpty()) {
            String key = history && index.isEmpty() ? "none" : !history && !NearbyItemsCache.received()
                    ? "loading" : !query.isBlank() ? "no_match" : "empty";
            g.drawCenteredString(font, text(key), width / 2, top + 84 + rows.size() * 10 - 4, LABEL);
        }
        String hint = history ? (highlightAll.visible ? "choose" : "examples") : supported ? "select" : "read_only";
        if (!visible.isEmpty()) {
            g.drawCenteredString(font, text(hint), width / 2, top + panelHeight - 40, LABEL);
        }
        if (previous.visible) {
            g.drawCenteredString(font, paging, left + 64, top + panelHeight - 20, PAPER);
        } else if (!visible.isEmpty()) {
            g.drawString(font, text(history ? (visible.size() == 1 ? "sample" : "samples") : "types", visible.size()),
                    left + 14, top + panelHeight - 20, LABEL, false);
        }
        renderWidgets(g, mouseX, mouseY, delta);
        if (query.isEmpty()) g.drawString(font, text("search"), search.getX() + 8, top + 56, LABEL, false);
    }

    private final class ViewTab extends Button {
        private final boolean moves;

        ViewTab(int x, int width, boolean moves) {
            super(left + x, top + 26, width, 19, text(moves ? "last" : "live"),
                    b -> switchView(moves), DEFAULT_NARRATION);
            this.moves = moves;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
            StoragePanel.tab(g, font, getX(), getY(), getWidth(), getMessage(),
                    moves ? GOLD : AQUA, history == moves, isHoveredOrFocused());
        }
    }

    private final class Row extends Button {
        private Entry entry;
        private Component label, held, stored;

        Row(int i) {
            super(left + 12, top + 85 + i * 21, panelWidth - 24, 20, Component.empty(),
                    b -> select(((Row)b).entry), DEFAULT_NARRATION);
        }

        void bind(Entry value) {
            entry = value;
            visible = value != null;
            active = visible && (history ? value.example.location() != null : supported);
            if (!visible) return;
            var id = BuiltInRegistries.ITEM.getKey(value.icon.getItem());
            Component tooltip;
            if (history) {
                var location = value.example.location();
                stored = location == null ? text("unloaded") : Component.literal(location.toShortString());
                tooltip = text(RecentTransfer.fromStorage() ? "taken" : "sent", value.title, stored);
            } else {
                held = Component.literal(Long.toString(inventoryCount(value.icon.getItem())));
                stored = Component.literal(Integer.toString(value.count));
                tooltip = text("detail", value.title, held, stored);
            }
            int space = getWidth() - 34 - (history ? font.width(stored) : 115);
            label = Component.literal(font.width(value.title) <= space ? value.title
                    : font.plainSubstrByWidth(value.title, Math.max(0, space - 7)) + "…");
            setMessage(tooltip);
            setTooltip(Tooltip.create(tooltip.copy().append("\n").append(Component.literal(id.toString())
                    .withStyle(net.minecraft.ChatFormatting.GRAY))));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
            StoragePanel.row(g, font, getX(), getY(), getWidth(), entry.icon, label,
                    history ? null : held, stored, active && isHoveredOrFocused());
        }
    }
}
