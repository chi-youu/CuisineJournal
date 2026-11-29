package com.chi__you.cuisinejournal.mixin.client;

import com.chi__you.cuisinejournal.client.JournalNotification;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** Keeps vanilla rendering and timing while giving journal events their own heading. */
@Mixin(AdvancementToast.class)
public abstract class JournalAdvancementToastMixin {
    @Shadow @Final private AdvancementHolder advancement;

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/advancements/AdvancementType;getDisplayName()Lnet/minecraft/network/chat/Component;"))
    private Component cuisinejournal$heading(AdvancementType frame) {
        return advancement.value().display().orElse(null) instanceof JournalNotification.Display display
                ? display.heading() : frame.getDisplayName();
    }
}
