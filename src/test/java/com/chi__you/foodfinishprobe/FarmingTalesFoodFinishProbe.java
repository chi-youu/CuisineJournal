package com.chi__you.foodfinishprobe;

import com.chi__you.cuisinejournal.food.CuisineEffectAdapters;
import com.chi__you.cuisinejournal.food.CuisineFoodConfig;
import com.chi__you.cuisinejournal.food.CuisineFoodRuntime;
import com.chi__you.cuisinejournal.food.CuisineFoodState;
import com.chi__you.cuisinejournal.food.FoodUseContext;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import java.util.UUID;

/** Isolated dedicated-server probe. Package only in the test mod, alongside the host's prepared-food mixins. */
@Mod(FarmingTalesFoodFinishProbe.ID)
public final class FarmingTalesFoodFinishProbe {
    static final String ID = "foodfinishprobe";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final RegistryObject<ProbeItem> MEAL = ITEMS.register("meal", ProbeItem::new);

    public FarmingTalesFoodFinishProbe() {
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.addListener(this::verify);
    }

    private void verify(ServerStartedEvent event) {
        var server = event.getServer();
        var level = server.overworld();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FinishAllowed"));
        String previous = CuisineFoodConfig.FOOD_SYSTEM.get();
        try {
            for (String mode : new String[]{"vanilla", "valheim"}) {
                CuisineFoodConfig.FOOD_SYSTEM.set(mode);
                check(CuisineFoodRuntime.active() == mode.equals("valheim"), "food mode " + mode);
                allowed(level, player);
            }
            var denied = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FinishDenied"));
            denied.getPersistentData().putString(CuisineFoodState.ROOT, "unsupported");
            var meal = serving();
            int before = MEAL.get().calls;
            check(meal.finishUsingItem(level, denied) == meal && meal.getCount() == 2, "denied stack changed");
            check(MEAL.get().calls == before, "denied meal ran the host");
            clean(denied);

            var broken = serving();
            broken.getOrCreateTag().putBoolean("throw", true);
            try {
                broken.finishUsingItem(level, player);
                throw new AssertionError("host exception swallowed");
            } catch (IllegalStateException expected) {
                if (!"probe failure".equals(expected.getMessage())) throw expected;
            }
            check(MEAL.get().calls == before + 1, "host exception retried");
            clean(player);
            allowed(level, player);
            System.out.println("FOOD_FINISH_PROBE PASS: vanilla, valheim, denial, exception, next bite");
        } finally {
            CuisineFoodConfig.FOOD_SYSTEM.set(previous);
            server.halt(false);
        }
    }

    private static ItemStack serving() {
        var stack = new ItemStack(MEAL.get(), 2);
        stack.getOrCreateTag().putInt("FarmingTalesArtisanDurationBonus", 50);
        return stack;
    }

    private static void allowed(Level level, ServerPlayer player) {
        var stack = serving();
        int before = MEAL.get().calls;
        var result = stack.finishUsingItem(level, player);
        check(MEAL.get().calls == before + 1 && stack.getCount() == 1, "one serving per finish");
        check(result == MEAL.get().container && result.is(Items.BOWL) && result.getCount() == 1, "host container");
        clean(player);
    }

    private static int hostEffectDuration(LivingEntity consumer) {
        try {
            var method = Class.forName("com.farmingtales.skills.nutrition.PreparedFoodEffects")
                    .getMethod("forConsumer", LivingEntity.class, MobEffectInstance.class);
            var effect = new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100);
            return ((MobEffectInstance) method.invoke(null, consumer, effect)).getDuration();
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("skills bridge 1.0.3 missing or incompatible", failure);
        }
    }

    private static void clean(ServerPlayer player) {
        check(!FoodUseContext.active() && !CuisineEffectAdapters.nativeFoodUse(player), "CJ scope leaked");
        check(hostEffectDuration(player) == 100, "farm scope leaked");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static final class ProbeItem extends Item {
        int calls;
        ItemStack container;
        ProbeItem() { super(new Item.Properties().food(Foods.APPLE)); }
        @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity consumer) {
            calls++;
            check(FoodUseContext.current().is(this) && CuisineEffectAdapters.nativeFoodUse(consumer), "CJ scope absent");
            check(hostEffectDuration(consumer) == 150, "missing farm effect bonus");
            if (stack.getOrCreateTag().getBoolean("throw")) throw new IllegalStateException("probe failure");
            stack.shrink(1);
            container = new ItemStack(Items.BOWL);
            return container;
        }
    }
}
