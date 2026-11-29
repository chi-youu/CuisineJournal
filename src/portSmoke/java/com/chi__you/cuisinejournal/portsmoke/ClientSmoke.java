package com.chi__you.cuisinejournal.portsmoke;

import com.chi__you.cuisinejournal.client.journal.ClientSettingsScreen;
import com.chi__you.cuisinejournal.client.journal.JournalScreen;
import com.chi__you.cuisinejournal.network.Network;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Offline rendering fixtures only; this is not a gameplay or network test. */
@Mod(value = "cuisinejournal_portsmoke", dist = Dist.CLIENT)
public final class ClientSmoke {
    private int stage;
    private int frames;
    private final ArrayList<Map<String, Object>> captures = new ArrayList<>();
    private final Path output = Path.of(System.getProperty("cuisinejournal.portSmokeOutput"));

    public ClientSmoke() {
        if(Boolean.getBoolean("cuisinejournal.worldSmoke")){new ClientWorldSmoke();return;}
        NeoForge.EVENT_BUS.addListener(this::rendered);
    }

    private void rendered(RenderFrameEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (client.getOverlay() != null || client.screen == null) return;
        if (stage == 0) {
            Network.useTransport(null);
            client.setScreen(new TitleScreen());
            stage = 1;
            frames = 0;
            return;
        }
        if (++frames < 60) return;
        frames = 0;
        try {
            String name = switch (stage) {
                case 1 -> "title";
                case 2 -> "journal";
                case 3 -> "settings";
                default -> throw new IllegalStateException("Invalid smoke stage");
            };
            Files.createDirectories(output);
            try (var screenshot = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
                int first = screenshot.getPixelRGBA(0, 0);
                int differing = 0;
                for (int y = 0; y < screenshot.getHeight(); y += 11)
                    for (int x = 0; x < screenshot.getWidth(); x += 11)
                        if (screenshot.getPixelRGBA(x, y) != first) differing++;
                if (differing < 100) throw new AssertionError("Blank rendered screen: " + name);
                screenshot.writeToFile(output.resolve(name + ".png"));
                var capture = new LinkedHashMap<String, Object>();
                capture.put("screen", client.screen.getClass().getName());
                capture.put("name", name);
                capture.put("width", screenshot.getWidth());
                capture.put("height", screenshot.getHeight());
                capture.put("nonUniformSamples", differing);
                captures.add(capture);
            }
            if (stage == 1) client.setScreen(new JournalScreen());
            else if (stage == 2) client.setScreen(new ClientSettingsScreen(client.screen));
            else {
                Files.writeString(output.resolve("result.json"), new GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                        "scope", "Offline screens, no player/world/network. Visual inspection still required.", "captures", captures)));
                client.stop();
            }
            stage++;
        } catch (Exception | AssertionError failure) {
            com.chi__you.cuisinejournal.CuisineJournalLog.LOGGER.error("Client rendering smoke failed", failure);
            client.stop();
            throw new IllegalStateException("Client rendering smoke failed", failure);
        }
    }
}
