package com.chi__you.cuisinejournal.compat;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

/** Read-only audit against exact installed target JARs; not a gameplay certification. */
public final class PortHostContractAudit {
    private static final Map<String, JarFile> HOSTS = new HashMap<>();
    private static final Map<String, ClassNode> CACHE = new HashMap<>();
    private static final Map<String,byte[]> EMBEDDED=new HashMap<>();
    private static final Map<String,String> EMBEDDED_SOURCES=new HashMap<>();
    public record Contract(String mixin, String target, String hostJar, String status, String problem) {}

    public static void main(String[] args) throws Exception {
        Path directory = Path.of(System.getProperty("cuisinejournal.targetMods"));
        var jars = new ArrayList<JarFile>();
        try {
            try (var files = Files.list(directory)) {
                for (var file : files.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) {
                    var jar = new JarFile(file.toFile()); jars.add(jar);
                    if (jar.getJarEntry("com/chi__you/cuisinejournal/compat/OptionalMixinContracts.class") != null) continue;
                    jar.stream().filter(e -> e.getName().endsWith(".class")).forEach(e -> HOSTS.putIfAbsent(e.getName().substring(0, e.getName().length() - 6), jar));
                    for(var entry:java.util.Collections.list(jar.entries()))if(entry.getName().endsWith(".jar"))
                        try(var input=jar.getInputStream(entry)){indexEmbedded(input,file.getFileName()+"!/"+entry.getName());}
                }
            }
            var inventory = JsonParser.parseString(Files.readString(com.chi__you.cuisinejournal.PortTestPaths.of("docs/DEFERRED_COMPAT.json"))).getAsJsonArray();
            var names = new java.util.LinkedHashSet<String>();
            for(var row:inventory){
                var entry=row.getAsJsonObject();
                if(entry.get("status").getAsString().equals("removed-absent-host-user-approved")){
                    for(var target:entry.getAsJsonArray("absentTargets"))
                        if(HOSTS.containsKey(target.getAsString().replace('.','/')))
                            throw new IllegalStateException("Removed host has been installed; restore and migrate adapter: "+entry.get("mixin"));
                    continue;
                }
                names.add("com.chi__you.cuisinejournal.mixin."+entry.get("mixin").getAsString());
            }
            var registered=JsonParser.parseString(Files.readString(com.chi__you.cuisinejournal.PortTestPaths.of("src/main/resources/mixins.cuisinejournal.json"))).getAsJsonObject();
            for(String group:List.of("mixins","client"))for(var entry:registered.getAsJsonArray(group)){
                String name=registered.get("package").getAsString()+"."+entry.getAsString();
                var adapter=read(name);
                if(adapter!=null&&OptionalMixinContracts.optional(adapter))names.add(name);
            }
            var contracts = new ArrayList<Contract>();
            for (String name : names) {
                ClassNode adapter = read(name);
                if (adapter == null) throw new IllegalStateException("Retained adapter not compiled: " + name);
                var annotation = annotations(adapter.visibleAnnotations, adapter.invisibleAnnotations).stream().filter(a -> a.desc.endsWith("/Mixin;")).findFirst().orElseThrow();
                var targets = new ArrayList<String>();
                if (value(annotation, "targets") instanceof List<?> strings) strings.forEach(s -> targets.add(s.toString()));
                if (value(annotation, "value") instanceof List<?> types) for (Object raw : types) if (raw instanceof Type type) targets.add(type.getClassName());
                for (String target : targets) {
                    var host = read(target);
                    var jar = HOSTS.get(target.replace('.', '/'));
                    String source = jar == null ? EMBEDDED_SOURCES.getOrDefault(target.replace('.','/'),"platform") : Path.of(jar.getName()).getFileName().toString();
                    String failure = host == null ? "Target class absent in selected host set" : OptionalMixinContracts.incompatibility(adapter, host, PortHostContractAudit::read);
                    contracts.add(new Contract(name, target, source, host == null ? "absent-target" : failure == null ? "abi-match-needs-behavior" : "requires-port", failure));
                    System.out.println((failure == null ? "ABI MATCH " : "REVIEW ") + name + " -> " + target + (failure == null ? "" : ": " + failure));
                }
            }
            var output = com.chi__you.cuisinejournal.PortTestPaths.of("build/port-preparation/host-contracts.json"); Files.createDirectories(output.getParent());
            Files.writeString(output, new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(contracts));
            System.out.println("Host contract audit: " + contracts.size() + " target pairs; ABI matches " + contracts.stream().filter(c -> c.status().startsWith("abi-match")).count()
                    + ", mismatches " + contracts.stream().filter(c -> c.status().equals("requires-port")).count()
                    + ", absent " + contracts.stream().filter(c -> c.status().equals("absent-target")).count() + ". No runtime/behavior claim.");
            if (contracts.isEmpty() || contracts.stream().anyMatch(contract -> !contract.status().equals("abi-match-needs-behavior")))
                throw new AssertionError("Incomplete host audit: see absent-target and requires-port entries in " + output);
        } finally { for (var jar : jars) jar.close(); }
    }
    private static void indexEmbedded(java.io.InputStream input,String source)throws java.io.IOException {
        try(var jar=new java.util.jar.JarInputStream(input)){
            java.util.jar.JarEntry entry;
            while((entry=jar.getNextJarEntry())!=null){
                if(entry.getName().endsWith(".class")){
                    String name=entry.getName().substring(0,entry.getName().length()-6);
                    EMBEDDED.putIfAbsent(name,jar.readAllBytes());EMBEDDED_SOURCES.putIfAbsent(name,source);
                }else if(entry.getName().endsWith(".jar"))
                    indexEmbedded(new java.io.ByteArrayInputStream(jar.readAllBytes()),source+"!/"+entry.getName());
            }
        }
    }
    private static ClassNode read(String name) {
        String internal = name.replace('.', '/');
        if (CACHE.containsKey(internal)) return CACHE.get(internal);
        try {
            var jar = HOSTS.get(internal);
            var stream = jar != null ? jar.getInputStream(jar.getJarEntry(internal + ".class"))
                    : EMBEDDED.containsKey(internal)?new java.io.ByteArrayInputStream(EMBEDDED.get(internal))
                    : PortHostContractAudit.class.getClassLoader().getResourceAsStream(internal + ".class");
            if (stream == null) return null;
            try (stream) { var node = new ClassNode(); new ClassReader(stream).accept(node, 0); CACHE.put(internal, node); return node; }
        } catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
    }
    private static Object value(AnnotationNode node, String key) {
        if (node.values != null) for (int i = 0; i < node.values.size(); i += 2) if (key.equals(node.values.get(i))) return node.values.get(i + 1);
        return null;
    }
    private static List<AnnotationNode> annotations(List<AnnotationNode> first, List<AnnotationNode> second) {
        var values = new ArrayList<AnnotationNode>(); if (first != null) values.addAll(first); if (second != null) values.addAll(second); return values;
    }
}
