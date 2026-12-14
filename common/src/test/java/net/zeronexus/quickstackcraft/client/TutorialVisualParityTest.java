package net.zeronexus.quickstackcraft.client;

import net.zeronexus.quickstackcraft.logic.StorageListState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TutorialVisualParityTest {

    @Test
    void inventoryToolbarFitsBetweenRecipeBookAndPanelEdge() {
        int recipeBookRight = 124;
        int inventoryWidth = 176;

        assertEquals(128, InventoryToolbarLayout.buttonX(0, 0));
        assertEquals(143, InventoryToolbarLayout.buttonX(0, 1));
        assertEquals(158, InventoryToolbarLayout.buttonX(0, 2));
        assertTrue(InventoryToolbarLayout.buttonX(0, 0) >= recipeBookRight + 4);
        assertTrue(InventoryToolbarLayout.buttonX(0, 2) + InventoryToolbarLayout.BUTTON_SIZE <= inventoryWidth - 6);
        assertTrue(InventoryToolbarLayout.SETTINGS_X + InventoryToolbarLayout.BUTTON_SIZE <= inventoryWidth - 5);
        assertTrue(InventoryToolbarLayout.UTILITIES_Y + InventoryToolbarLayout.BUTTON_SIZE <= 18);
    }

    @Test
    void whitelistAndBlacklistColorsAreSharedWithTutorialScenes() {
        assertEquals(0xFF4FDB6B,
                StorageHighlightPalette.listStateArgb(StorageListState.WHITELISTED));
        assertEquals(0xFFF0454D,
                StorageHighlightPalette.listStateArgb(StorageListState.BLACKLISTED));
        assertEquals(0xFF40C7EB,
                StorageHighlightPalette.listStateArgb(StorageListState.DEFAULT));
        assertEquals(0xFF45D4E8, StorageHighlightPalette.sourceArgb());
    }

    @Test
    void destinationAppearanceUsesTheSelectedColorAndOpacity() {
        assertEquals(0x804FC3F7,
                StorageHighlightPalette.destinationArgb("4FC3F7", 0.5D));
        assertEquals(0xFFFFD700,
                StorageHighlightPalette.destinationArgb("not-a-color", 1.5D));
    }
}
