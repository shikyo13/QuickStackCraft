package net.zeronexus.quickstackcraft.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.zeronexus.quickstackcraft.client.QuickStackConfigScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.zeronexus.quickstackcraft.client.ContainerFeedback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class ContainerFeedbackMixin {
    @Inject(method = "setOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void quickstackcraft$showResultInMenu(Component text, boolean animate, CallbackInfo ci) {
        if (text == null || !(text.getContents() instanceof TranslatableContents message)) return;
        String key = message.getKey();
        if (!key.startsWith("quickstackcraft.message.")) return;
        var screen = Minecraft.getInstance().screen;
        if (screen instanceof QuickStackConfigScreen || !(screen instanceof ContainerFeedback feedback)) return;

        String action = key.substring("quickstackcraft.message.".length());
        boolean source = action.startsWith("restock") || action.startsWith("craft_ready");
        if (!source && !action.startsWith("quick_stack") && !action.startsWith("dump")
                && !action.startsWith("craft_") && !action.startsWith("nothing_to_")
                && !action.equals("no_open_storage") && !action.equals("no_nearby_storage")
                && !action.equals("hover_inventory_stack") && !action.equals("cursor_occupied")
                && !action.equals("inventory_changed") && !action.equals("stack_locked")
                && !action.equals("hovered_stack_no_room")) return;
        feedback.quickstackcraft$showContainerResult(text, source);
        ci.cancel();
    }
}
