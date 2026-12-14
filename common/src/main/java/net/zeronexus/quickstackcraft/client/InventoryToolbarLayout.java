package net.zeronexus.quickstackcraft.client;

public final class InventoryToolbarLayout {

    public static final int OFFSET_X = 128;
    public static final int OFFSET_Y = 64;
    public static final int BUTTON_SIZE = 12;
    public static final int BUTTON_GAP = 3;
    public static final String QUICK_STACK_LABEL = "Q";
    public static final String RESTOCK_LABEL = "R";
    public static final String DUMP_LABEL = "D";

    private InventoryToolbarLayout() {}

    public static int buttonX(int inventoryLeft, int index) {
        return inventoryLeft + OFFSET_X + index * (BUTTON_SIZE + BUTTON_GAP);
    }

    public static int buttonY(int inventoryTop) {
        return inventoryTop + OFFSET_Y;
    }

    public static Position position(int anchorX, int anchorY, int count, int size, int gap,
                                    int screenWidth, int screenHeight, ToolbarPreferences preferences) {
        int toolbarWidth = count * size + Math.max(0, count - 1) * gap;
        int x = net.minecraft.util.Mth.clamp(anchorX + preferences.offsetX(), 0, Math.max(0, screenWidth - toolbarWidth));
        int y = net.minecraft.util.Mth.clamp(anchorY + preferences.offsetY(), 0, Math.max(0, screenHeight - size));
        return new Position(x, y);
    }

    public record StoragePosition(int x, int y, boolean beside) {
        public int buttonX(int index) { return beside ? x : x + 20 * index; }
        public int buttonY(int index) { return beside ? y + 20 * index : y; }
    }

    public static StoragePosition storagePosition(int left, int top, int width, int height,
                                                   ToolbarPreferences preferences) {
        // Tall chests can use the whole height at large GUI scales. Leave the title and slots clear.
        boolean beside = top < 24 && left >= 21;
        int x = (beside ? left - 21 : left + 2) + preferences.offsetX();
        int y = (beside ? Math.max(40, top + 18) : Math.max(2, top - 20)) + preferences.offsetY();
        return new StoragePosition(clamp(x, width - (beside ? 18 : 58)),
                clamp(y, height - (beside ? 58 : 18)), beside);
    }

    public static final int SEARCH_X = 144;
    public static final int SETTINGS_X = 159;
    public static final int UTILITIES_Y = 6;

    public record InventoryPosition(int x, int y, int searchX, int utilityY) {
        public int settingsX() { return searchX + SETTINGS_X - SEARCH_X; }
    }

    public static InventoryPosition inventoryPosition(int left, int top, int width, int height,
                                                      ToolbarPreferences preferences, boolean longTitle) {
        // Reserve the recipe book and avoid squeezing a translated heading under the two icons.
        boolean above = preferences.above() || longTitle;
        int actionsWidth = 3 * BUTTON_SIZE + 2 * BUTTON_GAP;
        int panelWidth = above ? actionsWidth + 7 + 2 * BUTTON_SIZE + BUTTON_GAP : actionsWidth;
        int startX = above ? 170 - panelWidth : OFFSET_X;
        int startY = above ? -17 : OFFSET_Y;
        int x = clamp(left + startX + preferences.offsetX(), width - panelWidth);
        int y = clamp(top + startY + preferences.offsetY(), height - BUTTON_SIZE);
        if (overlapsBook(x, y, panelWidth, left, top)) {
            y = Math.max(0, top - 17);
        }
        if (above) return new InventoryPosition(x, y, x + actionsWidth + 7, y);
        int searchX = clamp(left + SEARCH_X + preferences.offsetX(), width - 27);
        int utilityY = clamp(top + UTILITIES_Y + preferences.offsetY(), height - BUTTON_SIZE);
        if (overlapsBook(searchX, utilityY, 27, left, top)
                || (utilityY < y + BUTTON_SIZE && y < utilityY + BUTTON_SIZE)) {
            utilityY = y >= 17 ? y - 16 : y + 16;
        }
        return new InventoryPosition(x, y, searchX, utilityY);
    }

    private static boolean overlapsBook(int x, int y, int span, int left, int top) {
        return x < left + 124 && x + span > left + 104 && y < top + 79 && y + BUTTON_SIZE > top + 61;
    }

    private static int clamp(int position, int max) {
        return Math.max(0, Math.min(max, position));
    }

    public record Position(int x, int y) {}

    public static double scaledButtonCenterX(int guiX, float scale, int index) {
        return guiX + (OFFSET_X + index * (BUTTON_SIZE + BUTTON_GAP) + BUTTON_SIZE / 2.0D) * scale;
    }

    public static double scaledButtonCenterY(int guiY, float scale) {
        return guiY + (OFFSET_Y + BUTTON_SIZE / 2.0D) * scale;
    }
}
