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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.core.Direction;
import net.zeronexus.quickstackcraft.util.DirectInsertContainer;
import net.zeronexus.quickstackcraft.client.NearbyItemsCache;
import net.zeronexus.quickstackcraft.util.ContainerAccess;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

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

    @Test
    void aSecondViewOfTheOpenChestCannotReceiveItsOnlyDiamond() {
        for (var mode : InventoryTransferService.DepositMode.values()) {
            SimpleContainer chest = new SimpleContainer(new ItemStack(Items.DIAMOND));
            SimpleContainer secondView = new SimpleContainer(1) {
                @Override public ItemStack getItem(int index) { return chest.getItem(index); }
                @Override public void setItem(int index, ItemStack stack) { chest.setItem(index, stack); }
            };
            Slot slot = new Slot(chest, 0, 0, 0);
            var result = InventoryTransferService.moveOpenContainer(null, List.of(slot),
                    destinations(secondView), mode);
            assertEquals(1, slot.getItem().getCount());
            assertFalse(result.didSomething());
        }
    }

    @Test
    void shulkerBoxesRejectNestedBoxesFromInventoryAndOpenStorage() {
        var box = new ShulkerBoxBlockEntity(BlockPos.ZERO, Blocks.WHITE_SHULKER_BOX.defaultBlockState());
        var target = new ContainerAccess(box, BlockPos.ZERO, 1);
        Inventory player = new Inventory(null);
        player.setItem(9, new ItemStack(Items.RED_SHULKER_BOX));
        player.setItem(10, new ItemStack(Items.EMERALD, 3));

        var result = InventoryTransferService.moveInventory(player, List.of(target), false,
                slot -> false, ANY_STORAGE);
        assertEquals(3, result.itemsMoved());
        assertTrue(player.getItem(9).is(Items.RED_SHULKER_BOX));
        assertEquals(3, box.countItem(Items.EMERALD));
        assertEquals(0, box.countItem(Items.RED_SHULKER_BOX));

        var chest = new SimpleContainer(new ItemStack(Items.SHULKER_BOX));
        var source = List.of(new Slot(chest, 0, 0, 0));
        assertFalse(InventoryTransferService.moveOpenContainer(null, source, List.of(target),
                ANY_STORAGE).didSomething());
        assertTrue(chest.getItem(0).is(Items.SHULKER_BOX));

        var barrel = new SimpleContainer(1);
        var other = new ContainerAccess(barrel, BlockPos.ZERO.above(), 2);
        assertEquals(1, InventoryTransferService.moveOpenContainer(null, source,
                List.of(target, other), ANY_STORAGE).itemsMoved());
        assertTrue(barrel.getItem(0).is(Items.SHULKER_BOX));
        assertTrue(chest.isEmpty());
    }

    @Test
    void onlyAcceptedQuantitiesLeaveOpenStorage() {
        SimpleContainer chest = new SimpleContainer(new ItemStack(Items.IRON_INGOT, 37),
                new ItemStack(Items.EMERALD, 5));
        SimpleContainer barrel = new SimpleContainer(new ItemStack(Items.IRON_INGOT, 60));
        var result = InventoryTransferService.moveOpenContainer(null,
                List.of(new Slot(chest, 0, 0, 0), new Slot(chest, 1, 0, 0)),
                destinations(barrel), MATCHING_STORAGE);
        assertEquals(4, result.itemsMoved());
        assertEquals(64, barrel.getItem(0).getCount());
        assertEquals(33, chest.getItem(0).getCount());
        assertEquals(5, chest.getItem(1).getCount());
    }

    @Test
    void restrictedExtractionCannotDuplicateItems() {
        SimpleContainer chest = new SimpleContainer(new ItemStack(Items.DIAMOND, 10));
        Slot slot = new Slot(chest, 0, 0, 0) {
            @Override public ItemStack remove(int count) { return super.remove(Math.min(3, count)); }
        };
        SimpleContainer barrel = new SimpleContainer(1);
        var result = InventoryTransferService.moveOpenContainer(null, List.of(slot),
                destinations(barrel), ANY_STORAGE);
        assertEquals(10, slot.getItem().getCount() + barrel.getItem(0).getCount());
        assertEquals(barrel.getItem(0).getCount(), result.itemsMoved());
        assertTrue(result.didSomething());
    }

    private static class LargeSlot extends Slot {
        private ItemStack stock;
        private final int limit;
        int calls;
        int taken;

        LargeSlot(int count, int limit) {
            super(new SimpleContainer(1), 0, 0, 0);
            this.stock = new ItemStack(Items.DIAMOND, count);
            this.limit = limit;
        }

        @Override public ItemStack getItem() { return stock; }
        @Override public int getMaxStackSize(ItemStack stack) { return Integer.MAX_VALUE; }
        @Override public void set(ItemStack stack) { stock = stack; }
        @Override public void onTake(net.minecraft.world.entity.player.Player player, ItemStack stack) {
            taken += stack.getCount();
        }
        @Override public ItemStack remove(int requested) {
            calls++;
            return stock.split(Math.min(requested, limit));
        }
    }

    @Test
    void oversizedStacksConserveItemsAtEveryCapacityBoundary() {
        for (var mode : InventoryTransferService.DepositMode.values()) {
            for (int limit : new int[]{3, 16, 64, 512}) {
                for (int count : new int[]{1, 63, 64, 65, 127, 128, 129, 256, 511, 512}) {
                    for (int room : new int[]{0, 1, 3, 63, 64, 65, 67, 127, 191, 511, 512, 575}) {
                        LargeSlot source = new LargeSlot(count, limit);
                        SimpleContainer target = new SimpleContainer(room / 64 + 1);
                        int seed = 64 - room % 64;
                        target.setItem(0, new ItemStack(Items.DIAMOND, seed));
                        int moved = Math.min(count, room);
                        for (int pass = 0; pass < 2; pass++) {
                            var result = InventoryTransferService.moveOpenContainer(null, List.of(source),
                                    destinations(target), mode);
                            assertEquals(pass == 0 ? moved : 0, result.itemsMoved());
                            assertEquals(result.didSomething() ? 1 : 0, result.containersUsed());
                            assertEquals(count - moved, source.getItem().getCount());
                            assertEquals(moved, source.taken);
                            assertEquals(seed + moved, target.countItem(Items.DIAMOND));
                        }
                    }
                }
            }
        }
    }

    @Test
    void fabricatedOrInconsistentExtractionsCannotCreditStorage() {
        for (int debit : new int[]{0, 1, 64}) {
            LargeSlot source = new LargeSlot(512, 64) {
                @Override public ItemStack remove(int requested) {
                    calls++;
                    getItem().shrink(debit);
                    return new ItemStack(debit == 64 ? Items.COAL : Items.DIAMOND, 64);
                }
            };
            SimpleContainer barrel = new SimpleContainer(9);
            var result = InventoryTransferService.moveOpenContainer(null, List.of(source),
                    destinations(barrel), ANY_STORAGE);
            assertFalse(result.didSomething());
            assertTrue(barrel.isEmpty());
            assertEquals(512, source.getItem().getCount());
            assertEquals(1, source.calls);
        }
    }

    @Test
    void aCallbackCannotDrainARefillOrAReplacementStack() {
        for (var item : List.of(Items.DIAMOND, Items.EMERALD)) {
            LargeSlot source = new LargeSlot(512, 64);
            SimpleContainer target = new SimpleContainer(10) {
                @Override public void setItem(int index, ItemStack stack) {
                    super.setItem(index, stack);
                    source.set(new ItemStack(item, 512));
                }
            };
            var result = InventoryTransferService.moveOpenContainer(null, List.of(source),
                    destinations(target), ANY_STORAGE);
            assertEquals(64, result.itemsMoved());
            assertEquals(64, target.countItem(Items.DIAMOND));
            assertEquals(1, source.calls);
            assertTrue(source.getItem().is(item));
            assertEquals(512, source.getItem().getCount());
        }
    }

    @Test
    void aFullOrSharedDestinationCannotConsumeAnOversizedStack() {
        LargeSlot source = new LargeSlot(512, 64);
        SimpleContainer alias = new SimpleContainer(2) {
            @Override public ItemStack getItem(int i) { return i == 1 ? source.getItem() : super.getItem(i); }
        };
        SimpleContainer barrel = new SimpleContainer(new ItemStack(Items.DIAMOND, 64));
        var targets = List.of(new ContainerAccess(alias, BlockPos.ZERO, 1),
                new ContainerAccess(barrel, BlockPos.ZERO.above(), 2));
        var result = InventoryTransferService.moveOpenContainer(null, List.of(source), targets, ANY_STORAGE);
        assertFalse(result.didSomething());
        assertTrue(alias.getItem(0).isEmpty());
        assertEquals(512, source.getItem().getCount());
        assertEquals(0, source.taken);
        assertEquals(64, barrel.countItem(Items.DIAMOND));
    }

    @Test
    void oneClickOnAnExtremeStackHasBoundedWorkAndAnExactReceipt() {
        LargeSlot source = new LargeSlot(Integer.MAX_VALUE, 64);
        class Bulk extends SimpleContainer implements DirectInsertContainer {
            int received;
            Bulk() { super(1); }
            @Override public ItemStack insertDirect(ItemStack offered) {
                assertTrue(offered.getCount() <= 64);
                assertTrue(source.calls <= 256);
                received += offered.getCount();
                return ItemStack.EMPTY;
            }
        }
        Bulk target = new Bulk();
        var result = InventoryTransferService.moveOpenContainer(null, List.of(source),
                destinations(target), ANY_STORAGE);
        assertEquals(256 * 64, target.received);
        assertEquals(target.received, result.itemsMoved());
        assertEquals(Integer.MAX_VALUE - target.received, source.getItem().getCount());
    }

    @Test
    void ignoredWritesCannotEatItemsOrReportSuccess() {
        SimpleContainer storage = new SimpleContainer(1) {
            @Override public void setItem(int index, ItemStack stack) { }
        };
        SimpleContainer chest = new SimpleContainer(new ItemStack(Items.DIAMOND, 7));
        var result = InventoryTransferService.moveOpenContainer(null, List.of(new Slot(chest, 0, 0, 0)),
                destinations(storage), ANY_STORAGE);
        assertEquals(7, chest.getItem(0).getCount());
        assertFalse(result.didSomething());
    }

    @Test
    void destinationCallbacksCannotIncreaseTheAmountDebited() {
        Inventory inv = new Inventory(null);
        inv.setItem(9, new ItemStack(Items.DIAMOND, 5));
        class Storage extends SimpleContainer implements DirectInsertContainer {
            Storage() { super(1); }
            @Override public ItemStack insertDirect(ItemStack offered) {
                inv.getItem(9).grow(2);
                setItem(0, offered.copy());
                return ItemStack.EMPTY;
            }
        }
        Storage storage = new Storage();
        var result = InventoryTransferService.moveInventory(inv, destinations(storage),
                false, slot -> false, ANY_STORAGE);
        assertEquals(5, result.itemsMoved());
        assertEquals(5, storage.getItem(0).getCount());
        assertEquals(2, inv.getItem(9).getCount());
    }

    @Test
    void eitherAddressOfAPairedChestIsExcludedInEveryDirection() {
        BlockPos pos = new BlockPos(15, 64, 15);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            for (ChestType side : List.of(ChestType.LEFT, ChestType.RIGHT)) {
                var state = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, direction)
                        .setValue(ChestBlock.TYPE, side);
                BlockPos other = ContainerScanner.pairedChestPosition(pos, state);
                assertNotNull(other);
                var partner = state.setValue(ChestBlock.TYPE, side == ChestType.LEFT ? ChestType.RIGHT : ChestType.LEFT);
                assertTrue(ContainerScanner.isPartner(pos, state, other, partner));
                assertFalse(ContainerScanner.isPartner(pos, state, other, state));
                assertFalse(ContainerScanner.isPartner(pos, state, other, Blocks.BARREL.defaultBlockState()));
                var chest = new ContainerAccess(new SimpleContainer(1), pos, other, 1);
                var neighbor = new ContainerAccess(new SimpleContainer(1), pos.above(), 2);
                for (BlockPos opened : List.of(pos, other)) {
                    var source = new OpenContainerSource.Selection(List.of(), List.of(), Set.of(opened));
                    assertEquals(List.of(neighbor), source.excludeOpenStorage(List.of(chest, neighbor)));
                }
            }
        }
        assertNull(ContainerScanner.pairedChestPosition(pos, Blocks.CHEST.defaultBlockState()));
    }

    private static List<ContainerAccess> destinations(SimpleContainer container) {
        return List.of(new ContainerAccess(container, BlockPos.ZERO, 1.0D));
    }
}
