package net.zeronexus.quickstackcraft.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.zeronexus.quickstackcraft.logic.TransferSample;

import java.util.ArrayList;
import java.util.List;

public record StorageTransferS2CPacket(ContainerHighlightS2CPacket highlights,
                                      BlockPos origin, List<TransferSample> samples) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StorageTransferS2CPacket> TYPE =
            new CustomPacketPayload.Type<>(ModNetworking.id("storage_transfer"));
    public static final StreamCodec<FriendlyByteBuf, StorageTransferS2CPacket> CODEC =
            StreamCodec.of(StorageTransferS2CPacket::encode, StorageTransferS2CPacket::decode);

    private static void encode(FriendlyByteBuf buf, StorageTransferS2CPacket packet) {
        ContainerHighlightS2CPacket.CODEC.encode(buf, packet.highlights);
        buf.writeBoolean(packet.origin != null);
        if (packet.origin != null) buf.writeBlockPos(packet.origin);
        buf.writeVarInt(packet.samples.size());
        for (TransferSample sample : packet.samples) {
            buf.writeResourceLocation(sample.item());
            buf.writeBoolean(sample.block() != null);
            if (sample.block() != null) buf.writeBlockPos(sample.block());
            else buf.writeVarInt(sample.entityId());
        }
    }

    private static StorageTransferS2CPacket decode(FriendlyByteBuf buf) {
        var highlights = ContainerHighlightS2CPacket.CODEC.decode(buf);
        BlockPos origin = buf.readBoolean() ? buf.readBlockPos() : null;
        int count = buf.readVarInt();
        if (count < 0 || count > TransferSample.LIMIT) throw new IllegalArgumentException("Invalid transfer count");
        List<TransferSample> samples = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            var item = buf.readResourceLocation();
            boolean block = buf.readBoolean();
            samples.add(new TransferSample(item, block ? buf.readBlockPos() : null, block ? -1 : buf.readVarInt()));
        }
        return new StorageTransferS2CPacket(highlights, origin, List.copyOf(samples));
    }

    @Override
    public Type<StorageTransferS2CPacket> type() {
        return TYPE;
    }
}
