package com.chi__you.cuisinejournal.skills;

import com.chi__you.cuisinejournal.food.CuisineFoodRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import java.util.UUID;
import java.util.Map;
import java.util.HashMap;

/** Vanilla skill values are independent of the Valheim food timeline. */
public final class VanillaSkillNutrition {
    private static final net.minecraft.resources.ResourceLocation HEALTH = net.minecraft.resources.ResourceLocation.parse("cuisinejournal:vanilla_skill_health");
    private static final net.minecraft.resources.ResourceLocation HALF_HEALTH = net.minecraft.resources.ResourceLocation.parse("cuisinejournal:vanilla_skill_health_multiplier");
    private static final Map<UUID,SkillPackets.Nutrition> LAST = new HashMap<>();
    private VanillaSkillNutrition() {}
    public static int cap(double bonus) { return Math.max(20,Math.min(1024,20+(int)bonus)); }
    public static double recovery(double bonus) { return Math.max(0, 1 + bonus); }
    public static double value(Player player, String key) {
        if (player == null) return 0;
        if (player instanceof ServerPlayer server) {
            if (CuisineFoodRuntime.active()) return 0;
            String skillId = switch (key) {
                case "hunger_cap", "saturation_cap" -> "appetite";
                default -> key;
            };
            return CookingSkills.bonus(server, skillId);
        }
        var state = com.chi__you.cuisinejournal.food.ClientFoodRuleView.current().skills();
        if (state == null || com.chi__you.cuisinejournal.food.CuisineFoodClientState.active()) return 0;
        return switch (key) {
            case "hunger_cap" -> state.hungerCap() - 20;
            case "saturation_cap" -> state.saturationCap() - 20;
            default -> 0;
        };
    }
    public static int higherCap(int own,int other){return Math.max(own,other);}
    public static int ownHungerCap(Player player){return cap(value(player,"hunger_cap"));}
    public static int ownSaturationCap(Player player){return cap(value(player,"saturation_cap"));}
    public static int hungerCap(Player player){return higherCap(ownHungerCap(player),TwilightNutritionCompat.cap(player,false));}
    public static int saturationCap(Player player){return higherCap(ownSaturationCap(player),TwilightNutritionCompat.cap(player,true));}
    public static float recovery(Player player) { return (float) recovery(value(player, "saturation_regen")); }
    public static void sendIfChanged(ServerPlayer player) {
        var food=player.getFoodData();
        var current=new SkillPackets.Nutrition(food.getFoodLevel(),food.getSaturationLevel());
        if(!current.equals(LAST.put(player.getUUID(),current))) com.chi__you.cuisinejournal.network.Network.toPlayer(player,current);
    }
    public static void forget(ServerPlayer player){LAST.remove(player.getUUID());}
    public static void clear(){LAST.clear();}
    public static void reconcile(ServerPlayer player) {
        boolean vanilla = !CuisineFoodRuntime.active();
        var attribute = player.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) {
            modifier(attribute, HEALTH, vanilla ? CookingSkills.bonus(player, "health") : 0,
                    AttributeModifier.Operation.ADD_VALUE);
            attribute.removeModifier(HALF_HEALTH);
            if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        }
        if (vanilla) {
            var food = player.getFoodData();
            food.setFoodLevel(Math.max(0, Math.min(hungerCap(player), food.getFoodLevel())));
            food.setSaturation(Math.max(0, Math.min(saturationCap(player), food.getSaturationLevel())));
        }
        ((NutritionOwner) player.getFoodData()).cuisinejournal$owner(player);
    }
    private static void modifier(net.minecraft.world.entity.ai.attributes.AttributeInstance attribute,net.minecraft.resources.ResourceLocation id,double amount,AttributeModifier.Operation operation){
        var current=attribute.getModifier(id);
        if(current!=null&&Math.abs(current.amount()-amount)<1e-8)return;
        if(current!=null)attribute.removeModifier(id);
        if(amount!=0)attribute.addTransientModifier(new AttributeModifier(id,amount,operation));
    }
    public interface NutritionOwner { void cuisinejournal$owner(Player player); }
}
