package net.zeronexus.quickstackcraft.logic;

import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.zeronexus.quickstackcraft.mixin.ContainerLockAccessor;
import net.zeronexus.quickstackcraft.mixin.LootTableAccessor;
import net.zeronexus.quickstackcraft.util.ContainerAccess;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Scans for nearby containers using chunk-based BlockEntity iteration
 * instead of brute-force position checking.
 */
public final class ContainerScanner {

    private ContainerScanner() {}

    /**
     * Find all accessible containers within the given radius of a position.
     * Results are sorted by distance from the center position (closest first).
     */
    public static List<ContainerAccess> findNearby(Level level, Vec3 center, int radius, boolean includeEntities) {
        List<ContainerAccess> results = new ArrayList<>();
        double radiusSq = (double) radius * radius;
        BlockPos centerBlock = BlockPos.containing(center);

        // Track positions we've already processed (for double chest dedup)
        Set<BlockPos> processed = new HashSet<>();

        // Compute chunk range overlapping the scan sphere
        int minChunkX = SectionPos.blockToSectionCoord(centerBlock.getX() - radius);
        int maxChunkX = SectionPos.blockToSectionCoord(centerBlock.getX() + radius);
        int minChunkZ = SectionPos.blockToSectionCoord(centerBlock.getZ() - radius);
        int maxChunkZ = SectionPos.blockToSectionCoord(centerBlock.getZ() + radius);

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;

                for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                    BlockPos pos = entry.getKey();
                    BlockEntity be = entry.getValue();

                    if (processed.contains(pos)) continue;

                    double distSq = center.distanceToSqr(Vec3.atCenterOf(pos));
                    if (distSq > radiusSq) continue;

                    if (unavailable(be)) continue;
                    BlockState state = be.getBlockState();
                    BlockPos other = pairedChestPosition(pos, state);
                    if (other != null) {
                        if (!level.hasChunkAt(other)) continue;
                        BlockEntity partner = level.getBlockEntity(other);
                        if (unavailable(partner) || !isPartner(pos, state, other, partner.getBlockState())) continue;
                    }

                    Container container = getContainerFromBlockEntity(level, pos, be, state);
                    if (container == null || !StorageRecognitionPolicy.accepts(state, be, container)) continue;
                    if (other != null) processed.add(other);
                    results.add(new ContainerAccess(container, pos, other, distSq));
                }
            }
        }

        // Scan entity inventories (donkeys, llamas, chest boats, chest minecarts)
        if (includeEntities) {
            AABB scanBox = new AABB(
                center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius
            );
            for (Entity entity : level.getEntities(null, scanBox)) {
                Container container = getContainerFromEntity(entity);
                if (container == null) continue;

                double distSq = center.distanceToSqr(entity.position());
                if (distSq > radiusSq) continue;

                results.add(new ContainerAccess(container, entity, distSq));
            }
        }

        results.sort(Comparator.comparingDouble(ContainerAccess::distanceSq));
        return results;
    }

    /** Do not open a locked container or generate its loot during a passive scan. */
    private static boolean unavailable(BlockEntity entity) {
        if (entity == null || entity.isRemoved()) return true;
        if (entity instanceof ContainerLockAccessor locked
                && !locked.quickstackcraft$lock().unlocksWith(ItemStack.EMPTY)) return true;
        return entity instanceof LootTableAccessor storage && storage.quickstackcraft$lootTable() != null;
    }

    // Modded chests can use the vanilla pair properties while exposing one item handler
    // through both blocks. Keep both addresses even if only one is in search range.
    static BlockPos pairedChestPosition(BlockPos pos, BlockState state) {
        if (!state.hasProperty(ChestBlock.TYPE) || !state.hasProperty(ChestBlock.FACING)
                || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return null;
        return pos.relative(ChestBlock.getConnectedDirection(state));
    }

    static boolean isPartner(BlockPos pos, BlockState state, BlockPos other, BlockState partner) {
        return state.is(partner.getBlock())
                && partner.getValue(ChestBlock.FACING) == state.getValue(ChestBlock.FACING)
                && pos.equals(pairedChestPosition(other, partner));
    }

    private static Container getContainerFromBlockEntity(Level level, BlockPos pos, BlockEntity be, BlockState state) {
        if (state.getBlock() instanceof ChestBlock chestBlock) {
            return ChestBlock.getContainer(chestBlock, state, level, pos, true);
        }
        return be instanceof Container container ? container : getContainerFromCapability(level, pos);
    }

    /**
     * Platform-specific: try to get a Container from a block via capabilities.
     * On NeoForge, queries IItemHandler capability and wraps it.
     * On Fabric, returns null (most Fabric mods implement Container directly).
     */
    @ExpectPlatform
    public static Container getContainerFromCapability(Level level, BlockPos pos) {
        throw new AssertionError("Not implemented");
    }

    public static boolean hasItemStorage(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof Container container && container.getContainerSize() > 0) {
            return true;
        }
        Container capability = getContainerFromCapability(level, pos);
        return capability != null && capability.getContainerSize() > 0;
    }

    /**
     * Extract a Container from an entity (donkeys, llamas, chest boats, minecarts).
     */
    private static Container getContainerFromEntity(Entity entity) {
        // Chest boats, chest minecarts, hopper minecarts
        if (entity instanceof ContainerEntity ce && ce.getLootTable() == null) {
            return ce;
        }
        // TODO: Donkeys/mules/llamas need an accessor mixin for their inventory
        return null;
    }
}
