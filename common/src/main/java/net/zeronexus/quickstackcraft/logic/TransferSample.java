package net.zeronexus.quickstackcraft.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.zeronexus.quickstackcraft.util.ContainerAccess;

import java.util.ArrayList;
import java.util.List;

/** Cosmetic item types observed during a successful transfer. No stack data leaves the inventory. */
public record TransferSample(ResourceLocation item, BlockPos block, int entityId) {
    public static final int LIMIT = 8;

    static final class Collector {
        private final List<TransferSample> samples = new ArrayList<>();

        void accepted(ItemStack stack, ContainerAccess storage) {
            if (samples.size() == LIMIT || stack.isEmpty()) return;
            BlockPos block = storage.blockPos();
            if (block == null && storage.entity() == null) return;
            int entityId = block == null ? storage.entity().getId() : -1;
            ResourceLocation item = BuiltInRegistries.ITEM.getKey(stack.getItem());
            for (TransferSample sample : samples) {
                if (sample.item.equals(item) && sample.entityId == entityId
                        && java.util.Objects.equals(sample.block, block)) return;
            }
            samples.add(new TransferSample(item, block, entityId));
        }

        List<TransferSample> result() {
            return List.copyOf(samples);
        }
    }
}
