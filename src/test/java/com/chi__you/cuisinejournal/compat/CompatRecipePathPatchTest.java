package com.chi__you.cuisinejournal.compat;

import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
import java.util.jar.JarFile;
import java.nio.file.*;

public final class CompatRecipePathPatchTest {
    private static int checks;
    public static void main(String[] args) throws Exception {
        youkaiTeaRecipes();
        var id = ResourceLocation.parse("culturaldelights:calamari_roll");
        var original = JsonParser.parseString("""
                {"type":"forge:conditional","recipes":[{"conditions":[{"type":"forge:tag_empty","tag":"test:kept"}],
                "recipe":{"ingredients":[{"tag":"forge:raw_fishes/squid/tentacles"},{"item":"farmersdelight:cooked_rice"}],
                "result":{"item":"culturaldelights:calamari_roll","count":2}}}]}
                """);
        var recipes = new HashMap<ResourceLocation,JsonElement>(); recipes.put(id,original);
        check(CompatRecipePathPatch.repair(recipes,false,key->false)==0 && recipes.get(id)==original,
                "compat mode leaves recipe untouched");
        check(CompatRecipePathPatch.repair(recipes,true,key->true)==0 && recipes.get(id)==original,
                "correct upstream path disables temporary override");
        check(CompatRecipePathPatch.repair(recipes,true,key->false)==1, "known broken recipe repaired");
        String fixed=recipes.get(id).toString();
        check(fixed.contains("kaleidoscope_cookery:cooked_rice")&&!fixed.contains("farmersdelight:cooked_rice"),
                "only old rice input replaced");
        check(fixed.contains("forge:raw_fishes/squid/tentacles")&&fixed.contains("test:kept")
                &&fixed.contains("\"count\":2"), "Delightful ingredient, wrapper conditions and count preserved");
        check(original.toString().contains("farmersdelight:cooked_rice"), "source json not mutated");
        check(CompatRecipePathPatch.repair(recipes,true,key->false)==0, "repeat repair is idempotent");
        var unknown=ResourceLocation.parse("test:calamari_roll"); recipes.put(unknown,original);
        check(CompatRecipePathPatch.repair(recipes,true,key->false)==0&&recipes.get(unknown)==original,
                "unrelated recipes unaffected");
        var shaped=ResourceLocation.parse("culturaldelights:chicken_roll");
        recipes.put(shaped,JsonParser.parseString("""
                {"key":{"A":{"item":"farmersdelight:cooked_rice"}},"pattern":["A"],
                 "result":{"item":"farmersdelight:cooked_rice"}}
                """));
        check(CompatRecipePathPatch.repair(recipes,true,key->false)==1
                &&recipes.get(shaped).getAsJsonObject().getAsJsonObject("result").get("item").getAsString()
                .equals("farmersdelight:cooked_rice"), "shaped input repaired without rewriting output");
        String mods=System.getenv("CUISINEJOURNAL_COMPAT_MODS");
        if(mods!=null) try(var files=Files.list(Path.of(mods))) {
            for(var file:files.filter(path->path.toString().endsWith(".jar")).toList()) try(var jar=new JarFile(file.toFile())) {
                var row=jar.getJarEntry("data/culturaldelights/recipes/calamari_roll.json");
                if(row==null)continue;
                JsonElement recipe;
                try(var input=new java.io.InputStreamReader(jar.getInputStream(row),java.nio.charset.StandardCharsets.UTF_8)) {
                    recipe=JsonParser.parseReader(input);
                }
                var actual=new HashMap<ResourceLocation,JsonElement>();actual.put(id,recipe);
                check(CompatRecipePathPatch.repair(actual,true,key->false)==1, "installed recipe repaired: "+file.getFileName());
                check(!actual.get(id).toString().contains("farmersdelight:cooked_rice"), "installed recipe no longer requires hidden rice");
            }
        }
        var panel=Files.readString(com.chi__you.cuisinejournal.PortTestPaths.of("src/main/java/com/chi__you/cuisinejournal/client/journal/FoodDetailPanel.java"));
        int guard=panel.indexOf("if (slot.items().isEmpty()) continue;",panel.indexOf("for (Packets.DetailSlot slot"));
        check(guard>=0 && guard<panel.indexOf("tick % slot.items().size()"), "empty detail slot rejected before modulo");
        var server=Files.readString(com.chi__you.cuisinejournal.PortTestPaths.of("src/main/java/com/chi__you/cuisinejournal/network/ServerPacketHandler.java"));
        check(server.contains("if (items.isEmpty()) {")&&server.contains("omitting detail slot"),
                "server omits filtered empty slots with recipe diagnostics");
        var festive=JsonParser.parseString(Files.readString(com.chi__you.cuisinejournal.PortTestPaths.of("src/main/resources/data/festive_delight/recipe/festive_chiken_block_craft.json"))).getAsJsonObject();
        var required=new HashSet<String>();for(var condition:festive.getAsJsonArray("neoforge:conditions")){
            check(condition.getAsJsonObject().get("type").getAsString().equals("neoforge:mod_loaded"),"festive repair uses native mod-loaded conditions, not an unconditional missing-host recipe");
            required.add(condition.getAsJsonObject().get("modid").getAsString());
        }
        check(required.equals(Set.of("festive_delight","farmersdelight")),"festive recipe repair requires both actual native content providers");
        check(festive.get("type").getAsString().equals("minecraft:crafting_shapeless")&&festive.getAsJsonArray("ingredients").size()==9&&festive.getAsJsonObject("result").get("id").getAsString().equals("festive_delight:festive_chicken_block")&&festive.getAsJsonObject("result").get("count").getAsInt()==1&&!festive.getAsJsonObject("result").has("item"),"festive repair keeps original recipe shape/count with only modern result field");
        if(mods!=null)try(var files=Files.list(Path.of(mods))){
            for(var file:files.filter(path->path.toString().endsWith(".jar")).toList())try(var jar=new JarFile(file.toFile())){
                var row=jar.getJarEntry("data/festive_delight/recipes/festive_chiken_block_craft.json");if(row==null)continue;
                try(var reader=new java.io.InputStreamReader(jar.getInputStream(row),java.nio.charset.StandardCharsets.UTF_8)){
                    var upstream=JsonParser.parseReader(reader).getAsJsonObject();
                    check(festive.get("ingredients").equals(upstream.get("ingredients"))&&festive.get("type").equals(upstream.get("type"))&&festive.getAsJsonObject("result").get("id").equals(upstream.getAsJsonObject("result").get("item"))&&festive.getAsJsonObject("result").get("count").equals(upstream.getAsJsonObject("result").get("count")),"approved festive patch preserves every exact installed-host ingredient and product, not an invented replacement");
                }
            }
        }
        System.out.println("CompatRecipePathPatchTest: "+checks+" checks passed");
    }
    private static void youkaiTeaRecipes()throws Exception {
        var id=ResourceLocation.parse("farmersdelight:cooking/black_tea");
        var source=JsonParser.parseString("""
                {"type":"youkaishomecoming:kettle","ingredients":[{"tag":"c:tea_leaves/black"},{"tag":"c:tea_leaves/black"}],
                 "container":{"id":"minecraft:glass_bottle","count":1},"result":{"id":"youkaishomecoming:black_tea","count":1},
                 "experience":0.1,"recipe_book_tab":"drinks","neoforge:conditions":[{"type":"test:preserved"}]}
                """);
        var recipes=new HashMap<ResourceLocation,JsonElement>();recipes.put(id,source);
        check(YoukaiTeaRecipePatch.apply(recipes,false)==0&&recipes.get(id)==source,"absent Youkai host does not repair unrelated loaded resources");
        check(YoukaiTeaRecipePatch.apply(recipes,true)==1,"known malformed item-output tea repaired");
        var expected=source.deepCopy().getAsJsonObject();expected.addProperty("type","farmersdelight:cooking");
        check(recipes.get(id).equals(expected)&&source.getAsJsonObject().get("type").getAsString().equals("youkaishomecoming:kettle"),"only tea type changes; original JSON, duplicate inputs, container, counts, XP and conditions are intact");
        check(YoukaiTeaRecipePatch.apply(recipes,true)==0,"tea type correction is idempotent");
        for(String modified:List.of("fluid","different_output","different_container","already_fixed","missing_inputs")){
            var row=source.deepCopy().getAsJsonObject();
            switch(modified){
                case "fluid"->row.getAsJsonObject("result").addProperty("amount",250);
                case "different_output"->row.getAsJsonObject("result").addProperty("id","test:custom_tea");
                case "different_container"->row.getAsJsonObject("container").addProperty("id","minecraft:bowl");
                case "already_fixed"->row.addProperty("type","farmersdelight:cooking");
                default->row.remove("ingredients");
            }
            recipes.put(id,row);check(YoukaiTeaRecipePatch.apply(recipes,true)==0&&recipes.get(id)==row,"custom or corrected recipe is not overwritten: "+modified);
        }
        recipes.clear();recipes.put(ResourceLocation.parse("test:cooking/black_tea"),source);
        recipes.put(ResourceLocation.parse("farmersdelight:cooking/unknown_tea"),source);
        check(YoukaiTeaRecipePatch.apply(recipes,true)==0,"tea patch is limited to ten exact recipe identities");
        String mods=System.getenv("CUISINEJOURNAL_COMPAT_MODS");
        if(mods!=null)try(var files=Files.list(Path.of(mods))){
            for(var file:files.filter(path->path.toString().endsWith(".jar")).toList())try(var jar=new JarFile(file.toFile())){
                if(jar.getJarEntry("dev/xkmc/youkaishomecoming/YoukaisHomecoming.class")==null
                        &&!file.getFileName().toString().contains("youkaishomecoming"))continue;
                var installed=new HashMap<ResourceLocation,JsonElement>();
                for(var entry:Collections.list(jar.entries()))if(entry.getName().startsWith("data/farmersdelight/recipe/cooking/")&&entry.getName().endsWith(".json")){
                    try(var reader=new java.io.InputStreamReader(jar.getInputStream(entry),java.nio.charset.StandardCharsets.UTF_8)){
                        installed.put(ResourceLocation.fromNamespaceAndPath("farmersdelight",entry.getName().substring("data/farmersdelight/recipe/".length(),entry.getName().length()-5)),JsonParser.parseReader(reader));
                    }
                }
                var originals=new HashMap<>(installed);
                check(YoukaiTeaRecipePatch.apply(installed,true)==10,"selected Youkai4.2.16 JAR contains exactly the ten approved broken teas");
                for(var entry:originals.entrySet()){
                    var before=entry.getValue();var after=installed.get(entry.getKey());
                    if(before.equals(after))continue;
                    var fixed=before.deepCopy().getAsJsonObject();fixed.addProperty("type","farmersdelight:cooking");
                    check(after.equals(fixed),"actual host tea is byte-content-equivalent in every JSON field except type: "+entry.getKey());
                }
                check(YoukaiTeaRecipePatch.apply(installed,true)==0,"real host tea repair stays stable on reload");
            }
        }
        var hook=Files.readString(com.chi__you.cuisinejournal.PortTestPaths.of("src/main/java/com/chi__you/cuisinejournal/mixin/unification/CompatRecipePathMixin.java"));
        check(hook.indexOf("YoukaiTeaRecipePatch.apply")>=0&&hook.indexOf("YoukaiTeaRecipePatch.apply")<hook.indexOf("UnificationRecipes.apply"),"tea repair is connected before recipe decoding and selected unification");
    }
    private static void check(boolean passed,String message) { if(!passed)throw new AssertionError(message);checks++; }
}
