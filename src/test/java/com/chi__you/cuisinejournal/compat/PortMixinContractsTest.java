package com.chi__you.cuisinejournal.compat;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

/** Checks actual target bytecode, without initializing client classes or relying on refmaps. */
public final class PortMixinContractsTest {
    private static int checks;
    public static void main(String[] args) throws Exception {
        var config = JsonParser.parseString(Files.readString(com.chi__you.cuisinejournal.PortTestPaths.of("src/main/resources/mixins.cuisinejournal.json"))).getAsJsonObject();
        var failures = new ArrayList<String>();
        var names = new ArrayList<String>();
        config.getAsJsonArray("mixins").forEach(value -> names.add(config.get("package").getAsString() + "." + value.getAsString()));
        config.getAsJsonArray("client").forEach(value -> names.add(config.get("package").getAsString() + "." + value.getAsString()));
        for (String name : names) {
            ClassNode adapter = read(name);
            if (adapter == null) { failures.add("Missing adapter " + name); continue; }
            var annotations = annotations(adapter.visibleAnnotations, adapter.invisibleAnnotations);
            var marker = annotations.stream().filter(a -> a.desc.endsWith("/Mixin;")).findFirst().orElseThrow();
            var targets = new ArrayList<String>();
            Object values = value(marker, "value");
            if (values instanceof List<?> list) for (Object raw : list) if (raw instanceof Type type) targets.add(type.getClassName());
            Object strings = value(marker, "targets");
            if (strings instanceof List<?> list) for (Object raw : list) targets.add(raw.toString());
            for (String target : targets) {
                var host = read(target);
                if (host == null && OptionalMixinContracts.optional(adapter)) {
                    System.out.println("ABSENT OPTIONAL " + name + " -> " + target);
                    continue;
                }
                if (host == null) { failures.add("Missing required target " + target); continue; }
                var copy = new ClassNode(); adapter.accept(copy);
                // The target namespace is already official in this port; force explicit checks.
                for (var annotation : annotations(copy.visibleAnnotations, copy.invisibleAnnotations))
                    if (annotation.desc.endsWith("/Mixin;")) set(annotation, "remap", false);
                // Accessor mixins legitimately use an interface to target a concrete class.
                copy.access = copy.access & ~Opcodes.ACC_INTERFACE | host.access & Opcodes.ACC_INTERFACE;
                for (var method : copy.methods) for (var annotation : annotations(method.visibleAnnotations, method.invisibleAnnotations)) {
                    if (annotation.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/")) set(annotation, "remap", false);
                    // Constant selectors need an actual launch/Mixin check, not the optional At checker.
                    if (annotation.desc.endsWith("/ModifyConstant;")) set(annotation, "method", List.of());
                }
                String failure = OptionalMixinContracts.incompatibility(copy, host, PortMixinContractsTest::read);
                checks++;
                if (failure != null) failures.add(name + " -> " + target + ": " + failure);
            }
        }
        failures.forEach(System.out::println);
        System.out.println("PortMixinContractsTest: " + checks + " target contracts, " + failures.size() + " failures. Constants/accessors/transformer semantics still require real launch.");
        if (!failures.isEmpty()) throw new AssertionError("Target-version injection contracts not satisfied");
    }
    private static ClassNode read(String name) {
        try (var stream = PortMixinContractsTest.class.getClassLoader().getResourceAsStream(name.replace('.', '/') + ".class")) {
            if (stream == null) return null;
            var result = new ClassNode(); new ClassReader(stream).accept(result, 0); return result;
        } catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
    }
    private static List<AnnotationNode> annotations(List<AnnotationNode> first, List<AnnotationNode> second) {
        var result = new ArrayList<AnnotationNode>(); if (first != null) result.addAll(first); if (second != null) result.addAll(second); return result;
    }
    private static Object value(AnnotationNode annotation, String key) {
        if (annotation.values != null) for (int i = 0; i < annotation.values.size(); i += 2) if (annotation.values.get(i).equals(key)) return annotation.values.get(i + 1);
        return null;
    }
    private static void set(AnnotationNode annotation, String key, Object value) {
        if (annotation.values == null) annotation.values = new ArrayList<>();
        for (int i = 0; i < annotation.values.size(); i += 2) if (annotation.values.get(i).equals(key)) { annotation.values.set(i + 1, value); return; }
        annotation.values.add(key); annotation.values.add(value);
    }
}
