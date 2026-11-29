package com.chi__you.cuisinejournal.compat;

import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import java.util.*;
import java.util.jar.JarFile;

/** Executes the platform's actual argument selector against native and published redirect descriptors. */
public final class YoukaiRedirectCompatibilityTest {
    private static final String MIXIN = "Lorg/spongepowered/asm/mixin/";
    private static final String HOOK = "com/chi__you/cuisinejournal/mixin/production/YoukaiCookingProductionMixin";
    private static int checks;

    public static final class SelectionFailure extends RuntimeException {
        public SelectionFailure(Object context, String message) { super(message); }
    }

    public static void main(String[] args) throws Exception {
        ClassNode hook = readResource(HOOK);
        var placed = hook.methods.stream().filter(m -> m.name.equals("cuisinejournal$placed")).findFirst().orElseThrow();
        var drop = hook.methods.stream().filter(m -> m.name.equals("cuisinejournal$drop")).findFirst().orElseThrow();
        var placedAt = annotation(placed, "/ModifyArg;");
        var dropAt = annotation(drop, "/ModifyArg;");
        check(value(placedAt, "index") == null, "placement uses automatic unique argument selection");
        check(value(dropAt, "index") == null, "item output also avoids fixed argument indices");
        check(value(placedAt, "require") == null && value(dropAt, "require") == null,
                "injections are not weakened with require=0");
        Class<?> selector = selector();
        Type state = Type.getReturnType(placed.desc);
        String nativePlace = target(placedAt);
        String nativeDesc = nativePlace.substring(nativePlace.indexOf('('));
        String redirectedDesc = "(Lnet/minecraft/world/level/Level;" + nativeDesc.substring(1);
        check(select(selector, 1, state, nativeDesc) == 1, "old fixed index works on original virtual call");
        fails(selector, 1, state, redirectedDesc, "Specified index 1", "old annotation reproduces reported failure");
        check(select(selector, -1, state, nativeDesc) == 1, "new annotation works without foreign mod");
        check(select(selector, -1, state, redirectedDesc) == 2, "new annotation selects BlockState after redirect adds Level");
        Type item = Type.getReturnType(drop.desc);
        String nativeDrop = target(dropAt);
        String dropDesc = nativeDrop.substring(nativeDrop.indexOf('('));
        check(select(selector, -1, item, dropDesc) == 2, "static item drop signature remains valid");
        fails(selector, -1, state, "(" + state.getDescriptor() + state.getDescriptor() + ")Z",
                "duplicate args", "ambiguous parameters still fail strictly");
        fails(selector, -1, state, "(I)Z", "Could not find arg", "missing argument still fails strictly");
        policies(hook, placedAt, nativePlace, nativeDesc, redirectedDesc);
        actualHandsOn(selector, state, item);
        System.out.println("YoukaiRedirectCompatibilityTest: " + checks + " checks passed");
    }

    private static void policies(ClassNode hook, AnnotationNode injection, String reference,
                                 String nativeDesc, String redirectDesc) {
        var host = new ClassNode(); host.name = "dev/xkmc/youkaishomecoming/content/pot/cooking/core/CookingBlockEntity";
        var method = new MethodNode(Opcodes.ACC_PUBLIC, "finishRecipe",
                "(Lnet/minecraft/world/level/Level;Ldev/xkmc/youkaishomecoming/content/pot/cooking/core/PotCookingRecipe;)V", null, null);
        int end = reference.indexOf(';');
        String owner = reference.substring(1, end), name = reference.substring(end + 1, reference.indexOf('('));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, name, nativeDesc, false));
        method.instructions.add(new InsnNode(Opcodes.RETURN)); host.methods.add(method);
        var foreign = new ClassNode(); foreign.name = "third/SignaturePreservingRedirect";
        var redirect = new MethodNode(Opcodes.ACC_PRIVATE, "redirect", redirectDesc, null, null);
        var a = new AnnotationNode(MIXIN + "injection/Redirect;");
        var at = new AnnotationNode(MIXIN + "injection/At;"); at.values = List.of("value", "INVOKE", "target", reference);
        a.values = List.of("method", List.of("finishRecipe"), "at", at);
        redirect.visibleAnnotations = List.of(a); foreign.methods.add(redirect);
        check(OptionalMixinConflicts.incompatibility(host, List.of(hook), List.of(foreign)) == null,
                "safe typed argument adapter is retained rather than whole-group disabled");
        injection.values.addAll(List.of("index", 1));
        check(OptionalMixinConflicts.incompatibility(host, List.of(hook), List.of(foreign)) != null,
                "old fixed index remains conservatively rejected");
        injection.values.subList(injection.values.size() - 2, injection.values.size()).clear();
        redirect.desc = redirectDesc.replace(")Z", "I)Z");
        check(OptionalMixinConflicts.incompatibility(host, List.of(hook), List.of(foreign)) != null,
                "extra target captures are not assumed compatible");
        redirect.desc = redirectDesc.replace(")Z", ")I");
        check(OptionalMixinConflicts.incompatibility(host, List.of(hook), List.of(foreign)) != null,
                "changed return type is not assumed compatible");
        redirect.desc = method.desc; redirect.name = method.name;
        redirect.visibleAnnotations = List.of(new AnnotationNode(MIXIN + "Overwrite;"));
        check(OptionalMixinConflicts.incompatibility(host, List.of(hook), List.of(foreign)) != null,
                "foreign overwrites still disable the optional group");
    }

    private static void actualHandsOn(Class<?> selector, Type state, Type item) throws Exception {
        String path = System.getenv("CUISINEJOURNAL_HANDSON_JAR");
        if (path == null || path.isBlank()) {
            System.out.println("SKIPPED: published Hands-On redirect descriptors (CUISINEJOURNAL_HANDSON_JAR unset)"); return;
        }
        try (JarFile jar = new JarFile(path)) {
            ClassNode source = new ClassNode();
            try (var input = jar.getInputStream(Objects.requireNonNull(jar.getJarEntry(
                    "com/pockyl/handson_delight/forge/mixin/YoukaiPotMixin.class")))) {
                new ClassReader(input).accept(source, 0);
            }
            for (String name : List.of("handson$feastDone", "handson$bowlDone")) {
                var method = source.methods.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow();
                check(annotation(method, "/Redirect;") != null, "published Hands-On method is a Redirect " + name);
                check(select(selector, -1, name.endsWith("feastDone") ? state : item, method.desc) == 2,
                        "actual published redirect descriptor selects intended argument " + name);
            }
            System.out.println("Hands-On 1.20.1 1.5.0 real redirect descriptors checked (not an installed NeoForge host)");
        }
    }

    private static int select(Class<?> type, int index, Type returned, String descriptor) throws Exception {
        Object instance = type.getConstructor(int.class, Type.class).newInstance(index, returned);
        var method = type.getMethod("findArgIndex", Object.class, Type[].class);
        try { return (int) method.invoke(instance, null, Type.getArgumentTypes(descriptor)); }
        catch (java.lang.reflect.InvocationTargetException failure) {
            if (failure.getCause() instanceof SelectionFailure expected) throw expected;
            throw failure;
        }
    }
    private static void fails(Class<?> type, int index, Type returned, String descriptor, String text, String reason) throws Exception {
        try { select(type, index, returned, descriptor); throw new AssertionError(reason); }
        catch (SelectionFailure expected) { check(expected.getMessage().contains(text), reason + ": " + expected.getMessage()); }
    }
    private static Class<?> selector() throws Exception {
        var original = readResource("org/spongepowered/asm/mixin/injection/invoke/ModifyArgInjector");
        var source = original.methods.stream().filter(m -> m.name.equals("findArgIndex")).findFirst().orElseThrow();
        var node = new ClassNode(); node.version = Opcodes.V17; node.access = Opcodes.ACC_PUBLIC;
        node.name = "com/chi__you/cuisinejournal/testing/PublishedArgumentSelector"; node.superName = "java/lang/Object";
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "index", "I", null, null));
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "returnType", Type.getDescriptor(Type.class), null, null));
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC, "info", "Ljava/lang/Object;", null, null));
        source.access = Opcodes.ACC_PUBLIC; node.methods.add(source);
        var ctor = new MethodNode(Opcodes.ACC_PUBLIC, "<init>", "(ILorg/objectweb/asm/Type;)V", null, null);
        ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        ctor.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, "<init>", "()V", false));
        ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0)); ctor.instructions.add(new VarInsnNode(Opcodes.ILOAD, 1));
        ctor.instructions.add(new FieldInsnNode(Opcodes.PUTFIELD, node.name, "index", "I"));
        ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0)); ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
        ctor.instructions.add(new FieldInsnNode(Opcodes.PUTFIELD, node.name, "returnType", Type.getDescriptor(Type.class)));
        ctor.instructions.add(new InsnNode(Opcodes.RETURN)); node.methods.add(ctor);
        var map = new HashMap<String, String>(); map.put(original.name, node.name);
        for (String name : List.of("struct/Target", "struct/InjectionInfo", "selectors/ISelectorContext"))
            map.put("org/spongepowered/asm/mixin/injection/" + name, "java/lang/Object");
        map.put("org/spongepowered/asm/mixin/injection/throwables/InvalidInjectionException", Type.getInternalName(SelectionFailure.class));
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS); node.accept(new ClassRemapper(writer, new SimpleRemapper(map)));
        byte[] bytes = writer.toByteArray();
        class Loader extends ClassLoader {
            Loader() { super(YoukaiRedirectCompatibilityTest.class.getClassLoader()); }
            Class<?> load() { return defineClass(node.name.replace('/', '.'), bytes, 0, bytes.length); }
        }
        return new Loader().load();
    }
    private static ClassNode readResource(String name) throws Exception {
        var node = new ClassNode();
        try (var input = YoukaiRedirectCompatibilityTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            new ClassReader(Objects.requireNonNull(input, name)).accept(node, 0);
        }
        return node;
    }
    private static AnnotationNode annotation(MethodNode method, String suffix) {
        var annotations = new ArrayList<AnnotationNode>();
        if (method.visibleAnnotations != null) annotations.addAll(method.visibleAnnotations);
        if (method.invisibleAnnotations != null) annotations.addAll(method.invisibleAnnotations);
        return annotations.stream().filter(a -> a.desc.endsWith(suffix)).findFirst().orElseThrow();
    }
    private static Object value(AnnotationNode a, String key) {
        if (a.values == null) return null;
        int i = a.values.indexOf(key); return i < 0 ? null : a.values.get(i + 1);
    }
    private static String target(AnnotationNode a) {
        Object points = value(a, "at");
        return (String) value(points instanceof AnnotationNode at ? at : (AnnotationNode) ((List<?>) points).get(0), "target");
    }
    private static void check(boolean yes, String reason) { if (!yes) throw new AssertionError(reason); checks++; }
}
