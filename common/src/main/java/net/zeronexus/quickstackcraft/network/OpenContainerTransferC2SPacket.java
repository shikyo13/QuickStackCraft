package net.zeronexus.quickstackcraft.network;

import net.minecraft.network.FriendlyByteBuf;

public record OpenContainerTransferC2SPacket(TransferKind kind, int containerId, boolean supportsTrails) implements PacketPayload {

    public OpenContainerTransferC2SPacket(TransferKind kind, int containerId) {
        this(kind, containerId, true);
    }

    public enum TransferKind {
        MATCHING_ITEMS,
        ALL_ITEMS
    }

    public static final Type<OpenContainerTransferC2SPacket> TYPE =
            new Type<>(ModNetworking.id("open_container_deposit"));

    public static final PacketCodec<FriendlyByteBuf, OpenContainerTransferC2SPacket> CODEC =
            PacketCodec.of(
                    (buffer, value) -> {
                        buffer.writeEnum(value.kind());
                        buffer.writeVarInt(value.containerId());
                        if (value.supportsTrails()) buffer.writeBoolean(true);
                    },
                    buffer -> new OpenContainerTransferC2SPacket(
                            buffer.readEnum(TransferKind.class), buffer.readVarInt(),
                            buffer.isReadable() && buffer.readBoolean()));

    @Override
    public Type<OpenContainerTransferC2SPacket> type() {
        return TYPE;
    }
}
