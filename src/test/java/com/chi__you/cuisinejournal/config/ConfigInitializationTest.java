package com.chi__you.cuisinejournal.config;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

/** Real config IO in an isolated classloader; only the effective food-mode lookup is substituted. */
public final class ConfigInitializationTest {
    private static final String PREFIX="com.chi__you.cuisinejournal.config.";
    private static int checks;
    public static final class Mode {
        static boolean valheim;
        public static boolean active(){return valheim;}
    }
    private static final class ConfigLoader extends ClassLoader {
        ConfigLoader(){super(ConfigInitializationTest.class.getClassLoader());}
        @Override protected synchronized Class<?> loadClass(String name,boolean resolve) throws ClassNotFoundException {
            if(!name.startsWith(PREFIX)||name.startsWith(ConfigInitializationTest.class.getName()))return super.loadClass(name,resolve);
            Class<?> loaded=findLoadedClass(name);
            if(loaded==null)try(var input=getParent().getResourceAsStream(name.replace('.','/')+".class")){
                if(input==null)return super.loadClass(name,resolve);
                var writer=new ClassWriter(0);
                new ClassReader(input).accept(new ClassRemapper(writer,new SimpleRemapper(
                        "com/chi__you/cuisinejournal/food/CuisineFoodRuntime",Type.getInternalName(Mode.class))),0);
                byte[] bytes=writer.toByteArray();loaded=defineClass(name,bytes,0,bytes.length);
            }catch(java.io.IOException failure){throw new ClassNotFoundException(name,failure);}
            if(resolve)resolveClass(loaded);return loaded;
        }
    }
    public static void main(String[] args) throws Exception {
        var output=Files.createDirectories(Path.of("build/config-initialization-tests"));
        for(boolean valheim:List.of(false,true)){
            Mode.valheim=valheim;String mode=valheim?"valheim":"vanilla";
            var manager=new ConfigLoader().loadClass(PREFIX+"ConfigManager");
            var dir=Files.createTempDirectory(output,mode+"-");
            initialize(manager,dir);
            checkDefaults(read(dir),valheim,"first client initialization");
            initialize(manager,dir);
            checkDefaults(read(dir),valheim,"second server initialization");
            check(!apply(manager,mode),"server sees mode defaults already applied");
            initialize(manager,dir);checkDefaults(read(dir),valheim,"process-style reload");
            var current=manager.getMethod("server").invoke(null);
            set(current,"flavors",!valheim);set(current,"nutritionDisplay",valheim);set(current,"foodEffects",false);
            save(manager,current);
            initialize(manager,dir);
            var manual=read(dir);
            check(manual.flavors.enabled==!valheim&&manual.nutritionDisplay.enabled==valheim&&!manual.foodEffects.enabled,"explicit same-mode choices survive reload");
            check(!apply(manager,mode),"same-mode startup cannot erase explicit choices");
            Mode.valheim=!valheim;initialize(manager,dir);
            check(apply(manager,Mode.valheim?"valheim":"vanilla"),"genuine effective-mode change applies new defaults");
            checkDefaults(read(dir),!valheim,"mode change");
            check(!read(dir).foodEffects.enabled,"mode change leaves independent native effects alone");
            Mode.valheim=valheim;
            var old=Files.createTempDirectory(output,"existing-");
            var custom=new ServerConfig();custom.flavors.enabled=!valheim;custom.nutritionDisplay.enabled=valheim;
            Files.writeString(old.resolve("cuisinejournal-server.toml"),Toml.write(custom,List.of()),StandardCharsets.UTF_8);
            initialize(manager,old);initialize(manager,old);
            check(read(old).flavors.enabled==!valheim&&read(old).nutritionDisplay.enabled==valheim,"old unmarked TOML remains user-owned");
            check(read(old).foodModeDefaults.lastAppliedMode.equals(mode),"old TOML migration marks without replacing values");
            check(!apply(manager,mode),"old custom TOML does not get fresh defaults");
            var legacy=Files.createTempDirectory(output,"legacy-");
            Files.writeString(legacy.resolve("cuisinejournal-server.json"),
                    new com.google.gson.Gson().toJson(java.util.Map.of(
                            "flavors",java.util.Map.of("enabled",!valheim),
                            "nutritionDisplay",java.util.Map.of("enabled",valheim))),StandardCharsets.UTF_8);
            initialize(manager,legacy);initialize(manager,legacy);
            check(read(legacy).flavors.enabled==!valheim&&read(legacy).nutritionDisplay.enabled==valheim,"legacy JSON migration preserves tuned values");
            check(Files.exists(legacy.resolve("cuisinejournal-server.json.bak")),"legacy file retained as backup");
            byte[] previousBackup = "previous backup".getBytes(StandardCharsets.UTF_8);
            var repeatedDir = Files.createTempDirectory(output,"repeated-json-");
            Files.write(repeatedDir.resolve("cuisinejournal-server.json.bak"), previousBackup);
            Path repeatedLegacy = repeatedDir.resolve("cuisinejournal-server.json");
            String repeatedJson = "{\"flavors\":{\"enabled\":false}}";
            Files.writeString(repeatedLegacy, repeatedJson, StandardCharsets.UTF_8);
            initialize(manager, repeatedDir);
            check(java.util.Arrays.equals(previousBackup, Files.readAllBytes(repeatedDir.resolve("cuisinejournal-server.json.bak"))),"existing JSON backup is not replaced");
            java.util.Optional<Path> rotatedBackup;
            try (var files = Files.list(repeatedDir)) {
                rotatedBackup = files.filter(path -> path.getFileName().toString().startsWith("cuisinejournal-server.json.bak-")).findFirst();
            }
            check(rotatedBackup.isPresent(),"repeated JSON migration gets a unique backup name");
            if(rotatedBackup.isPresent()) check(Files.readString(rotatedBackup.get(),StandardCharsets.UTF_8).equals(repeatedJson),"unique JSON backup retains the migrated source");
            var brokenLegacy = Files.createTempDirectory(output,"broken-json-");
            String brokenJson = "{ this is not valid JSON";
            Path brokenJsonFile = brokenLegacy.resolve("cuisinejournal-server.json");
            Files.writeString(brokenJsonFile,brokenJson,StandardCharsets.UTF_8);
            Files.write(brokenLegacy.resolve("cuisinejournal-server.json.bak"),previousBackup);
            initialize(manager,brokenLegacy);
            checkDefaults(read(brokenLegacy),valheim,"malformed legacy JSON fallback");
            check(java.util.Arrays.equals(previousBackup,Files.readAllBytes(brokenLegacy.resolve("cuisinejournal-server.json.bak"))),"malformed JSON does not replace an existing backup");
            java.util.Optional<Path> brokenBackup;
            try(var files=Files.list(brokenLegacy)){
                brokenBackup=files.filter(path->path.getFileName().toString().startsWith("cuisinejournal-server.json.bak-")).findFirst();
            }
            check(brokenBackup.isPresent(),"malformed JSON source is retained under a unique backup name");
            if(brokenBackup.isPresent())check(Files.readString(brokenBackup.get(),StandardCharsets.UTF_8).equals(brokenJson),"malformed JSON backup retains exact source");
            var failedConversion = Files.createTempDirectory(output,"failed-toml-write-");
            Path retryJson = failedConversion.resolve("cuisinejournal-server.json");
            Files.writeString(retryJson, repeatedJson);
            // Force the atomic writer to fail before it can install the converted TOML.
            Files.createDirectory(failedConversion.resolve("cuisinejournal-server.toml.tmp"));
            initialize(manager, failedConversion);
            check(Files.readString(retryJson).equals(repeatedJson), "failed TOML write leaves JSON available for retry");
            check(Files.notExists(failedConversion.resolve("cuisinejournal-server.json.bak")), "failed conversion does not retire the original JSON");
            var invalid=Files.createTempDirectory(output,"invalid-");
            Files.writeString(invalid.resolve("cuisinejournal-server.toml"),String.join(System.lineSeparator(),"[nutritionDisplay","this is invalid"),StandardCharsets.UTF_8);
            initialize(manager,invalid);initialize(manager,invalid);
            checkDefaults(read(invalid),valheim,"quarantined config replacement");
            try(var files=Files.list(invalid)){check(files.anyMatch(file->file.getFileName().toString().startsWith("cuisinejournal-server.toml.invalid-")),"broken original is preserved");}

            failConfigFileMoves(manager);
            var failedQuarantine=Files.createTempDirectory(output,"failed-quarantine-");
            Path serverFile=failedQuarantine.resolve("cuisinejournal-server.toml");
            byte[] brokenServerToml=String.join(System.lineSeparator(),"[nutritionDisplay","this is invalid").getBytes(StandardCharsets.UTF_8);
            Files.write(serverFile,brokenServerToml);
            initialize(manager,failedQuarantine);
            check(java.util.Arrays.equals(brokenServerToml,Files.readAllBytes(serverFile)),"failed server quarantine preserves original bytes");
            Object serverConfig=manager.getMethod("server").invoke(null);
            check(!Boolean.TRUE.equals(manager.getMethod("saveServerChecked",serverConfig.getClass()).invoke(null,serverConfig)),"failed server quarantine blocks checked saves");
            Files.writeString(serverFile,Toml.write(new ServerConfig(),List.of()),StandardCharsets.UTF_8);
            byte[] repairedServerToml=Files.readAllBytes(serverFile);
            initialize(manager,failedQuarantine);
            serverConfig=manager.getMethod("server").invoke(null);
            set(serverConfig,"flavors",!valheim);
            check(!Boolean.TRUE.equals(manager.getMethod("saveServerChecked",serverConfig.getClass()).invoke(null,serverConfig)),"a later valid load does not release server write protection");
            check(java.util.Arrays.equals(repairedServerToml,Files.readAllBytes(serverFile)),"protected server save leaves repaired file unchanged");
            Path clientFile=failedQuarantine.resolve("cuisinejournal-client.toml");
            byte[] brokenClientToml=String.join(System.lineSeparator(),"[journal","this is invalid").getBytes(StandardCharsets.UTF_8);
            Files.write(clientFile,brokenClientToml);
            initialize(manager,failedQuarantine);
            check(java.util.Arrays.equals(brokenClientToml,Files.readAllBytes(clientFile)),"failed client quarantine preserves original bytes");
            Object clientConfig=manager.getMethod("client").invoke(null);
            manager.getMethod("saveClient",clientConfig.getClass()).invoke(null,clientConfig);
            check(java.util.Arrays.equals(brokenClientToml,Files.readAllBytes(clientFile)),"client saves cannot overwrite an unreadable config");
        }
        System.out.println("ConfigInitializationTest: "+checks+" checks passed");
    }
    private static void initialize(Class<?> manager,Path dir)throws Exception {manager.getMethod("initialize",Path.class).invoke(null,dir);}
    private static ServerConfig read(Path dir)throws Exception {
        return Toml.read(Files.readString(dir.resolve("cuisinejournal-server.toml"),StandardCharsets.UTF_8),ServerConfig.class);
    }
    private static void checkDefaults(ServerConfig config,boolean valheim,String stage){
        check(config.flavors.enabled==valheim,stage+": flavor default");
        check(config.nutritionDisplay.enabled!=valheim,stage+": nutrition default");
        check(config.foodModeDefaults.lastAppliedMode.equals(valheim?"valheim":"vanilla"),stage+": mode marker persisted");
    }
    private static void set(Object config,String section,boolean value)throws Exception {
        Object child=config.getClass().getField(section).get(config);child.getClass().getField("enabled").setBoolean(child,value);
    }
    private static void save(Class<?> manager,Object config)throws Exception {check(Boolean.TRUE.equals(manager.getMethod("saveServerChecked",config.getClass()).invoke(null,config)),"server config saved");}
    private static void failConfigFileMoves(Class<?> manager)throws Exception {
        var field=manager.getDeclaredField("configFileMover");field.setAccessible(true);
        Class<?> moverType=field.getType();
        Object mover=java.lang.reflect.Proxy.newProxyInstance(manager.getClassLoader(),new Class<?>[]{moverType},
                (proxy,method,args)->{throw new java.nio.file.AccessDeniedException(((Path)args[0]).toString());});
        field.set(null,mover);
    }
    private static boolean apply(Class<?> manager,String mode)throws Exception {
        Object config=manager.getMethod("server").invoke(null);
        Class<?> defaults=manager.getClassLoader().loadClass(PREFIX+"FoodModeDefaults");
        boolean changed=(Boolean)defaults.getMethod("apply",config.getClass(),String.class).invoke(null,config,mode);
        if(changed)save(manager,config);return changed;
    }
    private static void check(boolean value,String reason){if(!value)throw new AssertionError(reason);checks++;}
}
