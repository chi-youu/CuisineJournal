package com.chi__you.cuisinejournal.client;

import com.chi__you.cuisinejournal.client.journal.JournalText;
import com.chi__you.cuisinejournal.network.Packets;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;
import java.util.Map;

/** Display-only advancement data, never registered or awarded to a player. */
public final class JournalNotification {
    private JournalNotification() {}

    public static AdvancementHolder advancement(Packets.Notify notify) {
        Component event = switch (notify.kind()) {
            case DISCOVERY -> Component.translatable("cuisinejournal.notify.discovery");
            case MASTERY_RANK -> Component.translatable("cuisinejournal.notify.mastery");
            case MASTERED -> Component.translatable("cuisinejournal.notify.mastered");
            case LEVEL_UP -> Component.translatable("cuisinejournal.notify.level_up", notify.amount());
            case CHALLENGE -> Component.translatable("cuisinejournal.notify.challenge");
            case MILESTONE -> Component.translatable("cuisinejournal.notify.milestone");
            case XP -> Component.translatable("cuisinejournal.notify.xp", notify.amount());
        };
        Component subject = subject(notify);
        ItemStack icon = notify.subject() == null ? ItemStack.EMPTY : JournalText.stackOf(notify.subject());
        if (icon.isEmpty()) icon = new ItemStack(Items.BOOK);
        // TASK avoids the challenge fanfare, so the existing sound switch remains authoritative.
        DisplayInfo display = new Display(icon, event, subject);
        return new AdvancementHolder(ResourceLocation.parse("cuisinejournal:notification/"
                + notify.kind().name().toLowerCase(Locale.ROOT)),
                new Advancement(java.util.Optional.empty(), java.util.Optional.of(display),
                        AdvancementRewards.EMPTY, Map.of(), AdvancementRequirements.EMPTY, false));
    }

    private static Component subject(Packets.Notify notify) {
        ResourceLocation id=notify.subject();
        if(id==null)return Component.translatable("cuisinejournal.name");
        String key=switch(notify.kind()){
            case MILESTONE -> "cuisinejournal.milestone."+id.getNamespace()+"."+id.getPath();
            case CHALLENGE -> id.getPath().startsWith("daily/")?"cuisinejournal.challenge.generated.daily.title"
                    :"cuisinejournal.challenge."+id.getNamespace()+"."+id.getPath()+".title";
            default -> null;
        };
        return key==null?JournalText.nameOf(id):Component.translatableWithFallback(key,id.getPath());
    }

    /** Only these ephemeral notifications replace the vanilla advancement announcement. */
    public static final class Display extends DisplayInfo {
        private final Component heading;

        private Display(ItemStack icon, Component heading, Component subject) {
            super(icon, subject, subject, java.util.Optional.empty(), AdvancementType.TASK, true, false, true);
            this.heading = heading;
        }

        public Component heading() { return heading; }
    }
}
