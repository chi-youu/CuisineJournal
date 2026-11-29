package com.chi__you.cuisinejournal.tracking;

import com.chi__you.cuisinejournal.data.StackData;
import com.chi__you.cuisinejournal.food.IngredientProvenance;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class LetsDoStationPortTest {
    private static int checks;
    private static final class Host {
        private final List<ItemStack> ingredients=new ArrayList<>();
        private ItemStack result=ItemStack.EMPTY;
        private Object consistency;
        private int jarsLeft;
        private ItemStack milk=ItemStack.EMPTY;
        private int milkCount;
        private ItemStack rennet=ItemStack.EMPTY;
        private int resultCount;
    }
    private static final class TimerHost extends net.minecraft.world.level.block.entity.BlockEntity {
        private final int[] times={199,200,40,90,15};
        private final int[] totals={200,201,100,100,20};
        private TimerHost(){super(net.minecraft.world.level.block.entity.BlockEntityType.CHEST,net.minecraft.core.BlockPos.ZERO,net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());}
    }
    public static void main(String[] args) throws Exception {
        var jam=LetsDoStations.find("net.satisfy.bakery.core.block.entity.SmallCookingPotBlockEntity");
        check(jam.method().id().toString().equals("bakery:jam_cooking"),"native jam recipe identity");
        check(java.util.Arrays.equals(jam.inputs(),new int[]{0,1,2,3})&&jam.outputs()[0]==4,"four actual ingredients, separate virtual jars");
        var cauldron=LetsDoStations.find("net.satisfy.meadow.core.block.entity.CookingCauldronBlockEntity");
        check(java.util.Arrays.equals(cauldron.inputs(),new int[]{0,1,2,3})&&cauldron.outputs()[0]==4,"new cauldron input/output layout");
        Host host=new Host();host.ingredients.add(new ItemStack(Items.APPLE));host.result=new ItemStack(Items.BREAD,3);
        check(LetsDoStations.virtual("bakery:jam_cooking",host,0).is(Items.APPLE),"actual jam ingredient");
        check(LetsDoStations.virtual("bakery:jam_cooking",host,3).isEmpty(),"unused ingredient absent");
        check(LetsDoStations.virtual("bakery:jam_cooking",host,4).isEmpty(),"recipe preview is not completed output");
        host.consistency=new Object();host.jarsLeft=4;
        check(LetsDoStations.virtual("bakery:jam_cooking",host,4).getCount()==4,"native consistency bonus controls total jars");
        check(host.result.getCount()==3,"snapshot leaves native template count untouched");
        host.jarsLeft=0;check(LetsDoStations.virtual("bakery:jam_cooking",host,4).isEmpty(),"exhausted jars absent");
        host.milk=new ItemStack(Items.MILK_BUCKET);host.milkCount=4;host.rennet=new ItemStack(Items.SUGAR);host.resultCount=8;
        check(LetsDoStations.virtual("meadow:cheese",host,0).getCount()==4,"all actual milk units counted");
        check(host.milk.getCount()==1,"milk template not mutated");
        check(LetsDoStations.virtual("meadow:cheese",host,1)==host.rennet,"rennet remains actual input");
        check(LetsDoStations.virtual("meadow:cheese",host,2).getCount()==8,"all native cheese portions counted");
        for(int timer=0;timer<600;timer++){
            int limit=LetsDoSpeed.jamWaitLimit(timer,400,false);
            check(timer<400?limit>timer&&limit<=400&&limit<=((timer/160)+1)*160:limit==0,"waiting cannot skip a stirring boundary or final window");
            check(LetsDoSpeed.jamWaitLimit(timer,400,true)==0,"active stirring window is never accelerated");
        }
        check(LetsDoSpeed.jamWaitLimit(159,400,false)==160,"stir event remains reachable");
        check(LetsDoSpeed.jamWaitLimit(399,400,false)==400,"cooking completion remains reachable");
        var paper=new ItemStack(Items.PAPER);var apple=new ItemStack(Items.APPLE);
        IngredientProvenance.sources(paper,List.of(apple));
        var output=new ItemStack(Items.PAPER);
        var write=LetsDoWorldWork.class.getDeclaredMethod("writeWork",ItemStack.class,Set.class,List.class);write.setAccessible(true);
        write.invoke(null,output,Set.of(new UUID(1,2)),List.of(paper));
        check(IngredientProvenance.sources(output).contains("minecraft:apple"),"copy-on-write source list survives fondue refill");
        check(StackData.has(output),"world-work metadata remains a stored component");
        boundedDryingTimers();
        System.out.println("LetsDoStationPortTest: "+checks+" checks passed");
    }
    private static void boundedDryingTimers(){
        var host=new TimerHost();LetsDoSpeed.beforeArray(host,"times");
        host.times[0]=200;host.times[1]=201;host.times[2]=0;host.times[3]=93;
        LetsDoSpeed.afterArray(host,"times",200);
        check(host.times[0]==200&&host.times[1]==200,"drying array never overshoots the audited native completion threshold");
        check(host.times[2]==0,"native successful timer reset is never accelerated into a new batch");
        check(host.times[3]==93&&host.times[4]==15,"unrelated writes and inactive timers are left untouched");
        host.times[0]=10;LetsDoSpeed.afterArray(host,"times",200);
        check(host.times[0]==10,"a consumed timer snapshot cannot be applied twice");
        host.times[1]=201;LetsDoSpeed.beforeArray(host,"times");host.times[0]=11;host.times[1]=202;host.times[2]=0;host.times[3]=94;
        LetsDoSpeed.afterArray(host,"times","totals");
        check(host.times[0]==11&&host.times[1]==201,"each independent grill timer is bounded by its native recipe duration");
        check(host.times[2]==0&&host.times[3]==94&&host.times[4]==15,"per-slot duration handling preserves native resets and inactive slots");
        host.times[1]=12;LetsDoSpeed.afterArray(host,"times","totals");
        check(host.times[1]==12,"per-slot duration handling consumes its snapshot only once");
        LetsDoSpeed.clear();
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);checks++;}
}
