package com.chi__you.cuisinejournal.portsmoke;

import com.chi__you.cuisinejournal.client.ClientJournalState;
import com.chi__you.cuisinejournal.client.hud.VanillaNutritionHud;
import com.chi__you.cuisinejournal.client.journal.ClientSkillState;
import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.recipe.CulinaryRegistries;
import com.chi__you.cuisinejournal.skills.SkillEngine;
import com.chi__you.cuisinejournal.client.journal.JournalScreen;
import com.chi__you.cuisinejournal.food.CuisineFoodClientState;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Integrated new-world handshake, real journal request and both HUD modes; test-only source set. */
public final class ClientWorldSmoke {
    private int stage,frames;
    private int hostEntries;
    private final long started=System.nanoTime();
    private CompletableFuture<Void> mutation;
    private final List<String> checks=new ArrayList<>();
    private final List<Map<String,Object>> captures=new ArrayList<>();
    private final Path output=Path.of(System.getProperty("cuisinejournal.portSmokeOutput"));
    ClientWorldSmoke(){NeoForge.EVENT_BUS.addListener(this::rendered);}
    private void rendered(RenderFrameEvent.Post event){
        var client=Minecraft.getInstance();
        if(stage==99)return;
        try {
            if((System.nanoTime()-started)/1_000_000_000L>240)throw new AssertionError("Client world smoke timed out at stage "+stage);
            if(client.getOverlay()!=null)return;
            if(stage==0){
                stage=1;frames=0;
                client.setScreen(new TitleScreen());
                client.options.guiScale().set(2);client.resizeDisplay();
                client.options.renderDistance().set(3);client.options.simulationDistance().set(3);
                var settings=new LevelSettings("Cuisine Journal verification",GameType.SURVIVAL,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
                String folder="port-client-new-world-"+System.currentTimeMillis();
                client.createWorldOpenFlows().createFreshLevel(folder,settings,new WorldOptions(123456L,false,false),WorldPresets::createNormalWorldDimensions,client.screen);
                return;
            }
            if(client.level==null||client.player==null||client.getSingleplayerServer()==null)return;
            if(++frames<60)return;
            if(stage==1){
                if(ClientJournalState.rules()==null||CuisineFoodClientState.snapshot()==null||!ClientSkillState.current().authoritative())return;
                check(client.getConnection()!=null,"integrated player connected with native NeoForge payload handshake");
                check(!CuisineFoodClientState.active(),"fresh world receives default Vanilla mode through server snapshot");
                check(!ClientSkillState.current().valheimMode(),"server skill snapshot agrees with the initial Vanilla food mode");
                if(net.neoforged.fml.ModList.get().isLoaded("twilight_spark_delight"))
                    probeTwilightFallback(client);
                client.setScreen(new JournalScreen());stage=2;frames=0;return;
            }
            if(stage==2){
                if(!ClientJournalState.isCatalogueComplete()||!ClientJournalState.directoryReady())return;
                check(ClientJournalState.dishCount()>0,"real journal request receives complete catalogue and directory");
                capture(client,"journal-1280");
                client.getWindow().setWindowed(960,720);stage=3;frames=0;return;
            }
            if(stage==3){
                capture(client,"journal-960");
                client.setScreen(null);
                mutation=client.getSingleplayerServer().submit(()->{
                    var player=client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID());
                    var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
                    var registry=CulinaryRegistries.current();
                    for(var dish:registry.targets()) profile.meal(dish).discover(1);
                    if(SkillEngine.upgrade(profile,ConfigManager.server(),false,registry.size(),"appetite",0,true)<0)
                        throw new AssertionError("could not buy appetite in the test world's Vanilla skill ledger");
                    com.chi__you.cuisinejournal.skills.SkillsIntegration.sync(player);
                    player.getFoodData().setFoodLevel(24);player.getFoodData().setSaturation(24);
                });
                stage=4;frames=0;return;
            }
            if(stage==4){
                if(!mutation.isDone())return;mutation.join();
                if(client.player.getFoodData().getFoodLevel()<=20)return;
                check(VanillaNutritionHud.replacesTwilightOverlay(),"native hunger overflow activates journal replacement in actual survival HUD");
                hostEntries=TwilightHudProbe.originalEntries;stage=40;frames=0;return;
            }
            if(stage==40){
                check(VanillaNutritionHud.replacesTwilightOverlay(),"survival overflow stays active for the host cancellation observation");
                if(net.neoforged.fml.ModList.get().isLoaded("twilight_spark_delight"))
                    check(TwilightHudProbe.originalEntries==hostEntries,"Twilight original HUD is suppressed for sixty real overflow render frames");
                capture(client,"vanilla-overflow-960");
                mutation=client.getSingleplayerServer().submit(()->{
                    com.chi__you.cuisinejournal.CuisineJournalServer.setFoodSystem("valheim");
                });
                stage=5;frames=0;return;
            }
            if(stage==5){
                if(!mutation.isDone())return;mutation.join();
                if(!CuisineFoodClientState.active()||!ClientSkillState.current().valheimMode())return;
                mutation=client.getSingleplayerServer().submit(()->{
                    var player=client.getSingleplayerServer().getPlayerList().getPlayer(client.player.getUUID());
                    com.chi__you.cuisinejournal.food.CuisineFoodService.state(player).clear();
                    if(!com.chi__you.cuisinejournal.food.CuisineFoodService.consume(player,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COOKED_BEEF)))
                        throw new AssertionError("Server could not insert a real Valheim food");
                    com.chi__you.cuisinejournal.food.CuisineFoodSync.send(player);
                });
                stage=6;frames=0;return;
            }
            if(stage==6){
                if(!mutation.isDone())return;mutation.join();
                if(!CuisineFoodClientState.active()||CuisineFoodClientState.snapshot().foods().isEmpty())return;
                check(!VanillaNutritionHud.replacesTwilightOverlay(),"Valheim snapshot disables the Vanilla overflow replacement");
                check(!CuisineFoodClientState.snapshot().foods().isEmpty(),"real server food insertion reaches the client slot HUD");
                capture(client,"valheim-hud-960");
                client.getWindow().setWindowed(1600,900);stage=7;frames=0;return;
            }
            if(stage==7){
                capture(client,"valheim-hud-1600");
                mutation=client.getSingleplayerServer().submit(()->com.chi__you.cuisinejournal.CuisineJournalServer.setFoodSystem("vanilla"));
                stage=8;frames=0;return;
            }
            if(stage==8){
                if(!mutation.isDone())return;mutation.join();finish(client,null);
            }
        }catch(Throwable failure){finish(client,failure);}
    }
    private void probeTwilightFallback(Minecraft client)throws Exception {
        var render=Class.forName("xy177.twilightsparksdelight.client.TSDExtraFoodHud")
                .getMethod("render",net.minecraft.client.gui.GuiGraphics.class);
        int before=TwilightHudProbe.originalEntries;
        boolean hidden=client.options.hideGui;
        try {
            client.options.hideGui=true;
            check(!VanillaNutritionHud.replacesTwilightOverlay(),"hidden GUI disables journal replacement");
            render.invoke(null,new Object[]{null});
            check(TwilightHudProbe.originalEntries==before+1,"Twilight original HUD remains callable when replacement is inactive");
        } finally {client.options.hideGui=hidden;}
        before=TwilightHudProbe.originalEntries;
        render.invoke(null,new Object[]{null});
        check(TwilightHudProbe.originalEntries==before,"actual transformed Twilight HUD cancels before its original body in Vanilla survival");
    }
    private void capture(Minecraft client,String name)throws Exception {
        Files.createDirectories(output);
        try(var screenshot=Screenshot.takeScreenshot(client.getMainRenderTarget())){
            int differing=0,first=screenshot.getPixelRGBA(0,0);
            for(int y=0;y<screenshot.getHeight();y+=11)for(int x=0;x<screenshot.getWidth();x+=11)if(screenshot.getPixelRGBA(x,y)!=first)differing++;
            if(differing<100)throw new AssertionError("Blank client render: "+name);
            screenshot.writeToFile(output.resolve(name+".png"));
            captures.add(Map.of("name",name,"width",screenshot.getWidth(),"height",screenshot.getHeight(),"nonUniformSamples",differing));
        }
    }
    private void check(boolean condition,String label){if(!condition)throw new AssertionError(label);checks.add(label);}
    private void finish(Minecraft client,Throwable failure){
        stage=99;
        if(failure!=null)com.chi__you.cuisinejournal.CuisineJournalLog.LOGGER.error("Client world smoke failed",failure);
        try {
            Files.createDirectories(output);Files.writeString(output.resolve("result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                    "success",failure==null,"checks",checks,"captures",captures,"failure",failure==null?"":failure.toString(),
                    "scope","Integrated new world, real payloads, journal and two HUD modes; external multiplayer and detailed viewer interactions not covered")));
        }catch(Exception error){throw new IllegalStateException(error);}
        client.stop();
    }
}
