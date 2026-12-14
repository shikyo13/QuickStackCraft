package net.zeronexus.quickstackcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.zeronexus.quickstackcraft.network.ContainerHighlightS2CPacket;
import net.zeronexus.quickstackcraft.network.StorageTransferS2CPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Only the latest transfer in the current world. Never retain inventories or entity references. */
final class RecentTransfer {
    private static List<Example> examples = List.of();
    private static ContainerHighlightS2CPacket.HighlightKind kind;
    private static List<BlockPos> blocks = List.of();
    private static List<Vehicle> vehicles = List.of();

    private record Vehicle(int id, UUID uuid) {
        boolean available() {
            var level = Minecraft.getInstance().level;
            var current = level == null ? null : level.getEntity(id);
            return current != null && current.getUUID().equals(uuid);
        }
    }

    private static long revision;

    record Example(ItemStack icon, BlockPos pos, int entityId, UUID uuid) {
        BlockPos location() {
            if (pos != null) return pos;
            var level = Minecraft.getInstance().level;
            var entity = level == null ? null : level.getEntity(entityId);
            return entity != null && entity.getUUID().equals(uuid) ? entity.blockPosition() : null;
        }
    }

    static void remember(StorageTransferS2CPacket packet) {
        var level = Minecraft.getInstance().level;
        var result = new ArrayList<Example>(packet.samples().size());
        for (var sample : packet.samples()) {
            var item = BuiltInRegistries.ITEM.getOptional(sample.item()).orElse(null);
            if (item == null) continue;
            var entity = level == null || sample.block() != null ? null : level.getEntity(sample.entityId());
            result.add(new Example(new ItemStack(item), sample.block(), sample.entityId(),
                    entity == null ? null : entity.getUUID()));
        }
        // The highlights cover every location even when the transfer only sends a few item icons.
        blocks = List.copyOf(packet.highlights().blockPositions());
        var mobile = new ArrayList<Vehicle>();
        for (int id : packet.highlights().entityIds()) {
            var entity = level == null ? null : level.getEntity(id);
            if (entity != null) mobile.add(new Vehicle(id, entity.getUUID()));
        }
        vehicles = List.copyOf(mobile);
        examples = List.copyOf(result);
        kind = packet.highlights().kind();
        revision++;
    }

    static List<Example> examples() { return examples; }
    static long revision() { return revision; }
    static boolean fromStorage() { return kind == ContainerHighlightS2CPacket.HighlightKind.SOURCE; }

    static int locations() {
        int total = blocks.size();
        for (Vehicle vehicle : vehicles) if (vehicle.available()) total++;
        return total;
    }

    static int showAll() {
        List<Integer> entities = vehicles.stream().filter(Vehicle::available).map(Vehicle::id).toList();
        int total = blocks.size() + entities.size();
        if (total > 0) ContainerHighlightRenderer.onHighlightReceived(kind, blocks, entities);
        return total;
    }

    static void show(Example example) {
        if (!examples.contains(example) || example.location() == null) return;
        ContainerHighlightRenderer.onHighlightReceived(kind,
                example.pos == null ? List.of() : List.of(example.pos),
                example.pos == null ? List.of(example.entityId) : List.of());
    }

    static void clear() {
        examples = List.of();
        blocks = List.of();
        vehicles = List.of();
        kind = null;
        revision++;
    }

    private RecentTransfer() {}
}
