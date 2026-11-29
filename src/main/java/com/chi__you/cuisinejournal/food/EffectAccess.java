package com.chi__you.cuisinejournal.food;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** Registry-holder boundary for existing effect-object domain rules. */
public final class EffectAccess {
    private EffectAccess() {}

    public static Holder<MobEffect> holder(MobEffect effect) {
        return BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
    }
    public static Holder<MobEffect> holder(Holder<MobEffect> effect) { return effect; }
    public static ResourceLocation id(MobEffect effect) { return BuiltInRegistries.MOB_EFFECT.getKey(effect); }
    public static ResourceLocation id(Holder<MobEffect> effect) { return id(effect.value()); }
    public static MobEffectInstance get(LivingEntity entity, MobEffect effect) { return entity.getEffect(holder(effect)); }
    public static MobEffectInstance get(LivingEntity entity, Holder<MobEffect> effect) { return entity.getEffect(effect); }
    public static boolean has(LivingEntity entity, MobEffect effect) { return entity.hasEffect(holder(effect)); }
    public static boolean has(LivingEntity entity, Holder<MobEffect> effect) { return entity.hasEffect(effect); }
    public static boolean remove(LivingEntity entity, MobEffect effect) { return entity.removeEffect(holder(effect)); }
    public static boolean remove(LivingEntity entity, Holder<MobEffect> effect) { return entity.removeEffect(effect); }
}
