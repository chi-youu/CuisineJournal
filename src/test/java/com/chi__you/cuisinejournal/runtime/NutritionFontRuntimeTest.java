package com.chi__you.cuisinejournal.runtime;

import com.chi__you.cuisinejournal.client.tooltip.NutritionTooltip;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphProvider;
import net.minecraft.client.gui.font.FontSet;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Uses native glyph lookup without textures or a game window; references simulate a conflicting font pack. */
public final class NutritionFontRuntimeTest {
    @org.junit.jupiter.api.BeforeAll static void bootstrap(){net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();}

    @Test void hudGatePreservesNativeDecisionsWhenEnabled() throws Exception {
        var type=com.chi__you.cuisinejournal.DetachedMixinFixture.load("com.chi__you.cuisinejournal.mixin.client.AppleSkinNutritionHudMixin");
        var constructor=type.getDeclaredConstructor();constructor.setAccessible(true);var hook=constructor.newInstance();
        var method=type.getDeclaredMethod("cuisinejournal$nutrition",org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable.class);
        method.setAccessible(true);
        var config=com.chi__you.cuisinejournal.config.ConfigManager.server();var previous=config.nutritionDisplay.enabled;
        try {
            for(boolean enabled:List.of(false,true)){
                config.nutritionDisplay.enabled=enabled;
                var result=new org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean>("shouldRenderOverlay",true,true);
                method.invoke(hook,result);
                assertEquals(!enabled,result.isCancelled());assertEquals(enabled,result.getReturnValue());
            }
        } finally {config.nutritionDisplay.enabled=previous;}
    }

    @Test void hudHookMatchesTheActualAppleSkinJarWhenProvided() throws Exception {
        String path=System.getenv("CUISINEJOURNAL_APPLESKIN_JAR");
        if(path==null){System.out.println("SKIPPED: actual AppleSkin jar (CUISINEJOURNAL_APPLESKIN_JAR unset)");return;}
        var hook=new org.objectweb.asm.tree.ClassNode();
        try(var input=getClass().getClassLoader().getResourceAsStream("com/chi__you/cuisinejournal/mixin/client/AppleSkinNutritionHudMixin.class")){
            new org.objectweb.asm.ClassReader(java.util.Objects.requireNonNull(input)).accept(hook,0);
        }
        try(var jar=new java.util.jar.JarFile(path)){
            List<String> targets=List.of("ExhaustionOverlay","HungerOverlay","SaturationOverlay","HealthOverlay");
            var annotation=java.util.stream.Stream.concat(hook.visibleAnnotations==null?java.util.stream.Stream.empty():hook.visibleAnnotations.stream(),
                    hook.invisibleAnnotations==null?java.util.stream.Stream.empty():hook.invisibleAnnotations.stream())
                    .filter(value->value.desc.endsWith("/Mixin;")).findFirst().orElseThrow();
            int key=annotation.values.indexOf("targets");
            assertEquals(targets.stream().map(name->"squeek.appleskin.client.HUDOverlayHandler$"+name).toList(),annotation.values.get(key+1));
            for(String name:targets){
                var entry=jar.getJarEntry("squeek/appleskin/client/HUDOverlayHandler$"+name+".class");assertNotNull(entry);
                var actual=new org.objectweb.asm.tree.ClassNode();
                try(var input=jar.getInputStream(entry)){new org.objectweb.asm.ClassReader(input).accept(actual,0);}
                assertNull(com.chi__you.cuisinejournal.compat.OptionalMixinContracts.incompatibility(hook,actual,ignored->null),name);
            }
        }
    }

    @Test void localIconsAndSpacingWinOverReferencedFontGlyphs() throws Exception {
        var loader=getClass().getClassLoader();
        try(var input=loader.getResourceAsStream("assets/cuisinejournal/font/nutrition.json")){
            assertNotNull(input);
            var providers=JsonParser.parseReader(new InputStreamReader(input,StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("providers");
            var collision=mock(GlyphProvider.class);var foreign=mock(GlyphInfo.class);when(foreign.getAdvance()).thenReturn(8F);
            for(int code=0xE100;code<=0xE102;code++)when(collision.getGlyph(code)).thenReturn(foreign);
            var bitmap=mock(GlyphProvider.class);var hunger=mock(GlyphInfo.class);var saturation=mock(GlyphInfo.class);
            when(hunger.getAdvance()).thenReturn(11F);when(saturation.getAdvance()).thenReturn(12F);
            when(bitmap.getGlyph(0xE100)).thenReturn(hunger);when(bitmap.getGlyph(0xE101)).thenReturn(saturation);
            var space=mock(GlyphProvider.class);var padding=mock(GlyphInfo.class);when(padding.getAdvance()).thenReturn(1F);
            when(space.getGlyph(0xE102)).thenReturn(padding);
            List<GlyphProvider> ordered=new ArrayList<>();
            for(var element:providers){
                var provider=element.getAsJsonObject();
                ordered.add(switch(provider.get("type").getAsString()){
                    case "bitmap" -> bitmap;case "space" -> space;case "reference" -> collision;
                    default -> throw new AssertionError("Unexpected font provider");
                });
            }
            var font=new FontSet(null,NutritionTooltip.FONT);
            var active=FontSet.class.getDeclaredField("activeProviders");active.setAccessible(true);active.set(font,List.copyOf(ordered));
            assertSame(hunger,font.getGlyphInfo(0xE100,false),"a referenced PUA glyph must not replace the food icon");
            assertSame(saturation,font.getGlyphInfo(0xE101,false),"a referenced PUA glyph must not replace the saturation icon");
            assertSame(padding,font.getGlyphInfo(0xE102,false),"font-pack glyphs must not turn padding into a symbol");
            assertSame(hunger,font.getGlyphInfo(0xE100,true));
        }
    }
}
