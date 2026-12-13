package net.zeronexus.quickstackcraft.logic;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.zeronexus.quickstackcraft.client.NearbyItemsCache;
import net.zeronexus.quickstackcraft.util.ContainerAccess;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.zeronexus.quickstackcraft.logic.InventoryTransferService.DepositMode.*;
import static org.junit.jupiter.api.Assertions.*;

class InventoryFlowTest {

    @BeforeAll
    static void initializeMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void hoveredStackMovesOnlyWhatFitsAndPreservesItsComponents() {
        Inventory inventory = new Inventory(null);
        ItemStack named = new ItemStack(Items.DIAMOND, 10);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Keep this name"));
        inventory.setItem(9, named);
        inventory.setItem(10, new ItemStack(Items.DIAMOND, 17));
        SimpleContainer chest = new SimpleContainer(named.copyWithCount(60));

        TransferResult result = InventoryTransferService.moveInventory(inventory, destinations(chest),
                false, slot -> slot != 9, MATCHING_STORAGE);

        assertEquals(4, result.itemsMoved());
        assertEquals(1, result.samples().size());
        assertEquals(BlockPos.ZERO, result.samples().get(0).block());
        assertEquals(1, result.containersUsed());
        assertEquals(64, chest.getItem(0).getCount());
        assertEquals(6, inventory.getItem(9).getCount());
        assertEquals(17, inventory.getItem(10).getCount());
        assertTrue(ItemStack.isSameItemSameComponents(inventory.getItem(9), chest.getItem(0)));
        assertEquals(70, inventory.getItem(9).getCount() + chest.getItem(0).getCount());
    }

    @Test
    void quickStackProtectsHotbarLockedSlotsArmorAndOffhand() {
        Inventory inventory = new Inventory(null);
        for (int slot : new int[] {0, 9, 10, 36, 40}) {
            inventory.setItem(slot, new ItemStack(Items.IRON_INGOT, 8));
        }
        SimpleContainer chest = new SimpleContainer(new ItemStack(Items.IRON_INGOT, 1));
        TransferResult result = InventoryTransferService.moveInventory(inventory, destinations(chest),
                true, slot -> slot == 9, MATCHING_STORAGE);
        assertEquals(8, result.itemsMoved());
        assertTrue(inventory.getItem(10).isEmpty());
        for (int slot : new int[] {0, 9, 36, 40}) {
            assertEquals(8, inventory.getItem(slot).getCount());
        }
    }

    @Test
    void selectingAHotbarStackDoesNotMoveOtherStacks() {
        Inventory inventory = new Inventory(null);
        inventory.setItem(0, new ItemStack(Items.IRON_INGOT, 8));
        inventory.setItem(9, new ItemStack(Items.IRON_INGOT, 12));
        SimpleContainer chest = new SimpleContainer(new ItemStack(Items.IRON_INGOT, 1));
        var result = InventoryTransferService.moveInventory(inventory, destinations(chest),
                false, slot -> slot != 0, MATCHING_STORAGE);
        assertEquals(8, result.itemsMoved());
        assertTrue(inventory.getItem(0).isEmpty());
        assertEquals(12, inventory.getItem(9).getCount());
    }

    @Test
    void fullOrNonmatchingStorageDoesNotConsumeOrReportItems() {
        Inventory inventory = new Inventory(null);
        inventory.setItem(9, new ItemStack(Items.DIAMOND, 7));
        SimpleContainer full = new SimpleContainer(new ItemStack(Items.DIAMOND, 64));
        SimpleContainer different = new SimpleContainer(new ItemStack(Items.IRON_INGOT, 1));
        SimpleContainer empty = new SimpleContainer(1);
        for (SimpleContainer chest : List.of(full, different, empty)) {
            assertFalse(InventoryTransferService.moveInventory(inventory, destinations(chest),
                    false, slot -> slot != 9, MATCHING_STORAGE).didSomething());
            assertEquals(7, inventory.getItem(9).getCount());
        }
    }

    @Test
    void differentComponentsAreNotMatchingStorage() {
        Inventory inventory = new Inventory(null);
        ItemStack named = new ItemStack(Items.DIAMOND, 7);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));
        inventory.setItem(9, named);
        SimpleContainer chest = new SimpleContainer(new ItemStack(Items.DIAMOND, 1));
        assertEquals(TransferResult.EMPTY, InventoryTransferService.moveInventory(inventory, destinations(chest),
                false, slot -> false, MATCHING_STORAGE));
        assertEquals(7, inventory.getItem(9).getCount());
    }

    @Test
    void dumpCanUseEmptyStorageWhileKeepingLockedStacks() {
        Inventory inventory = new Inventory(null);
        inventory.setItem(9, new ItemStack(Items.DIAMOND, 7));
        inventory.setItem(10, new ItemStack(Items.IRON_INGOT, 11));
        SimpleContainer chest = new SimpleContainer(2);
        var result = InventoryTransferService.moveInventory(inventory, destinations(chest),
                true, slot -> slot == 10, ANY_STORAGE);
        assertEquals(7, result.itemsMoved());
        assertEquals(7, chest.getItem(0).getCount());
        assertEquals(11, inventory.getItem(10).getCount());
    }

    @Test
    void restockFillsExistingStacksWithoutCreatingOrChangingProtectedStacks() {
        Inventory inventory = new Inventory(null);
        inventory.setItem(0, new ItemStack(Items.IRON_INGOT, 60));
        inventory.setItem(9, new ItemStack(Items.IRON_INGOT, 8));
        SimpleContainer chest = new SimpleContainer(new ItemStack(Items.IRON_INGOT, 20));
        var result = InventoryRestockService.restockInventory(inventory, destinations(chest), slot -> slot == 9);
        assertEquals(4, result.itemsMoved());
        assertEquals(1, result.samples().size());
        assertEquals(BlockPos.ZERO, result.samples().get(0).block());
        assertEquals(64, inventory.getItem(0).getCount());
        assertEquals(8, inventory.getItem(9).getCount());
        assertTrue(inventory.getItem(10).isEmpty());
        assertEquals(16, chest.getItem(0).getCount());
    }

    @Test
    void matchingStorageCountsOncePerSourceAndBreaksTiesByDistance() {
        class Probe extends ContainerAccess {
            int scans;

            Probe(int x, int count) {
                super(new SimpleContainer(new ItemStack(Items.DIAMOND, count)), new BlockPos(x, 0, 0), x * x);
            }

            @Override
            public int countItem(ItemStack stack) {
                scans++;
                return super.countItem(stack);
            }
        }
        Inventory inventory = new Inventory(null);
        inventory.setItem(9, new ItemStack(Items.DIAMOND, 3));
        inventory.setItem(10, new ItemStack(Items.DIAMOND, 2));
        Probe small = new Probe(1, 20);
        Probe near = new Probe(2, 61);
        Probe far = new Probe(3, 61);
        var result = InventoryTransferService.moveInventory(inventory, List.of(small, near, far),
                false, slot -> false, MATCHING_STORAGE);
        for (var probe : List.of(small, near, far)) assertEquals(2, probe.scans);
        assertEquals(20, small.container().getItem(0).getCount());
        assertEquals(64, near.container().getItem(0).getCount());
        assertEquals(63, far.container().getItem(0).getCount());
        assertEquals(5, result.itemsMoved());
        assertEquals(List.of(near.blockPos(), far.blockPos()),
                result.samples().stream().map(TransferSample::block).toList());
    }

    @Test
    void limitingTrailsPreservesAllDestinationsAndCounts() {
        Inventory inventory = new Inventory(null);
        inventory.setItem(9, new ItemStack(Items.DIAMOND, 12));
        var destinations = new java.util.ArrayList<ContainerAccess>();
        for (int x = 0; x < 12; ++x) {
            destinations.add(new ContainerAccess(new SimpleContainer(new ItemStack(Items.DIAMOND, 63)),
                    new BlockPos(x, 0, 0), x * x));
        }
        var result = InventoryTransferService.moveInventory(inventory, destinations,
                false, slot -> false, MATCHING_STORAGE);
        assertEquals(12, result.blockPositions().size());
        assertEquals(12, result.itemsMoved());
        assertEquals(TransferSample.LIMIT, result.samples().size());
        assertTrue(inventory.getItem(9).isEmpty());
        for (var dest : destinations) assertEquals(64, dest.container().getItem(0).getCount());
    }

    @Test
    void rejectedStorageCreatesNoTrailAndRepeatItemsShareOne() {
        Inventory inventory = new Inventory(null);
        inventory.setItem(9, new ItemStack(Items.IRON_INGOT, 7));
        inventory.setItem(10, new ItemStack(Items.IRON_INGOT, 9));
        var full = new SimpleContainer(new ItemStack(Items.IRON_INGOT, 64));
        assertTrue(InventoryTransferService.moveInventory(inventory, destinations(full),
                false, slot -> false, MATCHING_STORAGE).samples().isEmpty());
        var chest = new SimpleContainer(new ItemStack(Items.IRON_INGOT, 1));
        var result = InventoryTransferService.moveInventory(inventory, destinations(chest),
                false, slot -> false, MATCHING_STORAGE);
        assertEquals(1, result.samples().size());
        assertEquals("minecraft:iron_ingot", result.samples().get(0).item().toString());
        assertEquals(17, chest.getItem(0).getCount());
    }

    @Test
    void nearbyCacheOnlyRebuildsRecipesWhenQuantitiesChange() {
        NearbyItemsCache.clear();
        try {
            NearbyItemsCache.update(java.util.Map.of(Items.DIAMOND, 5));
            long before = NearbyItemsCache.revision();
            NearbyItemsCache.markQueried(90);
            assertFalse(NearbyItemsCache.needsRefresh(91));
            NearbyItemsCache.invalidate();
            assertTrue(NearbyItemsCache.needsRefresh(91));
            NearbyItemsCache.update(java.util.Map.of(Items.DIAMOND, 5));
            assertEquals(before, NearbyItemsCache.revision());
            NearbyItemsCache.update(java.util.Map.of(Items.DIAMOND, 2));
            assertEquals(before + 1, NearbyItemsCache.revision());
            assertEquals(2, NearbyItemsCache.getAvailable(Items.DIAMOND));
        } finally {
            NearbyItemsCache.clear();
        }
    }

    private static List<ContainerAccess> destinations(SimpleContainer container) {
        return List.of(new ContainerAccess(container, BlockPos.ZERO, 1.0D));
    }
}
