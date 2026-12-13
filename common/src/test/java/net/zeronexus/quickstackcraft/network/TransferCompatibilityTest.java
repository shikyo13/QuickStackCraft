package net.zeronexus.quickstackcraft.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TransferCompatibilityTest {
    @Test
    void originalRequestsStillDecodeWithoutTheOptionalFlag() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeEnum(InventoryActionC2SPacket.Action.RESTOCK);
            buffer.writeLong(9L);
            var action = InventoryActionC2SPacket.CODEC.decode(buffer);
            assertFalse(action.supportsTrails());
            assertEquals(9L, action.externalProtection());
            buffer.writeVarInt(3);
            buffer.writeVarInt(16);
            buffer.writeVarInt(7);
            buffer.writeLong(13L);
            var slot = QuickStackSlotC2SPacket.CODEC.decode(buffer);
            assertFalse(slot.supportsTrails());
            assertEquals(7, slot.inventorySlot());
            buffer.writeEnum(OpenContainerTransferC2SPacket.TransferKind.MATCHING_ITEMS);
            buffer.writeVarInt(6);
            assertFalse(OpenContainerTransferC2SPacket.CODEC.decode(buffer).supportsTrails());
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }

    @Test
    void eachNewRequestAdvertisesTheTransferRenderer() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var action = new InventoryActionC2SPacket(InventoryActionC2SPacket.Action.QUICK_STACK, 5L);
            InventoryActionC2SPacket.CODEC.encode(buffer, action);
            assertEquals(action, InventoryActionC2SPacket.CODEC.decode(buffer));
            var slot = new QuickStackSlotC2SPacket(1, 2, 3, 8L);
            QuickStackSlotC2SPacket.CODEC.encode(buffer, slot);
            assertEquals(slot, QuickStackSlotC2SPacket.CODEC.decode(buffer));
            var open = new OpenContainerTransferC2SPacket(OpenContainerTransferC2SPacket.TransferKind.ALL_ITEMS, 4);
            OpenContainerTransferC2SPacket.CODEC.encode(buffer, open);
            assertEquals(open, OpenContainerTransferC2SPacket.CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }
}
