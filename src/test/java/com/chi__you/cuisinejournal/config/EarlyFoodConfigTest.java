package com.chi__you.cuisinejournal.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import java.util.List;

/** Real platform config lifecycle; only thread/mode lookup is isolated from the game runtime. */
public final class EarlyFoodConfigTest {
    private static final String ROOT = "com.chi__you.cuisinejournal.food.";
    private static int checks;
    public static final class Runtime {
        static Class<?> config;
        static boolean allowed;
        public static boolean isClientThread() {
            if (!allowed) throw new AssertionError("registration must not enter runtime rules");
            return false;
        }
        public static boolean active() {
            try { return (boolean) config.getMethod("cuisineFoodSelected").invoke(null); }
            catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        }
    }
    private static final class Loader extends ClassLoader {
        Loader() { super(EarlyFoodConfigTest.class.getClassLoader()); }
        @Override protected synchronized Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!List.of(ROOT + "CuisineFoodConfig", ROOT + "CuisineGameplayRules").contains(name))
                return super.loadClass(name, resolve);
            Class<?> loaded = findLoadedClass(name);
            if (loaded == null) try (var input = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                if (input == null) throw new ClassNotFoundException(name);
                var writer = new ClassWriter(0);
                new ClassReader(input).accept(new ClassRemapper(writer, new SimpleRemapper(
                        ROOT.replace('.', '/') + "CuisineFoodRuntime", Type.getInternalName(Runtime.class))), 0);
                byte[] bytes = writer.toByteArray(); loaded = defineClass(name, bytes, 0, bytes.length);
            } catch (java.io.IOException e) { throw new ClassNotFoundException(name, e); }
            if (resolve) resolveClass(loaded); return loaded;
        }
    }
    public static void main(String[] args) throws Exception {
        var loader = new Loader();
        var config = loader.loadClass(ROOT + "CuisineFoodConfig");
        var rules = loader.loadClass(ROOT + "CuisineGameplayRules");
        Runtime.config = config; Runtime.allowed = false;
        Object spec = config.getField("SPEC").get(null);
        check(!loaded(spec), "real platform SPEC starts unloaded");
        for (int i = 0; i < 3; i++) {
            check(!(boolean) config.getMethod("cuisineFoodSelected").invoke(null), "preload does not activate Valheim");
            check((boolean) rules.getMethod("nativeEffectsEnabled").invoke(null), "preload preserves native food properties without thread/runtime/config read");
        }
        var server = ConfigManager.server(); boolean previous = server.foodEffects.enabled;
        try {
            Runtime.allowed = true;
            for (String mode : List.of("vanilla", "valheim")) for (boolean preserve : List.of(false, true))
                for (boolean enabled : List.of(false, true)) {
                    var data = CommentedConfig.inMemory();
                    data.set("foodSystem", mode); data.set("preserveNativeFoodEffects", preserve);
                    accept(spec, data);
                    server.foodEffects.enabled = enabled;
                    check(loaded(spec), "platform SPEC loaded");
                    check((boolean) config.getMethod("cuisineFoodSelected").invoke(null) == mode.equals("valheim"), "loaded mode is not stuck at registration fallback");
                    check((boolean) rules.getMethod("nativeEffectsEnabled").invoke(null)
                            == (enabled && (!mode.equals("valheim") || preserve)), "loaded effect policy remains unchanged");
                }
            accept(spec, null); Runtime.allowed = false;
            check(!loaded(spec), "platform config unloaded again");
            check(!(boolean) config.getMethod("cuisineFoodSelected").invoke(null), "unload clears mode even after cached Valheim");
            check((boolean) rules.getMethod("nativeEffectsEnabled").invoke(null), "unload restores native properties without cached config");
        } finally { server.foodEffects.enabled = previous; Runtime.config = null; Runtime.allowed = false; }
        System.out.println("EarlyFoodConfigTest: " + checks + " checks passed");
    }
    private static boolean loaded(Object spec) throws Exception { return (boolean) spec.getClass().getMethod("isLoaded").invoke(spec); }
    private static void accept(Object spec, CommentedConfig data) throws Exception {
        var method = java.util.Arrays.stream(spec.getClass().getMethods())
                .filter(m -> m.getName().equals("setConfig") || m.getName().equals("acceptConfig"))
                .filter(m -> m.getParameterCount() == 1).findFirst().orElseThrow();
        Object argument = data;
        if (data != null && method.getName().equals("acceptConfig")) {
            spec.getClass().getMethod("correct", CommentedConfig.class).invoke(spec, data);
            var loaded = Class.forName("net.neoforged.fml.config.LoadedConfig");
            var constructor = loaded.getDeclaredConstructors()[0]; constructor.setAccessible(true);
            argument = constructor.newInstance(data, null, null);
        }
        method.invoke(spec, argument);
        // NeoForge clears cached values on the reload callback, independently of accepting the new config.
        if (data != null && method.getName().equals("acceptConfig")) spec.getClass().getMethod("afterReload").invoke(spec);
    }
    private static void check(boolean yes, String reason) { if (!yes) throw new AssertionError(reason); checks++; }
}
