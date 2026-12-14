package net.zeronexus.quickstackcraft.client;

import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class ToolbarPreferencesTest {

    @Test
    void olderClientFilesKeepBothToolbarsVisibleAtTheirDefaultPositions() {
        Properties values = new Properties();
        values.setProperty("outlineColor", "4FC3F7");
        assertEquals(ToolbarPreferences.DEFAULT, ToolbarPreferences.read(values, "inventoryButtons"));
        assertEquals(ToolbarPreferences.DEFAULT, ToolbarPreferences.read(values, "storageButtons"));
    }

    @Test
    void independentVisibilityAndPixelOffsetsSurvivePersistence() {
        Properties values = new Properties();
        ToolbarPreferences inventory = new ToolbarPreferences(false, -137, 52);
        ToolbarPreferences storage = new ToolbarPreferences(true, 48, -19);
        inventory.write(values, "inventoryButtons");
        storage.write(values, "storageButtons");
        assertEquals(inventory, ToolbarPreferences.read(values, "inventoryButtons"));
        assertEquals(storage, ToolbarPreferences.read(values, "storageButtons"));
    }

    @Test
    void malformedPreferencesDoNotHideOrLoseTheToolbar() {
        Properties values = new Properties();
        values.setProperty("inventoryButtons.visible", "maybe");
        values.setProperty("inventoryButtons.offsetX", "not a number");
        values.setProperty("inventoryButtons.offsetY", "99999999999999");
        assertEquals(ToolbarPreferences.DEFAULT, ToolbarPreferences.read(values, "inventoryButtons"));
    }

    @Test
    void positionFollowsItsAnchorWhenRecipeBookMovesTheInventory() {
        ToolbarPreferences preferences = new ToolbarPreferences(true, -20, 14);
        var before = InventoryToolbarLayout.position(200, 100, 4, 12, 1, 600, 360, preferences);
        var after = InventoryToolbarLayout.position(277, 100, 4, 12, 1, 600, 360, preferences);
        assertEquals(77, after.x() - before.x());
        assertEquals(114, after.y());
    }

    @Test
    void resizingKeepsEveryButtonOnScreenWithoutRewritingOffsets() {
        ToolbarPreferences preferences = new ToolbarPreferences(true, 4000, -4000);
        var position = InventoryToolbarLayout.position(120, 62, 4, 12, 1, 320, 240, preferences);
        assertEquals(269, position.x());
        assertEquals(0, position.y());
        assertEquals(4000, preferences.offsetX());
        assertEquals(new ToolbarPreferences(true, 4096, -4096),
                new ToolbarPreferences(true, Integer.MAX_VALUE, Integer.MIN_VALUE));
    }

    @Test
    void buttonsStaySeparateFromTheBookAndEachOtherAtBothEdges() {
        for (boolean above : new boolean[]{true, false}) {
            for (int offset = -320; offset < 321; offset++) {
                for (int dy : new int[]{-256, -80, -6, 0, 4, 56, 70, 144, 256}) {
                    var p = InventoryToolbarLayout.inventoryPosition(72, 37, 320, 240,
                            new ToolbarPreferences(true, offset, dy, above), false);
                    assertTrue(p.x() >= 0 && p.x() + 42 <= 320);
                    assertTrue(p.searchX() >= 0 && p.settingsX() + 12 <= 320);
                    assertTrue(p.y() >= 0 && p.y() + 12 <= 240 && p.utilityY() >= 0 && p.utilityY() + 12 <= 240);
                    if (p.y() < 116 && p.y() + 12 > 98) assertTrue(p.x() >= 196 || p.x() + 42 <= 176);
                    if (p.utilityY() < 116 && p.utilityY() + 12 > 98) {
                        assertTrue(p.searchX() >= 196 || p.settingsX() + 12 <= 176);
                    }
                    assertTrue(p.searchX() >= p.x() + 42 || p.settingsX() + 12 <= p.x()
                            || Math.abs(p.utilityY() - p.y()) >= 12);
                }
            }
        }
    }

    @Test
    void aboveInventoryOptionIsLocalAndSurvivesReloading() {
        var options = new ToolbarPreferences(true, 4, 3, true);
        Properties settings = new Properties();
        options.write(settings, "inventoryButtons");
        assertEquals(options, ToolbarPreferences.read(settings, "inventoryButtons"));
        assertEquals(ToolbarPreferences.DEFAULT, ToolbarPreferences.read(settings, "storageButtons"));
    }

    @Test
    void tallStorageKeepsControlsClearOfTheTitleAndTransferMessage() {
        for (int top : new int[]{-19, 0, 14, 15, 19, 23, 24, 32, 80}) {
            var position = InventoryToolbarLayout.storagePosition(72, top, 320, 240, ToolbarPreferences.DEFAULT);
            for (int i = 0; i < 3; ++i) {
                int x = position.buttonX(i);
                int y = position.buttonY(i);
                assertTrue(x >= 0 && x + 18 <= 320 && y >= 0 && y + 18 <= 240);
                assertTrue(x + 18 <= 72 || y + 18 <= top);
                if (top < 24) assertTrue(y >= 40);
            }
        }
        var offset = InventoryToolbarLayout.storagePosition(72, 12, 320, 240,
                new ToolbarPreferences(true, 4000, 4000));
        assertEquals(320, offset.buttonX(2) + 18);
        assertEquals(240, offset.buttonY(2) + 18);
    }
}
