package com.chi__you.cuisinejournal.food;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.InstantenousMobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import com.chi__you.cuisinejournal.mixin.food.FoodEffectDurationAccess;

public final class CuisineEffects {
    public static final int FROZEN_TICKS = 140;
    private static final ResourceLocation NOURISHMENT = ResourceLocation.parse("farmersdelight:nourishment");

    private CuisineEffects() {}
    public static void register(IEventBus bus) {
        boolean youkai = ModList.get().isLoaded("youkaishomecoming");
        CuisineEffectIds.configure(youkai);
        DeferredRegister<MobEffect> effects = DeferredRegister.create(Registries.MOB_EFFECT, "cuisinejournal");
        effects.register("ice_ice_ice", IceEffect::new);
        if (!youkai) {
            effects.register("mature", MatureEffect::new);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CuisineEffects::onDamage);
        }
        effects.register(bus);
    }

    public static final class IceEffect extends InstantenousMobEffect {
        public IceEffect() { super(MobEffectCategory.NEUTRAL, 0xA4E6F5); }
        @Override public boolean applyEffectTick(LivingEntity entity, int amplifier) { freeze(entity); return true; }
        @Override public void applyInstantenousEffect(Entity source, Entity indirect, LivingEntity entity,
                                                      int amplifier, double potency) { freeze(entity); }
        private static void freeze(LivingEntity entity) {
            if (entity instanceof Player && !entity.level().isClientSide) entity.setTicksFrozen(FROZEN_TICKS);
        }
    }

    public static final class MatureEffect extends MobEffect {
        public MatureEffect() { super(MobEffectCategory.BENEFICIAL, 0xFFFFFF); }
    }

    /** Matches Youkai 2.7.0's integer reduction and five-second nourishment cost per damage point. */
    public static int matureReduction(float damage, int amplifier, int nourishmentTicks) {
        return Math.min((int)(damage * 0.2F * (amplifier + 1)), nourishmentTicks / 100);
    }

    private static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || event.getNewDamage() <= 0) return;
        var source = event.getSource();
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_EFFECTS)
                || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_RESISTANCE)
                || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        var mature = BuiltInRegistries.MOB_EFFECT.getHolder(CuisineEffectIds.MATURE).orElse(null);
        var nourishment = BuiltInRegistries.MOB_EFFECT.getHolder(NOURISHMENT).orElse(null);
        if (mature == null || nourishment == null) return;
        var maturity = entity.getEffect(mature);
        var reserve = entity.getEffect(nourishment);
        if (maturity == null || reserve == null) return;
        int reduction = matureReduction(event.getNewDamage(), maturity.getAmplifier(), reserve.getDuration());
        if (reduction <= 0) return;
        // Keep the live instance so the food ledger observes a duration debit rather than a dispel.
        if (entity instanceof ServerPlayer player) CuisineFoodEffects.observe(player, CuisineFoodService.state(player));
        ((FoodEffectDurationAccess)(Object)reserve).cuisinejournal$duration(reserve.getDuration() - reduction * 100);
        ((net.minecraft.server.level.ServerLevel)entity.level()).getChunkSource().broadcastAndSend(entity,
                new ClientboundUpdateMobEffectPacket(entity.getId(), reserve, false));
        if (entity instanceof ServerPlayer player) CuisineFoodEffects.observe(player, CuisineFoodService.state(player));
        event.setNewDamage(event.getNewDamage() - reduction);
    }
}
