package com.chi__you.cuisinejournal.skills;

import com.google.gson.JsonParser;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarFile;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Executes original CJ callbacks and published Thirst redirect bodies with test-only entity/capability adapters. */
public final class SaturatedHealingTest {
    private static int checks, ids;
    private static final String ROOT="com/chi__you/cuisinejournal/";
    public static final class Capability {}
    public static final class LazyCapability {
        final Object value;
        LazyCapability(Object value){this.value=value;}
        public boolean isPresent(){return value!=null;}
        public Object orElse(Object other){return value==null?other:value;}
    }
    public interface ThirstView { int getThirst(); void setJustHealed(); }
    public static final class Thirst implements ThirstView {
        int water=20, healed;
        boolean enabled=true;
        public boolean enabled(){return enabled;}
        public int thirst(){return water;}
        public int getThirst(){return water;}
        public void setJustHealed(){healed++;}
    }
    public static final class Flag { public Object get(){return Config.halts;} }
    public static final class Config {
        public static final Flag DEHYDRATION_HALTS_HEALTH_REGEN=new Flag();
        static boolean halts=true;
    }
    public static final class Caps20 { public static final Capability PLAYER_THIRST=new Capability(); }
    public static final class Caps21 { public static final java.util.function.Supplier<Object> PLAYER_THIRST=()->null; }
    public static class Food {
        float saturation=3, exhaustion;
        public float getSaturationLevel(){return saturation;}
        public float m_38722_(){return saturation;}
        public void addExhaustion(float n){exhaustion+=n;}
        public void m_38703_(float n){addExhaustion(n);}
    }
    public static class Cook {
        final Thirst thirst=new Thirst();
        Food food=new Food();
        float total, multiplier=2;
        int calls;
        boolean capability=true, ill;
        public Food getFoodData(){return food;}
        public Food m_36324_(){return food;}
        public LazyCapability getCapability(Capability key){return new LazyCapability(capability?thirst:null);}
        public Object getData(java.util.function.Supplier<?> key){return thirst;}
        public float adjust(float amount){return amount;}
        public void heal(float amount){total+=adjust(amount);calls++;}
        public void m_5634_(float amount){heal(amount);}
    }
    public static final class Nutrition { public static float recovery(Cook cook){return cook.multiplier;} }
    public static final class TakenConfig {
        static final TakenConfig INSTANCE=new TakenConfig();
        public boolean dehydrationHaltsHealthRegen=true;
        public int foodHealMinThirstPercent=50;
        public static TakenConfig get(){return INSTANCE;}
    }
    public static final class TakenManager { public static Thirst get(Cook cook){return cook.thirst;} }
    public static final class TakenEffects { public static final Object UPSET_STOMACH=new Object(); }
    public static final class TakenVanilla { public static boolean hasEffect(Cook cook,Object effect){return cook.ill;} }

    public static void main(String[] args)throws Exception {
        var food=read(ROOT+"mixin/food/FoodDataMixin");var heal=read(ROOT+"mixin/food/SaturatedHealingMixin");
        contracts(food,heal);
        var node=fresh("Callbacks",Cook.class);
        food.methods.stream().filter(m->m.name.equals("cuisinejournal$healingScope")||m.name.equals("cuisinejournal$markSaturatedHealing")||m.name.startsWith("lambda$cuisinejournal$healingScope$")).forEach(node.methods::add);
        node.methods.add(heal.methods.stream().filter(m->m.name.equals("cuisinejournal$saturatedHealing")).findFirst().orElseThrow());
        var adjust=new MethodNode(Opcodes.ACC_PUBLIC,"adjust","(F)F",null,null);
        adjust.instructions.add(new VarInsnNode(Opcodes.ALOAD,0));adjust.instructions.add(new VarInsnNode(Opcodes.FLOAD,1));
        adjust.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL,node.name,"cuisinejournal$saturatedHealing","(F)F",false));adjust.instructions.add(new InsnNode(Opcodes.FRETURN));node.methods.add(adjust);
        var map=new HashMap<String,String>();map.put(food.name,node.name);map.put(heal.name,node.name);
        map.put("net/minecraft/world/entity/player/Player",Type.getInternalName(Cook.class));map.put(ROOT+"skills/VanillaSkillNutrition",Type.getInternalName(Nutrition.class));
        var type=define(node,map);var cook=(Cook)type.getConstructor().newInstance();
        var wrapper=type.getDeclaredMethod("cuisinejournal$healingScope",Cook.class,Operation.class);wrapper.setAccessible(true);
        var marker=type.getDeclaredMethod("cuisinejournal$markSaturatedHealing",Cook.class,CallbackInfo.class);marker.setAccessible(true);
        tick(wrapper,marker,cook,true,()->{cook.heal(.5F);cook.heal(1);});close(2,cook.total,"saturated multiplier applies once");
        cook.total=0;tick(wrapper,marker,cook,false,()->cook.heal(1));close(1,cook.total,"hunger-only heal unchanged");
        cook.total=0;cook.heal(1);close(1,cook.total,"potion and other external healing unchanged");
        var other=(Cook)type.getConstructor().newInstance();cook.total=0;
        tick(wrapper,marker,cook,true,()->{other.heal(1);cook.heal(.5F);});close(1,other.total,"other entity is not scaled");close(1,cook.total,"owner retains bonus");
        cook.total=0;tick(wrapper,marker,cook,true,()->{});cook.heal(1);close(1,cook.total,"blocked heal cannot leak bonus");
        boolean threw=false;try{tick(wrapper,marker,cook,true,()->{throw new IllegalStateException("host failure");});}catch(IllegalStateException expected){threw=true;}
        check(threw&&!SaturatedHealingScope.claim(cook),"exception propagated and scope cleared");
        SaturatedHealingScope.during(cook,()->{SaturatedHealingScope.mark(cook);SaturatedHealingScope.during(other,()->check(!SaturatedHealingScope.claim(cook),"nested isolation"));check(SaturatedHealingScope.claim(cook),"outer restored");});
        check(!SaturatedHealingScope.claim(cook),"scope drained");
        String path=System.getenv("CUISINEJOURNAL_THIRST_JAR");
        if(path==null)System.out.println("SKIPPED: real Thirst redirect bodies (CUISINEJOURNAL_THIRST_JAR unset)");else installed(path,type,wrapper,marker);
        String taken=System.getenv("CUISINEJOURNAL_THIRST_TAKEN2_JAR");
        if(taken==null)System.out.println("SKIPPED: real ThirstWasTaken2 bodies (CUISINEJOURNAL_THIRST_TAKEN2_JAR unset)");else taken2(taken,type,wrapper,marker);
        System.out.println("SaturatedHealingTest: "+checks+" checks passed");
    }
    private static void contracts(ClassNode food,ClassNode heal)throws Exception {
        var wrapper=food.methods.stream().filter(m->m.name.equals("cuisinejournal$healingScope")).findFirst().orElseThrow();
        check(annotations(wrapper).stream().anyMatch(a->a.desc.endsWith("/WrapMethod;")&&value(a,"method").toString().contains("tick")),"whole tick is scoped");
        var marker=food.methods.stream().filter(m->m.name.equals("cuisinejournal$markSaturatedHealing")).findFirst().orElseThrow();
        var inject=annotations(marker).stream().filter(a->a.desc.endsWith("/Inject;")).findFirst().orElseThrow();
        var at=(AnnotationNode)((List<?>)value(inject,"at")).get(0);
        check(value(at,"target").equals("Lnet/minecraft/world/entity/player/Player;heal(F)V")&&Integer.valueOf(0).equals(value(at,"ordinal")),"only saturated branch marked");
        check(marker.desc.equals("(Lnet/minecraft/world/entity/player/Player;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V"),"marker uses tick parameters, not changed invocation indices");
        for(var method:food.methods)for(var a:annotations(method))if(a.desc.endsWith("/ModifyArg;"))check(!value(a,"method").toString().contains("tick"),"no typed ModifyArg on redirected healing");
        var gate=heal.methods.stream().filter(m->m.name.equals("cuisinejournal$saturatedHealing")).findFirst().orElseThrow();
        check(annotations(gate).stream().anyMatch(a->a.desc.endsWith("/ModifyVariable;")&&value(a,"method").toString().contains("heal(F)V")&&Boolean.TRUE.equals(value(a,"argsOnly"))),"actual heal argument receives bonus");
        var config=JsonParser.parseString(Files.readString(Path.of(System.getProperty("cuisinejournal.projectRoot","."),"src/main/resources/mixins.cuisinejournal.json"))).getAsJsonObject();
        check(config.getAsJsonArray("mixins").asList().stream().anyMatch(v->v.getAsString().equals("food.SaturatedHealingMixin")),"mandatory heal hook registered");
    }
    private static void installed(String file,Class<?> players,Method wrapper,Method marker)throws Exception {
        var host=new ClassNode();try(var jar=new JarFile(file);var input=jar.getInputStream(Objects.requireNonNull(jar.getJarEntry("cn/mlus/thirst/foundation/mixin/MixinFoodData.class")))){new ClassReader(input).accept(host,0);}
        var node=fresh("Thirst",Food.class);node.fields.addAll(host.fields);host.methods.stream().filter(m->m.name.equals("healWithSaturation")||m.name.equals("healWithHunger")).forEach(node.methods::add);
        var source=node.methods.stream().filter(m->m.name.equals("healWithSaturation")).findFirst().orElseThrow();
        var redirect=annotations(source).stream().filter(a->a.desc.endsWith("/Redirect;")).findFirst().orElseThrow();
        Object rawAt=value(redirect,"at");
        var at=rawAt instanceof AnnotationNode annotation?annotation:(AnnotationNode)((List<?>)rawAt).get(0);
        check(Integer.valueOf(0).equals(value(at,"ordinal"))&&source.desc.equals("(Lnet/minecraft/world/entity/player/Player;F)V"),"published host redirects saturated heal");
        check(Type.getArgumentTypes(source.desc)[0].getSort()==Type.OBJECT,"old index zero is Player, not float");
        var map=new HashMap<String,String>();map.put(host.name,node.name);
        map.put("net/minecraft/world/entity/player/Player",Type.getInternalName(Cook.class));map.put("net/minecraft/world/food/FoodData",Type.getInternalName(Food.class));
        map.put("cn/mlus/thirst/foundation/common/capability/IThirst",Type.getInternalName(ThirstView.class));map.put("cn/mlus/thirst/foundation/config/CommonConfig",Type.getInternalName(Config.class));
        map.put("cn/mlus/thirst/foundation/common/capability/ModCapabilities",Type.getInternalName(Caps20.class));map.put("cn/mlus/thirst/foundation/common/capability/ModAttachment",Type.getInternalName(Caps21.class));
        map.put("net/minecraftforge/common/capabilities/Capability",Type.getInternalName(Capability.class));map.put("net/minecraftforge/common/util/LazyOptional",Type.getInternalName(LazyCapability.class));
        map.put("net/minecraftforge/common/ForgeConfigSpec$ConfigValue",Type.getInternalName(Flag.class));map.put("net/neoforged/neoforge/common/ModConfigSpec$ConfigValue",Type.getInternalName(Flag.class));
        var type=define(node,map);var saturated=type.getDeclaredMethod("healWithSaturation",Cook.class,float.class);saturated.setAccessible(true);var hungry=type.getDeclaredMethod("healWithHunger",Cook.class,float.class);hungry.setAccessible(true);
        var cook=(Cook)players.getConstructor().newInstance();cook.food=(Food)type.getConstructor().newInstance();cook.multiplier=1.5F;
        redirected(wrapper,marker,cook,true,saturated);close(.75F,cook.total,"recomputed saturation/6 gets final 1.5x, not discarded original argument");check(cook.thirst.healed==1,"host side effect retained");
        cook.total=0;cook.thirst.water=18;cook.multiplier=2;for(int i=0;i<8;i++)redirected(wrapper,marker,cook,true,saturated);
        close(0,cook.total,"dry player gets no healing or bonus");close(-24,cook.food.exhaustion,"host exhaustion refunds unchanged");cook.heal(1);close(1,cook.total,"dry attempt does not leak bonus");
        cook.total=0;cook.food=(Food)type.getConstructor().newInstance();cook.thirst.water=19;for(int i=0;i<7;i++)redirected(wrapper,marker,cook,true,saturated);close(0,cook.total,"nineteen water still waits seven attempts");
        redirected(wrapper,marker,cook,true,saturated);close(1,cook.total,"eighth attempt applies multiplier");redirected(wrapper,marker,cook,true,saturated);close(1,cook.total,"host timer resets");
        cook.total=0;redirected(wrapper,marker,cook,false,hungry);close(1,cook.total,"hungry host heal is not saturation-scaled");cook.total=0;cook.thirst.water=18;redirected(wrapper,marker,cook,false,hungry);close(0,cook.total,"dry hunger heal still blocked");
        Config.halts=false;try{redirected(wrapper,marker,cook,true,saturated);close(1,cook.total,"host restriction setting remains authoritative");}finally{Config.halts=true;}
    }
    private static void taken2(String file,Class<?> players,Method wrapper,Method marker)throws Exception {
        ClassNode host=new ClassNode(),gate=new ClassNode();
        try(var jar=new JarFile(file)){
            try(var in=jar.getInputStream(Objects.requireNonNull(jar.getJarEntry("com/thirstwastaken2/mixin/FoodDataMixin.class")))){new ClassReader(in).accept(host,0);}
            try(var in=jar.getInputStream(Objects.requireNonNull(jar.getJarEntry("com/thirstwastaken2/data/HealthRegen.class")))){new ClassReader(in).accept(gate,0);}
        }
        var map=new HashMap<String,String>();
        map.put("net/minecraft/world/entity/player/Player",Type.getInternalName(Cook.class));
        map.put("net/minecraft/world/entity/LivingEntity",Type.getInternalName(Cook.class));
        map.put("net/minecraft/core/Holder","java/lang/Object");
        map.put("com/thirstwastaken2/config/ThirstConfig",Type.getInternalName(TakenConfig.class));
        map.put("com/thirstwastaken2/data/ThirstManager",Type.getInternalName(TakenManager.class));
        map.put("com/thirstwastaken2/data/ThirstData",Type.getInternalName(Thirst.class));
        map.put("com/thirstwastaken2/effect/ThirstEffects",Type.getInternalName(TakenEffects.class));
        map.put("com/thirstwastaken2/platform/Vanilla",Type.getInternalName(TakenVanilla.class));
        var gateNode=fresh("TakenGate",Object.class);
        gate.methods.stream().filter(m->m.name.equals("blocksFoodHeal")||m.name.equals("ill")).forEach(gateNode.methods::add);
        map.put(gate.name,gateNode.name);var gateClass=define(gateNode,map);
        var node=fresh("TakenFood",Food.class);map.put(host.name,node.name);
        host.methods.stream().filter(m->m.name.equals("thirst$healWithSaturation")||m.name.equals("thirst$healWithHunger")).forEach(node.methods::add);
        var source=node.methods.stream().filter(m->m.name.equals("thirst$healWithSaturation")).findFirst().orElseThrow();
        var redirect=annotations(source).stream().filter(a->a.desc.endsWith("/Redirect;")).findFirst().orElseThrow();
        var raw=value(redirect,"at");var at=raw instanceof AnnotationNode a?a:(AnnotationNode)((List<?>)raw).get(0);
        check(Integer.valueOf(0).equals(value(at,"ordinal")),"Taken2 actual saturated Redirect is ordinal zero");
        var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);node.accept(new ClassRemapper(writer,new SimpleRemapper(map)));byte[] bytes=writer.toByteArray();
        class Loader extends ClassLoader {Loader(){super(gateClass.getClassLoader());}Class<?> load(){return defineClass(node.name.replace('/','.'),bytes,0,bytes.length);}}
        var type=new Loader().load();var saturated=type.getDeclaredMethod("thirst$healWithSaturation",Cook.class,float.class);saturated.setAccessible(true);
        var hungry=type.getDeclaredMethod("thirst$healWithHunger",Cook.class,float.class);hungry.setAccessible(true);
        var cook=(Cook)players.getConstructor().newInstance();cook.food=(Food)type.getConstructor().newInstance();cook.multiplier=1.5F;
        takenRedirect(wrapper,marker,cook,true,saturated);close(.75F,cook.total,"Taken2 preserves supplied heal amount and CJ saturated multiplier");
        cook.total=0;cook.thirst.water=9;
        takenRedirect(wrapper,marker,cook,true,saturated);close(0,cook.total,"Taken2 actual configured water threshold blocks saturated heal");
        close(-3,cook.food.exhaustion,"Taken2 native saturation exhaustion refund preserved");
        cook.heal(1);close(1,cook.total,"Taken2 blocked heal cannot leak bonus outside tick");
        cook.total=0;cook.thirst.water=10;
        takenRedirect(wrapper,marker,cook,true,saturated);close(.75F,cook.total,"Taken2 exact threshold allows heal");
        cook.total=0;cook.ill=true;
        takenRedirect(wrapper,marker,cook,true,saturated);close(0,cook.total,"Taken2 native upset-stomach gate preserved");
        cook.ill=false;cook.thirst.water=9;cook.food.exhaustion=0;
        takenRedirect(wrapper,marker,cook,false,hungry);close(0,cook.total,"Taken2 hungry heal is also blocked by water gate");
        close(-6,cook.food.exhaustion,"Taken2 hungry exhaustion refund preserved");
        cook.thirst.water=20;takenRedirect(wrapper,marker,cook,false,hungry);close(.5F,cook.total,"Taken2 hungry healing never gets saturated bonus");
        cook.total=0;cook.thirst.water=0;TakenConfig.INSTANCE.dehydrationHaltsHealthRegen=false;
        try{takenRedirect(wrapper,marker,cook,true,saturated);close(.75F,cook.total,"Taken2 disabled water restriction respected");}
        finally{TakenConfig.INSTANCE.dehydrationHaltsHealthRegen=true;}
        cook.total=0;cook.thirst.enabled=false;
        takenRedirect(wrapper,marker,cook,true,saturated);close(.75F,cook.total,"Taken2 per-player disabled thirst respected");
        System.out.println("ThirstWasTaken2: executed actual redirect and HealthRegen gate bytecode with test entity/config/data adapters");
    }
    private static void takenRedirect(Method wrapper,Method marker,Cook cook,boolean mark,Method host)throws Exception {tick(wrapper,marker,cook,mark,()->{try{host.invoke(cook.food,cook,.5F);}catch(ReflectiveOperationException e){throw new AssertionError(e);}});}
    private static void redirected(Method wrapper,Method marker,Cook cook,boolean mark,Method host)throws Exception {tick(wrapper,marker,cook,mark,()->{try{host.invoke(cook.food,cook,999F);}catch(ReflectiveOperationException e){throw new AssertionError(e);}});}
    private static void tick(Method wrapper,Method marker,Cook cook,boolean mark,Runnable body)throws Exception {
        try{wrapper.invoke(cook,cook,(Operation<Void>)args->{check(args.length==1&&args[0]==cook,"original tick arguments preserved");
            if(mark)try{marker.invoke(cook,cook,new CallbackInfo("tick",false));}catch(ReflectiveOperationException e){throw new AssertionError(e);}
            body.run();return null;});}
        catch(InvocationTargetException e){if(e.getCause() instanceof RuntimeException r)throw r;throw e;}
    }
    private static ClassNode fresh(String suffix,Class<?> parent){
        var node=new ClassNode();node.version=Opcodes.V17;node.access=Opcodes.ACC_PUBLIC;node.name=ROOT+"testing/Healing"+suffix+(++ids);node.superName=Type.getInternalName(parent);
        var ctor=new MethodNode(Opcodes.ACC_PUBLIC,"<init>","()V",null,null);ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD,0));ctor.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL,node.superName,"<init>","()V",false));ctor.instructions.add(new InsnNode(Opcodes.RETURN));node.methods.add(ctor);return node;
    }
    private static Class<?> define(ClassNode node,Map<String,String> map){
        var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);node.accept(new ClassRemapper(writer,new SimpleRemapper(map)));byte[] bytes=writer.toByteArray();
        class Loader extends ClassLoader {Loader(){super(SaturatedHealingTest.class.getClassLoader());}Class<?> load(){return defineClass(node.name.replace('/','.'),bytes,0,bytes.length);}}return new Loader().load();
    }
    private static ClassNode read(String name)throws Exception {var n=new ClassNode();try(var input=SaturatedHealingTest.class.getClassLoader().getResourceAsStream(name+".class")){new ClassReader(Objects.requireNonNull(input)).accept(n,0);}return n;}
    private static List<AnnotationNode> annotations(MethodNode m){var a=new ArrayList<AnnotationNode>();if(m.visibleAnnotations!=null)a.addAll(m.visibleAnnotations);if(m.invisibleAnnotations!=null)a.addAll(m.invisibleAnnotations);return a;}
    private static Object value(AnnotationNode a,String key){int i=a.values.indexOf(key);return i<0?null:a.values.get(i+1);}
    private static void check(boolean valid,String reason){if(!valid)throw new AssertionError(reason);checks++;}
    private static void close(float expected,float actual,String reason){check(Math.abs(expected-actual)<.0001F,reason+": "+actual+" != "+expected);}
}
