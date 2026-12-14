package net.zeronexus.quickstackcraft.client;

import net.minecraft.network.chat.Component;

/** The active container screen owns its feedback, so closing the menu clears it. */
public interface ContainerFeedback {
    void quickstackcraft$showContainerResult(Component message, boolean source);
}
