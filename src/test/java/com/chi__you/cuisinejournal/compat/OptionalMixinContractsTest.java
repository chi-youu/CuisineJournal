package com.chi__you.cuisinejournal.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import java.util.*;

public final class OptionalMixinContractsTest {
    private record HostContract(String adapter, String host, String method, String descriptor) {}
    private static final String YOUKAI="dev/xkmc/youkaishomecoming/content/pot/";
    private static final String LEVEL="(Lnet/minecraft/world/level/Level;L";
    private static final HostContract WARM=new HostContract("food/BrewinWarmHeartMixin","umpaz/brewinandchewin/common/effect/SweetHeartEffect",
            "m_6742_","(Lnet/minecraft/world/entity/LivingEntity;I)V");
    private static final HostContract KETTLE=new HostContract("production/YoukaiKettleProductionMixin",YOUKAI+"kettle/KettleBlockEntity",
            "finishRecipe",LEVEL+YOUKAI+"kettle/KettleRecipe;)V");
    private static final HostContract FERMENT=new HostContract("production/YoukaiFluidProductionMixin",YOUKAI+"ferment/FermentationTankBlockEntity",
            "finishRecipe",LEVEL+YOUKAI+"ferment/FermentationRecipe;)V");

    public static void main(String[] args) throws Exception {
        var host = type("test/Host");
        var adapter = type("test/Adapter");
        var injection = new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;");
        injection.values = new ArrayList<>(List.of("method",List.of("applyRecipe","applyFlexRecipe"),"remap",false,
                "at",List.of(at("HEAD",null))));
        var handler = new MethodNode(0,"begin","(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V",null,null);
        handler.visibleAnnotations = List.of(injection);adapter.methods.add(handler);
        check(reason(adapter,host) != null, "old pot without apply methods is disabled before injection");
        host.methods.add(method("applyRecipe"));
        check(reason(adapter,host) != null, "applyRecipe alone cannot stand in for the required applyFlexRecipe stage");
        host.methods.add(method("applyFlexRecipe"));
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
        mappedAndTypedHosts();
        installed(System.getenv("CUISINEJOURNAL_COMPAT_MODS"),false);
        installed(System.getenv("CUISINEJOURNAL_LEGACY_MODS"),true);
        System.out.println("OptionalMixinContractsTest: missing methods, invocation drift and matched contracts passed");
    }
    private static void mappedAndTypedHosts() throws Exception {
        var warm=compiled(WARM.adapter);var effect=type(WARM.host);
        effect.methods.add(method("applyEffectTick","(I)V"));
        check(reason(warm,effect)!=null,"same name with wrong descriptor is not a mapped alias");
        var tick=method(WARM.method,WARM.descriptor);effect.methods.add(tick);
        check(reason(warm,effect)==null,"SRG alias alone matches even with an unrelated overload");
        tick.name="applyEffectTick";
        check(reason(warm,effect)==null,"named alias alone matches");
        tick.access=Opcodes.ACC_STATIC;
        check(reason(warm,effect)!=null,"a present alias still needs a compatible callback");
        tick.access=0;effect.methods.add(method(WARM.method,WARM.descriptor));
        check(reason(warm,effect)!=null,"ambiguous mapped aliases do not install two effect hooks");
        for(var contract:List.of(KETTLE,FERMENT)) {
            var hook=compiled(contract.adapter);var host=type(contract.host);
            var target=hook.invisibleAnnotations.stream().filter(annotation->annotation.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;"))
                    .findFirst().orElseThrow();
            check(List.of(contract.host.replace('/','.')).equals(target.values.get(target.values.indexOf("targets")+1)),
                    "fluid adapter must target only "+contract.host);
            var bridge=method(contract.method,LEVEL+"dev/xkmc/l2library/serial/recipe/BaseRecipe;)V");
            bridge.access=Opcodes.ACC_BRIDGE|Opcodes.ACC_SYNTHETIC;host.methods.add(bridge);
            host.methods.add(method(contract.method,(contract==KETTLE?FERMENT:KETTLE).descriptor));
            check(reason(hook,host)!=null,"bridge and other device signature cannot satisfy "+contract.host);
            var finish=method(contract.method,contract.descriptor);host.methods.add(finish);
            check(reason(hook,host)==null,"concrete recipe accepted on "+contract.host);
            finish.instructions.clear();finish.instructions.add(new InsnNode(Opcodes.ACONST_NULL));finish.instructions.add(new InsnNode(Opcodes.ATHROW));
            check(reason(hook,host)!=null,"entry alone cannot satisfy the required RETURN on "+contract.host);
        }
        System.out.println("PASS synthetic: SRG/named aliases, missing/wrong/ambiguous aliases, independent required stages, typed Youkai hosts and paired returns");
    }
    private static ClassNode compiled(String adapter) throws Exception {
        var node=new ClassNode();
        try(var input=OptionalMixinContractsTest.class.getClassLoader().getResourceAsStream("com/chi__you/cuisinejournal/mixin/"+adapter+".class")) {
            new org.objectweb.asm.ClassReader(Objects.requireNonNull(input,adapter)).accept(node,0);
        }
        return node;
    }
    private static void installed(String directory,boolean legacy) throws Exception {
        if(directory==null){System.out.println("SKIPPED: "+(legacy?"legacy":"current")+" installed optional contract checks");return;}
        var pairs=new LinkedHashMap<>(Map.of(
                "production/KaleidoscopeReadyMixin","com/github/ysbbbbbb/kaleidoscopecookery/blockentity/kitchen/PotBlockEntity",
                "production/HotSpringProductionMixin","com/renyigesai/immortalers_delight/fluid/HotSpringFluidsBlock"));
        var exact=List.of(WARM,KETTLE,FERMENT);
        if(!legacy) for(var contract:exact)pairs.put(contract.adapter,contract.host);
        System.out.println("Installed "+(legacy?"legacy":"current")+" contract checks: "+directory);
        try(var paths=java.nio.file.Files.list(java.nio.file.Path.of(directory))) {
            var files=paths.filter(path->path.toString().endsWith(".jar")).toList();
            for(var pair:pairs.entrySet()) {
                ClassNode target=null;String source=null;
                for(var path:files)try(var jar=new java.util.jar.JarFile(path.toFile())) {
                    var entry=jar.getJarEntry(pair.getValue()+".class");if(entry==null)continue;
                    target=new ClassNode();try(var input=jar.getInputStream(entry)){new org.objectweb.asm.ClassReader(input).accept(target,0);}
                    source=path.getFileName().toString();break;
                }
                if(target==null){System.out.println("SKIPPED: optional host absent "+pair.getValue());continue;}
                var mixin=compiled(pair.getKey());
                String problem=reason(mixin,target);
                check(legacy?problem!=null:problem==null,"reviewed "+(legacy?"legacy degrades":"current remains enabled")+": "+pair.getKey()+" -> "+problem);
                System.out.println("PASS "+source+" : "+pair.getKey()+" -> "+(problem==null?"accepted":problem));
                for(var contract:exact)if(contract.adapter.equals(pair.getKey())) {
                    boolean fluid=contract!=WARM;
                    if(fluid)checkFluidGroup(contract,target,true);
                    var concrete=target.methods.stream().filter(method->method.desc.equals(contract.descriptor)
                            &&(method.name.equals(contract.method)||contract==WARM&&method.name.equals("applyEffectTick"))).findFirst().orElseThrow();
                    target.methods.remove(concrete);
                    var missing=reason(mixin,target);
                    check(missing!=null&&missing.contains(concrete.name+concrete.desc),"reject missing concrete method: "+missing);
                    if(fluid)checkFluidGroup(contract,target,false);
                    System.out.println("PASS in-memory removal from "+source+" : "+pair.getKey()+" -> "+missing);
                }
            }
        }
    }
    private static void checkFluidGroup(HostContract contract,ClassNode target,boolean supported) {
        String host=contract.host.replace('/','.');String prefix="com.chi__you.cuisinejournal.mixin.";
        var plugin=new CuisineMixinPlugin(ignored->List.of(),name->host.equals(name)?target:null);
        check(plugin.shouldApplyMixin(host,prefix+"production.FluidStationOwnershipMixin"),"inventory companion must independently match "+host);
        check(plugin.shouldApplyMixin(host,prefix+contract.adapter.replace('/','.'))==supported,"production hook selection on "+host);
        var own=new HashSet<>(Set.of(host));plugin.acceptTargets(own,Set.of());
        check(own.contains(host)==supported,"host group must follow its exact production recipe: "+host);
        System.out.println("PASS group with inventory companion: "+host+" -> "+(supported?"retained":"disabled"));
    }
    private static String reason(ClassNode adapter,ClassNode host) {
        return OptionalMixinContracts.incompatibility(adapter,host,name->null);
    }
    private static ClassNode type(String name) { var node=new ClassNode();node.name=name;node.superName="java/lang/Object";return node; }
    private static MethodNode method(String name) {
        return method(name,"()V");
    }
    private static MethodNode method(String name,String descriptor) {
        var method=new MethodNode(0,name,descriptor,null,null);method.instructions.add(new InsnNode(Opcodes.RETURN));return method;
    }
    private static AnnotationNode at(String point,String target) {
        var node=new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/At;");
        node.values=new ArrayList<>(List.of("value",point));
        if(target!=null){node.values.add("target");node.values.add(target);}return node;
    }
    private static void check(boolean value,String message) { if(!value)throw new AssertionError(message); }
}
