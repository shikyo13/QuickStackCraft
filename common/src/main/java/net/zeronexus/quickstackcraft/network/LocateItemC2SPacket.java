package net.zeronexus.quickstackcraft.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record LocateItemC2SPacket(net.minecraft.resources.ResourceLocation item) implements CustomPacketPayload {

    public static final Type<LocateItemC2SPacket> TYPE =
            new Type<>(ModNetworking.id("locate_item"));

    public static final StreamCodec<FriendlyByteBuf, LocateItemC2SPacket> CODEC =
            StreamCodec.of(
                    (buffer, value) -> buffer.writeResourceLocation(value.item()),
                    buffer -> new LocateItemC2SPacket(buffer.readResourceLocation()));

    @Override
    public Type<LocateItemC2SPacket> type() {
        return TYPE;
    }
}
