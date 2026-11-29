package com.chi__you.cuisinejournal.compat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;

/** The removed 1.20-only patch must not return unnoticed when the host baseline changes. */
public final class BrazilianDinnerCompatPackTest {
    public static void main(String[] args)throws Exception {
        Path root=Path.of(System.getProperty("cuisinejournal.projectRoot"));
        for(String source:new String[]{"src/main/java/com/chi__you/cuisinejournal/compat/BrazilianDinnerCompatPack.java",
                "src/deferredCompat/java/com/chi__you/cuisinejournal/compat/BrazilianDinnerCompatPack.java",
                "src/deferredCompat/resources/data/braziliandelight/recipes/brazilian_dinner.json",
                "src/deferredCompat/resources/data/deltaboxlib/tags/items/fried_egg.json"})
            if(Files.exists(root.resolve(source)))throw new AssertionError("Retired patch source/resource is still present: "+source);
        if(BrazilianDinnerCompatPackTest.class.getClassLoader().getResource("data/braziliandelight/recipes/brazilian_dinner.json")!=null)
            throw new AssertionError("Retired recipe leaked into runtime resources");
        String directory=System.getenv("CUISINEJOURNAL_COMPAT_MODS");
        if(directory==null){System.out.println("Retired patch cleanup passed; selected-host absence not tested");return;}
        try(var files=Files.list(Path.of(directory))){
            for(var file:files.filter(path->path.toString().endsWith(".jar")).toList())try(var jar=new JarFile(file.toFile())){
                var metadata=jar.getJarEntry("META-INF/neoforge.mods.toml");
                if(metadata==null)metadata=jar.getJarEntry("META-INF/mods.toml");
                boolean declared=false;
                if(metadata!=null)try(var reader=new java.io.InputStreamReader(jar.getInputStream(metadata),java.nio.charset.StandardCharsets.UTF_8)){
                    var config=new com.electronwill.nightconfig.toml.TomlParser().parse(reader);
                    java.util.List<com.electronwill.nightconfig.core.UnmodifiableConfig> records=config.get("mods");
                    declared=records!=null&&records.stream().anyMatch(record->"braziliandelight".equals(record.get("modId")));
                }
                if(declared||jar.stream().anyMatch(entry->entry.getName().startsWith("com/dannbrown/braziliandelight/")))
                    throw new AssertionError("Brazilian Delight is installed: restore and port the dinner patch/test before claiming compatibility: "+file);
            }
        }
        System.out.println("BrazilianDinnerCompatPackTest: selected host absence and explicit retired-patch cleanup verified; not compatibility acceptance");
    }
}
