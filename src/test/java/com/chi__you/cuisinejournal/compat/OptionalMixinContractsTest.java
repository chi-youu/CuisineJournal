package com.chi__you.cuisinejournal.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import java.util.*;

public final class OptionalMixinContractsTest {
    public static void main(String[] args) throws Exception {
        var host = type("test/Host");
        var adapter = type("test/Adapter");
        var injection = new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;");
        injection.values = new ArrayList<>(List.of("method",List.of("applyRecipe","applyFlexRecipe"),"remap",false,
                "at",List.of(at("HEAD",null))));
        var handler = new MethodNode(0,"begin","(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V",null,null);
        handler.visibleAnnotations = List.of(injection);adapter.methods.add(handler);
        check(reason(adapter,host) != null, "old pot without apply methods is disabled before injection");
        host.methods.add(method("applyRecipe"));host.methods.add(method("applyFlexRecipe"));
        check(reason(adapter,host) == null, "matching current pot contract remains enabled");
        var redirect = new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Redirect;");
        String invocation="Ltest/Items;splitIntoStacks(Lnet/minecraft/world/item/ItemStack;I)Ljava/util/List;";
        redirect.values=new ArrayList<>(List.of("method",List.of("craftTick"),"remap",false,"at",at("INVOKE",invocation)));
        handler.visibleAnnotations=List.of(redirect);host.methods.clear();var craft=method("craftTick");host.methods.add(craft);
        check(reason(adapter,host) != null, "old hot spring using a different output call disables full adapter");
        craft.instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC,"test/Items","splitIntoStacks",
                "(Lnet/minecraft/world/item/ItemStack;I)Ljava/util/List;",false));
        check(reason(adapter,host) == null, "matching output invocation accepted");
        craft.instructions.clear();
        check(reason(adapter,host) != null, "missing invocation is not hidden by require zero");
        var twoArgs=type("test/TwoArgs");var twoArgMethod=new MethodNode(0,"serve","(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",null,null);twoArgMethod.instructions.add(new InsnNode(Opcodes.ARETURN));twoArgs.methods.add(twoArgMethod);
        var partial=type("test/Partial");var partialHandler=new MethodNode(0,"serve","(Ljava/lang/Object;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V",null,null);
        var partialInjection=new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;");partialInjection.values=new ArrayList<>(List.of("method",List.of("serve"),"remap",false,"at",List.of(at("HEAD",null))));partialHandler.visibleAnnotations=List.of(partialInjection);partial.methods.add(partialHandler);
        check(reason(partial,twoArgs)!=null,"capturing only part of native arguments must be rejected before runtime injection");
        partialHandler.desc="(Ljava/lang/Object;Ljava/lang/Object;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V";check(reason(partial,twoArgs)==null,"capturing all native arguments remains valid");
        partialHandler.desc="(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V";check(reason(partial,twoArgs)==null,"callback-only optional observers remain valid");
        expressionContract();
        installed(System.getenv("CUISINEJOURNAL_COMPAT_MODS"),false);
        installed(System.getenv("CUISINEJOURNAL_LEGACY_MODS"),true);
        System.out.println("OptionalMixinContractsTest: missing methods, invocation drift and matched contracts passed");
    }
    private static void expressionContract() {
        var adapter = type("test/Expression"); var host = type("test/Host");
        var tick = method("tick"); host.methods.add(tick);
        var hook = new MethodNode(0, "modify", "(I)I", null, null); adapter.methods.add(hook);
        var at = at("INVOKE", "Ltest/Recipe;duration()I");
        at.values.addAll(List.of("ordinal", 1));
        var ann = new AnnotationNode("Lcom/llamalad7/mixinextras/injector/ModifyExpressionValue;");
        ann.values = List.of("method", List.of("tick"), "remap", false, "at", at);
        hook.visibleAnnotations = List.of(ann);
        for (int i=0; i<2; i++) {
            check(reason(adapter,host) != null,"expression requires its selected occurrence");
            tick.instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC,"test/Recipe","duration","()I",false));
        }
        check(reason(adapter,host) == null,"matching expression ordinal and value accepted");
        hook.desc="(J)I"; check(reason(adapter,host) != null,"changed expression input rejected");
        hook.desc="(I)J"; check(reason(adapter,host) != null,"changed expression result rejected");
    }
    private static void installed(String directory,boolean legacy) throws Exception {
        if(directory==null){System.out.println("SKIPPED: "+(legacy?"legacy":"current")+" installed optional contract checks");return;}
        var pairs=new java.util.LinkedHashMap<>(Map.of(
                "KaleidoscopeReadyMixin","com/github/ysbbbbbb/kaleidoscopecookery/blockentity/kitchen/PotBlockEntity",
                "HotSpringProductionMixin","com/renyigesai/immortalers_delight/fluid/HotSpringFluidsBlock"));
        pairs.put("BlazierProductionMixin", "com/soytutta/mynethersdelight/common/block/entity/BlazierBlockEntity");
        if (!legacy) pairs.put("SiloRetrievalRepairMixin", "net/satisfy/farm_and_charm/core/block/SiloBlock");
        try(var paths=java.nio.file.Files.list(java.nio.file.Path.of(directory))) {
            var files=paths.filter(path->path.toString().endsWith(".jar")).toList();
            for(var pair:pairs.entrySet()) {
                ClassNode target=null;
                for(var path:files)try(var jar=new java.util.jar.JarFile(path.toFile())) {
                    var entry=jar.getJarEntry(pair.getValue()+".class");if(entry==null)continue;
                    target=new ClassNode();try(var input=jar.getInputStream(entry)){new org.objectweb.asm.ClassReader(input).accept(target,0);}break;
                }
                if(target==null){
                    if (!legacy) throw new AssertionError("Missing selected Neo host class: " + pair.getValue());
                    System.out.println("SKIPPED: optional legacy host absent "+pair.getValue());continue;
                }
                var mixin=new ClassNode();
                try(var input=OptionalMixinContractsTest.class.getClassLoader().getResourceAsStream(
                        "com/chi__you/cuisinejournal/mixin/production/"+pair.getKey()+".class")) {
                    new org.objectweb.asm.ClassReader(Objects.requireNonNull(input)).accept(mixin,0);
                }
                String problem=reason(mixin,target);
                if (!legacy && pair.getKey().equals("SiloRetrievalRepairMixin") && problem == null) {
                    for (var m : target.methods) for (var insn : m.instructions.toArray())
                        if (insn instanceof MethodInsnNode call && call.name.equals("tryRemoveItem")) m.instructions.remove(call);
                    check(reason(mixin,target) != null,"silo delivery alone cannot enable the paired repair");
                }
                System.out.println("Checked " + pair.getKey() + ": " + (problem == null ? "accepted" : problem));
                check(legacy?problem!=null:problem==null,"reviewed "+(legacy?"legacy degrades":"current remains enabled")+": "+pair.getKey()+" -> "+problem);
            }
        }
    }
    private static String reason(ClassNode adapter,ClassNode host) {
        return OptionalMixinContracts.incompatibility(adapter,host,name->null);
    }
    private static ClassNode type(String name) { var node=new ClassNode();node.name=name;node.superName="java/lang/Object";return node; }
    private static MethodNode method(String name) {
        var method=new MethodNode(0,name,"()V",null,null);method.instructions.add(new InsnNode(Opcodes.RETURN));return method;
    }
    private static AnnotationNode at(String point,String target) {
        var node=new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/At;");
        node.values=new ArrayList<>(List.of("value",point));
        if(target!=null){node.values.add("target");node.values.add(target);}return node;
    }
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }
}
