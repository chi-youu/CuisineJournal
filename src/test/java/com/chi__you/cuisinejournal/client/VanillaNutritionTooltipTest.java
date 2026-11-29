package com.chi__you.cuisinejournal.client;

import com.chi__you.cuisinejournal.compat.OptionalMixinContracts;
import com.chi__you.cuisinejournal.culinary.MealStamp;
import com.chi__you.cuisinejournal.food.CuisineVanillaBonuses;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarFile;

public final class VanillaNutritionTooltipTest {
    private static int checks;
    public static void main(String[] args)throws Exception {
        SharedConstants.tryDetectVersion();
        var boot=Bootstrap.class.getDeclaredField("isBootstrapped");boot.setAccessible(true);boot.setBoolean(null,true);BuiltInRegistries.bootStrap();
        com.chi__you.cuisinejournal.client.tooltip.NativeFoodEffectTooltipTest.legacyQualityVisibility();
        var bridge=Class.forName("com.chi__you.cuisinejournal.mixin.client.ObscureNutritionIconsMixin")
                .getDeclaredMethod("cuisinejournal$quality",Item.class,ItemStack.class,LivingEntity.class);
        bridge.setAccessible(true);
        var stack=new ItemStack(Items.COOKED_BEEF);
        var plain=(FoodProperties)bridge.invoke(null,stack.getItem(),stack,null);
        check(plain==stack.getFoodProperties(null),"bridge retains the stack's complete food properties");
        new MealStamp(2,false,5,null,"").write(stack);
        var before=stack.getTag().copy();
        var normal=CuisineVanillaBonuses.calculate(4,.8F,MealStamp.read(stack),.05,1,1.5);
        check(normal.nutrition()==4&&Math.abs(normal.saturationModifier()-.88F)<.00001,"ordinary two-star food shows 88 percent without perfect quality");
        var hook=new ClassNode();
        try(var in=VanillaNutritionTooltipTest.class.getClassLoader().getResourceAsStream("com/chi__you/cuisinejournal/mixin/client/ObscureNutritionIconsMixin.class")){new ClassReader(in).accept(hook,0);}
        int stackReads=0,itemReads=0;
        for(var method:hook.methods)if(method.name.equals("cuisinejournal$quality"))for(var instruction:method.instructions)
            if(instruction instanceof MethodInsnNode call&&call.name.equals("getFoodProperties")){
                if(call.owner.equals("net/minecraft/world/item/ItemStack"))stackReads++;
                if(call.owner.equals("net/minecraft/world/item/Item"))itemReads++;
            }
        check(stackReads==1&&itemReads==0,"Obscure uses stack-aware properties, not the underlying Item getter");
        check(stack.getTag().equals(before),"tooltip cannot mutate quality data");
        var food=new FoodData();food.setFoodLevel(10);food.setSaturation(0);food.eat(normal.nutrition(),normal.saturationModifier());
        check(food.getFoodLevel()==14&&Math.abs(food.getSaturationLevel()-7.04F)<.00001,"shown coefficient produces the matching actual saturation gain before caps");
        String directory=System.getenv("CUISINEJOURNAL_COMPAT_MODS");
        if(directory==null)System.out.println("SKIPPED: installed Obscure tooltip contract");
        else {
            boolean found=false;
            try(var files=Files.list(Path.of(directory))) {
                for(var path:files.filter(p->p.toString().endsWith(".jar")).toList())try(var jar=new JarFile(path.toFile())) {
                    var entry=jar.getJarEntry("com/obscuria/obscureapi/client/TooltipBuilder$AttributeIcons.class");if(entry==null)continue;
                    var host=new ClassNode();try(var in=jar.getInputStream(entry)){new ClassReader(in).accept(host,0);}
                    check(OptionalMixinContracts.incompatibility(hook,host,name->null)==null,"actual Obscure nutrition calls match the stack-aware redirect");found=true;
                }
            }
            if(!found)System.out.println("SKIPPED: Obscure API absent");
        }
        System.out.println("VanillaNutritionTooltipTest: "+checks+" checks passed");
    }
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);checks++;}
}
