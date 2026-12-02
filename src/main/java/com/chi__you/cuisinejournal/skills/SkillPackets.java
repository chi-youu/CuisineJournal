package com.chi__you.cuisinejournal.skills;

import com.chi__you.cuisinejournal.network.CuisineJournalPacket;
import com.chi__you.cuisinejournal.network.PacketSafety;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public final class SkillPackets {
    private static final int MAX_ENTRIES = 128;

    private SkillPackets() {}

    public record Nutrition(int food, float saturation) implements CuisineJournalPacket {
        public static final ResourceLocation ID = ResourceLocation.parse("cuisinejournal:skill_nutrition");
        public ResourceLocation id() { return ID; }
        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(food);
            buffer.writeFloat(saturation);
        }
        public static Nutrition read(FriendlyByteBuf buffer) {
            return new Nutrition(buffer.readVarInt(), buffer.readFloat());
        }
    }

    /** Complete authoritative page data plus values used by HUDs and tooltips. */
    public record SyncState(boolean skillsEnabled, boolean levelPassiveEnabled, boolean experimentalEnabled,
                            boolean valheimMode, int totalPoints, int spentPoints,
                            int upgradeXpCap, int downgradeXpCost, int resetXpCost,
                            int levelCap, double speedPerLevel, double perfectPerLevel,
                            List<SkillEngine.Entry> entries, double cookingSpeed, double perfect, double eat,
                            float shield, int ordinarySlots, int temporarySlots, int hungerCap, int saturationCap)
            implements CuisineJournalPacket {
        public static final ResourceLocation ID = ResourceLocation.parse("cuisinejournal:skills_state");

        public SyncState {
            entries = List.copyOf(entries);
            if (entries.size() > MAX_ENTRIES) throw new IllegalArgumentException("Too many skill entries");
        }

        public ResourceLocation id() { return ID; }

        public void write(FriendlyByteBuf buffer) {
            buffer.writeBoolean(skillsEnabled);
            buffer.writeBoolean(levelPassiveEnabled);
            buffer.writeBoolean(experimentalEnabled);
            buffer.writeBoolean(valheimMode);
            buffer.writeVarInt(totalPoints);
            buffer.writeVarInt(spentPoints);
            buffer.writeVarInt(upgradeXpCap);
            buffer.writeVarInt(downgradeXpCost);
            buffer.writeVarInt(resetXpCost);
            buffer.writeVarInt(levelCap);
            buffer.writeDouble(speedPerLevel);
            buffer.writeDouble(perfectPerLevel);
            buffer.writeVarInt(PacketSafety.size(entries.size(), MAX_ENTRIES));
            for (SkillEngine.Entry entry : entries) writeEntry(buffer, entry);
            buffer.writeDouble(cookingSpeed);
            buffer.writeDouble(perfect);
            buffer.writeDouble(eat);
            buffer.writeFloat(shield);
            buffer.writeVarInt(ordinarySlots);
            buffer.writeVarInt(temporarySlots);
            buffer.writeVarInt(hungerCap);
            buffer.writeVarInt(saturationCap);
        }

        public static SyncState read(FriendlyByteBuf buffer) {
            boolean skillsEnabled = buffer.readBoolean();
            boolean levelPassiveEnabled = buffer.readBoolean();
            boolean experimentalEnabled = buffer.readBoolean();
            boolean valheimMode = buffer.readBoolean();
            int totalPoints = buffer.readVarInt();
            int spentPoints = buffer.readVarInt();
            int upgradeXpCap = buffer.readVarInt();
            int downgradeXpCost = buffer.readVarInt();
            int resetXpCost = buffer.readVarInt();
            int levelCap = buffer.readVarInt();
            double speedPerLevel = buffer.readDouble();
            double perfectPerLevel = buffer.readDouble();
            int count = PacketSafety.count(buffer, MAX_ENTRIES);
            List<SkillEngine.Entry> entries = new ArrayList<>(count);
            for (int index = 0; index < count; index++) entries.add(readEntry(buffer));
            return new SyncState(skillsEnabled, levelPassiveEnabled, experimentalEnabled, valheimMode,
                    totalPoints, spentPoints, upgradeXpCap, downgradeXpCost, resetXpCost,
                    levelCap, speedPerLevel, perfectPerLevel, entries,
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readFloat(),
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt());
        }
    }

    public record Upgrade(String skillId) implements CuisineJournalPacket {
        public static final ResourceLocation ID = ResourceLocation.parse("cuisinejournal:skill_upgrade");
        public Upgrade {
            if (skillId == null || skillId.isBlank() || skillId.length() > 64)
                throw new IllegalArgumentException("Invalid skill ID");
        }
        public ResourceLocation id() { return ID; }
        public void write(FriendlyByteBuf buffer) { buffer.writeUtf(skillId, 64); }
        public static Upgrade read(FriendlyByteBuf buffer) { return new Upgrade(buffer.readUtf(64)); }
    }

    public record Downgrade(String skillId) implements CuisineJournalPacket {
        public static final ResourceLocation ID = ResourceLocation.parse("cuisinejournal:skill_downgrade");
        public Downgrade {
            if (skillId == null || skillId.isBlank() || skillId.length() > 64)
                throw new IllegalArgumentException("Invalid skill ID");
        }
        public ResourceLocation id() { return ID; }
        public void write(FriendlyByteBuf buffer) { buffer.writeUtf(skillId, 64); }
        public static Downgrade read(FriendlyByteBuf buffer) { return new Downgrade(buffer.readUtf(64)); }
    }

    public record Reset() implements CuisineJournalPacket {
        public static final ResourceLocation ID = ResourceLocation.parse("cuisinejournal:skill_reset");
        public ResourceLocation id() { return ID; }
        public void write(FriendlyByteBuf buffer) {}
        public static Reset read(FriendlyByteBuf buffer) { return new Reset(); }
    }

    private static void writeEntry(FriendlyByteBuf buffer, SkillEngine.Entry entry) {
        buffer.writeUtf(entry.id(), 64);
        buffer.writeEnum(entry.group());
        buffer.writeUtf(entry.iconItemId(), 256);
        buffer.writeVarInt(entry.level());
        buffer.writeVarInt(entry.maxLevel());
        buffer.writeDouble(entry.valuePerLevel());
        buffer.writeEnum(entry.format());
        buffer.writeVarInt(entry.nextCost());
        buffer.writeVarInt(entry.refundPoints());
        buffer.writeVarInt(entry.requiredCookingLevel());
        buffer.writeBoolean(entry.requiresStars());
    }

    private static SkillEngine.Entry readEntry(FriendlyByteBuf buffer) {
        return new SkillEngine.Entry(buffer.readUtf(64), buffer.readEnum(SkillEngine.Group.class),
                buffer.readUtf(256), buffer.readVarInt(), buffer.readVarInt(), buffer.readDouble(),
                buffer.readEnum(SkillEngine.ValueFormat.class), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readBoolean());
    }
}
