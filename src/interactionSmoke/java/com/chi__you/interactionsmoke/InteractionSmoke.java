package com.chi__you.interactionsmoke;

import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** No dependency on journal or standalone classes: verifies the actual selected mod set. */
@Mod(value="cuisinejournal_interactionsmoke",dist=Dist.DEDICATED_SERVER)
public final class InteractionSmoke {
    private int ticks;
    private int stage;
    private Set<ResourceLocation> initial;
    private CompletableFuture<Void> reload;
    private final List<String> checks=new ArrayList<>();
    public InteractionSmoke(){NeoForge.EVENT_BUS.addListener(this::tick);}
    private void tick(ServerTickEvent.Post event){
        if(++ticks<30)return;
        var server=event.getServer();
        try {
            if(stage==0){
                boolean dual=System.getProperty("cuisinejournal.interactionSmokeMode").equals("dual");
                check(ModList.get().isLoaded("cuisinejournal")==dual,"journal presence matches requested install mode");
                check(!ModList.get().isLoaded("puffish_skills"),"both interaction artifacts load without Puffish Skills");
                check(ModList.get().isLoaded("food_interaction_recipes"),"independent artifact is actually loaded");
                Class<?> standalone=Class.forName("com.chi__you.foodinteractionsstandalone.FoodInteractionRecipes");
                check(registered(standalone),"standalone owns generation registration");
                if(dual){
                    Class<?> embedded=Class.forName("com.chi__you.foodinteractions.FoodInteractionRecipes");
                    check(!registered(embedded),"embedded generator stands down in a dual install");
                    check(embedded!=standalone,"two artifacts retain disjoint runtime class identities");
                }
                initial=generated(server);
                check(!initial.isEmpty(),"native block-interaction display recipes generated without Lychee");
                check(initial.stream().allMatch(id->server.getRecipeManager().byKey(id).orElseThrow().value().getType()!=net.minecraft.world.item.crafting.RecipeType.CRAFTING),
                        "display recipes never enter the crafting table recipe type");
                reload=server.reloadResources(server.getPackRepository().getSelectedIds());stage=1;return;
            }
            if(stage==1){
                if(!reload.isDone()){if(ticks>1200)throw new AssertionError("Reload timeout");return;}
                reload.join();
                check(initial.equals(generated(server)),"reload preserves exact generated identities without accumulating duplicates");
                check(Files.readString(Path.of("config/food-interaction-recipes-audit.tsv")).contains("\tgenerated\t"),"real generator audit records successful recipe codec output");
                finish(server,null);stage=2;
            }
        }catch(Throwable failure){finish(server,failure);stage=2;}
    }
    private boolean registered(Class<?> type)throws Exception {var field=type.getDeclaredField("registered");field.setAccessible(true);return field.getBoolean(null);}
    private Set<ResourceLocation> generated(MinecraftServer server){
        return server.getRecipeManager().getRecipes().stream().map(holder->holder.id())
                .filter(id->id.getNamespace().equals("food_interaction_recipes"))
                .collect(java.util.stream.Collectors.toSet());
    }
    private void finish(MinecraftServer server,Throwable failure){
        if(failure!=null)org.slf4j.LoggerFactory.getLogger("Interaction smoke").error("Interaction artifact check failed",failure);
        try {
            var output=Path.of(System.getProperty("cuisinejournal.interactionSmokeOutput"));Files.createDirectories(output.getParent());
            Files.writeString(output,new GsonBuilder().setPrettyPrinting().create().toJson(java.util.Map.of(
                    "success",failure==null,"checks",checks,"generated",initial==null?List.of():initial.stream().map(Object::toString).sorted().toList(),
                    "failure",failure==null?"":failure.toString(),"scope","Real mod loading, ownership, Lychee codec and reload; client viewer not covered")));
        }catch(Exception error){throw new IllegalStateException(error);}
        server.halt(false);
    }
    private void check(boolean condition,String label){if(!condition)throw new AssertionError(label);checks.add(label);}
}
