package net.zeronexus.quickstackcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.zeronexus.quickstackcraft.logic.TransferSample;
import net.zeronexus.quickstackcraft.network.ContainerHighlightS2CPacket;
import net.zeronexus.quickstackcraft.network.StorageTransferS2CPacket;

final class TransferAnimation {
    static final int TRAVEL_MS = 620;
    private static final int STAGGER_MS = 48;
    private static final Trail[] trails = new Trail[TransferSample.LIMIT];
    private static int count;
    private static long start;
    private static boolean restocking;
    private static Vec3 origin;

    private record Trail(ItemStack icon, Vec3 block, int entityId) {}

    private TransferAnimation() {}

    static void clear() {
        while (count > 0) trails[--count] = null;
        origin = null;
    }

    static void start(StorageTransferS2CPacket packet) {
        if (!ClientPreferences.transferAnimations()) return;
        restocking = packet.highlights().kind() == ContainerHighlightS2CPacket.HighlightKind.SOURCE;
        origin = center(packet.origin());
        for (var sample : packet.samples()) {
            if (count == trails.length) break;
            var item = BuiltInRegistries.ITEM.getOptional(sample.item()).orElse(null);
            if (item != null) {
                trails[count++] = new Trail(new ItemStack(item), center(sample.block()), sample.entityId());
            }
        }
        start = Util.getMillis();
    }

    private static Vec3 center(BlockPos pos) {
        return pos == null ? null : Vec3.atCenterOf(pos).add(0, 0.18, 0);
    }

    static boolean active() {
        if (count > 0 && Util.getMillis() - start >= TRAVEL_MS + (count - 1) * STAGGER_MS) clear();
        return count > 0;
    }

    static double ease(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    static void render(PoseStack pose, MultiBufferSource buffers, Vec3 eye) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var camera = mc.gameRenderer.getMainCamera();
        var side = camera.getLeftVector();
        Vec3 anchor = origin;
        if (anchor == null) {
            if (mc.options.getCameraType().isFirstPerson()) {
                var forward = camera.getLookVector();
                var up = camera.getUpVector();
                anchor = eye.add(forward.x() * 0.85 - up.x() * 0.28,
                        forward.y() * 0.85 - up.y() * 0.28, forward.z() * 0.85 - up.z() * 0.28);
            } else {
                anchor = mc.player.getBoundingBox().getCenter();
            }
        }

        long elapsed = Util.getMillis() - start;
        for (int i = 0; i < count; ++i) {
            double t = (elapsed - i * STAGGER_MS) / (double) TRAVEL_MS;
            if (t <= 0 || t >= 1) continue;
            Trail trail = trails[i];
            Vec3 storage = trail.block;
            if (storage == null) {
                var entity = mc.level.getEntity(trail.entityId);
                if (entity == null) continue;
                storage = entity.getBoundingBox().getCenter();
            }
            double f = ease(restocking ? 1 - t : t);
            double arc = 4 * f * (1 - f);
            double offset = arc * ((i + 1) % 3 - 1) * 0.2;
            double height = Math.min(1.15, 0.24 + 0.085 * anchor.distanceTo(storage));
            float scale = (float) (0.34 * Math.min(1, arc * 2.4));
            pose.pushPose();
            pose.translate(anchor.x - eye.x + f * (storage.x - anchor.x) + side.x() * offset,
                    anchor.y - eye.y + f * (storage.y - anchor.y) + arc * height,
                    anchor.z - eye.z + f * (storage.z - anchor.z) + side.z() * offset);
            pose.mulPose(camera.rotation());
            pose.mulPose(Axis.ZP.rotationDegrees((float) (18 * (0.5 - f))));
            pose.scale(scale, scale, scale);
            mc.getItemRenderer().renderStatic(trail.icon, ItemDisplayContext.FIXED,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, i);
            pose.popPose();
        }
    }
}
