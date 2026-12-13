package net.zeronexus.quickstackcraft.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

public record ContainerHighlightS2CPacket(
        HighlightKind kind,
        List<BlockPos> blockPositions,
        List<Integer> entityIds) implements CustomPacketPayload {

    public enum HighlightKind {
        DESTINATION,
        SOURCE
    }

    public static final CustomPacketPayload.Type<ContainerHighlightS2CPacket> TYPE =
            new CustomPacketPayload.Type<>(ModNetworking.id("highlight"));

    public static final StreamCodec<FriendlyByteBuf, ContainerHighlightS2CPacket> CODEC =
            StreamCodec.of(ContainerHighlightS2CPacket::encode, ContainerHighlightS2CPacket::decode);

    private static void encode(FriendlyByteBuf buf, ContainerHighlightS2CPacket pkt) {
        buf.writeEnum(pkt.kind);
        buf.writeVarInt(pkt.blockPositions.size());
        for (BlockPos pos : pkt.blockPositions) {
            buf.writeVarInt(pos.getX());
            buf.writeVarInt(pos.getY());
            buf.writeVarInt(pos.getZ());
        }
        buf.writeVarInt(pkt.entityIds.size());
        for (int id : pkt.entityIds) {
            buf.writeVarInt(id);
        }
    }

    private static ContainerHighlightS2CPacket decode(FriendlyByteBuf buf) {
        HighlightKind kind = buf.readEnum(HighlightKind.class);
        int blockCount = buf.readVarInt();
        if (blockCount < 0 || blockCount > buf.readableBytes() / 3) {
            throw new IllegalArgumentException("Invalid block highlight count");
        }
        List<BlockPos> positions = new ArrayList<>(blockCount);
        for (int i = 0; i < blockCount; i++) {
            positions.add(new BlockPos(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        }
        int entityCount = buf.readVarInt();
        if (entityCount < 0 || entityCount > buf.readableBytes()) {
            throw new IllegalArgumentException("Invalid entity highlight count");
        }
        List<Integer> entityIds = new ArrayList<>(entityCount);
        for (int i = 0; i < entityCount; i++) {
            entityIds.add(buf.readVarInt());
        }
        return new ContainerHighlightS2CPacket(kind, positions, entityIds);
    }

    @Override
    public Type<ContainerHighlightS2CPacket> type() {
        return TYPE;
    }
}
