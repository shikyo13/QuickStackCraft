package net.zeronexus.quickstackcraft.network;

import net.minecraft.network.FriendlyByteBuf;

public record LocateItemC2SPacket(net.minecraft.resources.ResourceLocation item) implements PacketPayload {

    public static final Type<LocateItemC2SPacket> TYPE =
            new Type<>(ModNetworking.id("locate_item"));

    public static final PacketCodec<FriendlyByteBuf, LocateItemC2SPacket> CODEC =
            PacketCodec.of(
                    (buffer, value) -> buffer.writeResourceLocation(value.item()),
                    buffer -> new LocateItemC2SPacket(buffer.readResourceLocation()));

    @Override
    public Type<LocateItemC2SPacket> type() {
        return TYPE;
    }
}
