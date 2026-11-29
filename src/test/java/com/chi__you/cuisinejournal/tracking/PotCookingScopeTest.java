package com.chi__you.cuisinejournal.tracking;

import com.chi__you.cuisinejournal.compat.OptionalMixinContracts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarFile;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;

/** Executes the compiled wrapper without a game, with bookkeeping replaced by an observable ledger. */
public final class PotCookingScopeTest {
    private static int checks,begins,ends;
    private static ProductionLedger ledger;
    private static boolean consumed;
    private static final UUID COOK=new UUID(0,71);
    public static void begin(Object owner){
        begins++;consumed=false;ledger=new ProductionLedger();
        ledger.syncInput(0,"minecraft:carrot|",1,COOK);
        ledger.syncInput(1,"farmersdelight:cabbage_leaf|",1,COOK);
    }
    public static void end(Object owner){
        ends++;
        if(consumed)ledger.append(6,ledger.produce(Map.of(0,1,1,1),"farmersdelight:cabbage_rolls|",1,"farmersdelight:cooking"));
    }
    public static void main(String[] args)throws Exception{
        String original="com/chi__you/cuisinejournal/mixin/production/ProductionPotMixin";
        String fixture="com/chi__you/cuisinejournal/tracking/PotWrapperFixture";
        ClassNode source=readOwn(original);
        var wrapper=source.methods.stream().filter(m->m.name.equals("cuisinejournal$cook")).findFirst().orElseThrow();
        check(wrapper.visibleAnnotations.stream().anyMatch(a->a.desc.endsWith("/WrapMethod;")),"complete method, not only original return instructions, is wrapped");
        check(source.methods.stream().filter(m->m.name.equals("cuisinejournal$begin")||m.name.equals("cuisinejournal$end")).count()==0,
                "old process HEAD/RETURN observers cannot create duplicate batches");
        var injector=readOwn("com/llamalad7/mixinextras/injector/wrapmethod/WrapMethodInjector");
        check(injector.methods.stream().flatMap(m->java.util.stream.StreamSupport.stream(m.instructions.spliterator(),false))
                .anyMatch(i->i instanceof MethodInsnNode call&&call.name.equals("checkCoerce")),
                "actual MixinExtras version supports optional-host coerced method arguments");
        var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        var remapper=new Remapper(){
            @Override public String map(String type){
                if(type.equals(original))return fixture;
                if(type.equals("net/minecraft/world/level/block/entity/BlockEntity"))return "java/lang/Object";
                if(type.equals("com/chi__you/cuisinejournal/tracking/ProductionTracker"))return Type.getInternalName(PotCookingScopeTest.class);
                return type;
            }
            @Override public String mapMethodName(String owner,String name,String desc){
                if(owner.equals("com/chi__you/cuisinejournal/tracking/ProductionTracker")){
                    if(name.equals("beginCooking"))return "begin";
                    if(name.equals("endCooking"))return "end";
                }
                return name;
            }
        };
        var minimal=new ClassNode();minimal.version=Opcodes.V17;minimal.access=Opcodes.ACC_PUBLIC;
        minimal.name=source.name;minimal.superName="java/lang/Object";
        minimal.methods.add(source.methods.stream().filter(m->m.name.equals("<init>")).findFirst().orElseThrow());
        minimal.methods.add(wrapper);minimal.accept(new ClassRemapper(writer,remapper));
        var loader=new ClassLoader(PotCookingScopeTest.class.getClassLoader()){
            Class<?> define(){byte[] bytes=writer.toByteArray();return defineClass(fixture.replace('/','.'),bytes,0,bytes.length);}
        };
        var type=loader.define();Object instance=type.getConstructor().newInstance();
        var call=type.getDeclaredMethod("cuisinejournal$cook",Object.class,Object.class,Operation.class);call.setAccessible(true);
        Object recipe=new Object(),pot=new Object();
        for(boolean completes:List.of(false,true)){
            begins=ends=0;int[] calls={0};
            Operation<Boolean> nativeCall=values->{
                calls[0]++;check(values[0]==recipe&&values[1]==pot,"native recipe and pot arguments preserved");
                consumed=completes;return completes;
            };
            check(call.invoke(instance,recipe,pot,nativeCall).equals(completes),"native early/normal return value preserved");
            check(calls[0]==1&&begins==1&&ends==1,"exactly one native call and one balanced record scope");
            check(completes?ledger.peek(6).belongsTo(COOK):ledger.peek(6)==null,"only actual input loss creates an owned cooking batch");
        }
        begins=ends=0;var failure=new IllegalArgumentException("native fixture failure");
        boolean propagated=false;
        try{call.invoke(instance,recipe,pot,(Operation<Boolean>)values->{throw failure;});}
        catch(InvocationTargetException wrapped){propagated=wrapped.getCause()==failure;}
        check(propagated&&begins==1&&ends==1&&ledger.peek(6)==null,"native exceptions propagate while cleanup still runs without false output");
        installedContract(source);
        System.out.println("PotCookingScopeTest: "+checks+" checks passed");
    }
    private static void installedContract(ClassNode adapter)throws Exception{
        String directory=System.getenv("CUISINEJOURNAL_POT_MODS");
        if(directory==null){System.out.println("SKIPPED: actual Autochefs early return; set CUISINEJOURNAL_POT_MODS");return;}
        ClassNode host=null,foreign=null;
        try(var files=Files.list(Path.of(directory))){
            for(var path:files.filter(p->p.toString().endsWith(".jar")).toList())try(var jar=new JarFile(path.toFile())){
                var entry=jar.getJarEntry("vectorwing/farmersdelight/common/block/entity/CookingPotBlockEntity.class");
                if(entry!=null)try(var input=jar.getInputStream(entry)){host=read(input);}
                entry=jar.getJarEntry("snownee/autochefsdelight/mixin/CookingPotBlockEntityMixin.class");
                if(entry!=null)try(var input=jar.getInputStream(entry)){foreign=read(input);}
            }
        }
        check(host!=null&&foreign!=null,"actual reported cooking-pot and Autochefs versions located");
        check(OptionalMixinContracts.incompatibility(adapter,host,name->null)==null,"coerced method wrapper matches actual host signature");
        var cooking=host.methods.stream().filter(m->m.name.equals("processCooking")).findFirst().orElseThrow();
        String descriptor=cooking.desc;cooking.desc="()Z";
        check(OptionalMixinContracts.incompatibility(adapter,host,name->null)!=null,"changed optional host arguments reject the complete wrapper");
        cooking.desc=descriptor;
        var injected=foreign.methods.stream().filter(m->m.name.equals("processCooking")).findFirst().orElseThrow();
        boolean shrink=false,cancel=false;
        for(var instruction:injected.instructions)if(instruction instanceof MethodInsnNode invocation){
            if(invocation.owner.equals("net/minecraft/world/item/ItemStack")&&invocation.name.equals("m_41774_"))shrink=true;
            if(invocation.name.equals("setReturnValue"))cancel=true;
        }
        check(shrink&&cancel,"actual Autochefs consumes ingredients then introduces a cancellation return missed by native RETURN observation");
    }
    private static ClassNode readOwn(String name)throws Exception{
        try(var input=PotCookingScopeTest.class.getClassLoader().getResourceAsStream(name+".class")){return read(Objects.requireNonNull(input));}
    }
    private static ClassNode read(java.io.InputStream input)throws Exception{var node=new ClassNode();new ClassReader(input).accept(node,0);return node;}
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);checks++;}
}
