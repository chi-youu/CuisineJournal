package com.chi__you.cuisinejournal.tracking;

import com.chi__you.cuisinejournal.compat.OptionalMixinContracts;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.ItemStackHandler;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarFile;

public final class StoveOwnershipTest {
    private static int checks;
    public static final class HandlerStove {
        private final ItemStackHandler items;
        private final int[] cookingProgress,cookingTime;
        public HandlerStove(int count) {items=new ItemStackHandler(count);cookingProgress=new int[count];cookingTime=new int[count];}
        public ItemStackHandler getItems(){return items;}
    }
    public static final class ListStove {
        private final List<ItemStack> items=new ArrayList<>(Collections.nCopies(6,ItemStack.EMPTY));
        public List<ItemStack> getItems(){return items;}
    }
    public static final class EndStove {
        private final ItemStackHandler inventory=new ItemStackHandler(6);
        private final int[] cookingTimes={0,0,0,0,0,10},cookingTimesTotal={10,10,10,10,10,10};
        public ItemStackHandler getInventory(){return inventory;}
    }

    public static void main(String[] args)throws Exception {
        SharedConstants.tryDetectVersion();
        var boot=Bootstrap.class.getDeclaredField("isBootstrapped");boot.setAccessible(true);boot.setBoolean(null,true);BuiltInRegistries.bootStrap();
        for(int count:List.of(6,16)) {
            var stove=new HandlerStove(count);
            var ledger=new ProductionLedger();
            var cook=new UUID(0,1);
            for(int slot=0;slot<count;slot++) {
                stove.items.setStackInSlot(slot,new ItemStack(Items.BEEF));
                stove.cookingTime[slot]=10;
                ledger.syncInput(slot,"minecraft:beef",1,slot==count-1?cook:null);
            }
            stove.cookingProgress[count-1]=10;
            check(StoveWorkstations.slots(stove)==count,"real handler size: "+count);
            check(StoveWorkstations.stack(stove,count-1).is(Items.BEEF),"last cooking position is visible");
            check(StoveWorkstations.stack(stove,count).isEmpty()&&StoveWorkstations.stack(stove,-1).isEmpty(),"out-of-range positions are empty");
            int completed=-1;
            for(int slot=0;slot<StoveWorkstations.slots(stove);slot++)if(StoveWorkstations.ready(stove,slot)){completed=slot;break;}
            check(completed==count-1,"late slot completing first cannot borrow the first identical input");
            var batch=ledger.produce(Map.of(completed,1),"minecraft:cooked_beef",1,"minecraft:campfire_cooking");
            check(batch.contributors().equals(Set.of(cook)),"actual completed slot keeps its own cook");
        }
        var legacy=new ListStove();legacy.items.set(5,new ItemStack(Items.BEEF));
        check(StoveWorkstations.slots(legacy)==6&&StoveWorkstations.stack(legacy,5).is(Items.BEEF),"Nether's Delight list inventory is readable");
        var end=new EndStove();end.inventory.setStackInSlot(5,new ItemStack(Items.BEEF));
        check(StoveWorkstations.slots(end)==6&&StoveWorkstations.stack(end,5).is(Items.BEEF)&&StoveWorkstations.ready(end,5),"Endstone inventory and timer names are supported");
        check(StoveWorkstations.slots(new Object())==0&&!StoveWorkstations.ready(new Object(),0),"unknown layouts do not invent slots or completed food");
        var tracker=own("tracking/ProductionTracker");
        check(calls(tracker,"detectStation","StoveWorkstations","slots"),"runtime detection uses actual inventory size");
        check(calls(tracker,"emitted","StoveWorkstations","ready"),"runtime emission filters unfinished identical ingredients");
        check(!calls(tracker,"beginStoveInput","ProductionTracker","begin")
                &&!calls(tracker,"endStoveInput","ProductionTracker","endOperation"),
                "nested stove input cannot consume another host's menu or block operation");
        check(calls(own("mixin/production/StoveInputMixin"),"cuisinejournal$begin","ProductionTracker","beginStoveInput"),"actual insertion captures multiblock controller inventory");
        installedContracts();
        System.out.println("StoveOwnershipTest: "+checks+" checks passed");
    }
    private static void installedContracts()throws Exception {
        String directory=System.getenv("CUISINEJOURNAL_COMPAT_MODS");
        if(directory==null){System.out.println("SKIPPED: installed stove contracts");return;}
        var classes=new HashMap<String,ClassNode>();
        var targets=List.of(
                "vectorwing/farmersdelight/common/block/entity/AbstractStoveBlockEntity",
                "umpaz/nethersdelight/common/block/entity/AbstractStoveBlockEntity",
                "com/renyigesai/immortalers_delight/api/farmersdelight/AbstractStoveBlockEntity",
                "com/axedgaming/endersdelight/block/entity/EndstoneStoveBlockEntity");
        try(var files=Files.list(Path.of(directory))) {
            for(var file:files.filter(p->p.toString().endsWith(".jar")).toList())try(var jar=new JarFile(file.toFile())) {
                for(String name:targets) {var entry=jar.getJarEntry(name+".class");if(entry!=null)try(var in=jar.getInputStream(entry)){classes.put(name,read(in));}}
            }
        }
        for(int i=0;i<targets.size();i++) {
            var host=classes.get(targets.get(i));
            if(host==null){System.out.println("SKIPPED: absent stove "+targets.get(i));continue;}
            var input=own("mixin/production/"+(i==3?"EndstoneStoveInputMixin":"StoveInputMixin"));
            check(OptionalMixinContracts.incompatibility(input,host,classes::get)==null,"actual insertion ABI: "+host.name);
            var output=own("mixin/production/"+(i==1?"NetherStoveProductionMixin":"ProductionFdCookingMixin"));
            check(OptionalMixinContracts.incompatibility(output,host,classes::get)==null,"actual output ABI: "+host.name);
            check(host.fields.stream().anyMatch(f->f.name.equals(iName(host,"cookingProgress","cookingTimes"))&&f.desc.equals("[I")),"actual completion timer exists: "+host.name);
            check(host.fields.stream().anyMatch(f->f.name.equals(iName(host,"cookingTime","cookingTimesTotal"))&&f.desc.equals("[I")),"actual duration timer exists: "+host.name);
        }
    }
    private static String iName(ClassNode host,String common,String end){return host.name.contains("endersdelight")?end:common;}
    private static boolean calls(ClassNode owner,String method,String target,String name){
        for(var m:owner.methods)if(m.name.equals(method))for(var instruction:m.instructions)if(instruction instanceof MethodInsnNode call&&call.owner.endsWith("/"+target)&&call.name.equals(name))return true;return false;
    }
    private static ClassNode own(String name)throws Exception{try(var in=StoveOwnershipTest.class.getClassLoader().getResourceAsStream("com/chi__you/cuisinejournal/"+name+".class")){return read(Objects.requireNonNull(in));}}
    private static ClassNode read(java.io.InputStream in)throws Exception{var node=new ClassNode();new ClassReader(in).accept(node,0);return node;}
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);checks++;}
}
