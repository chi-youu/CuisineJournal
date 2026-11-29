package com.chi__you.cuisinejournal.tracking;

import net.minecraft.util.Mth;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import java.util.Objects;

/** The selected host now implements the remaining-fluid limit natively. */
public final class KegPouringLimitTest {
    public static void main(String[] args)throws Exception {
        ClassNode hook=new ClassNode();
        try(var input=KegPouringLimitTest.class.getClassLoader().getResourceAsStream("com/chi__you/cuisinejournal/mixin/production/KegProductionMixin.class")) {
            new ClassReader(Objects.requireNonNull(input)).accept(hook,0);
        }
        if(hook.methods.stream().anyMatch(method->method.name.equals("cuisinejournal$availableForPouring")))
            throw new AssertionError("Retired Forge-capacity redirect must not be reintroduced over the native NeoForge fix");
        String directory=System.getenv("CUISINEJOURNAL_COMPAT_MODS");boolean nativeChecked=false;
        if(directory!=null)try(var files=java.nio.file.Files.list(java.nio.file.Path.of(directory))){
            for(var file:files.filter(path->path.toString().endsWith(".jar")).toList())try(var jar=new java.util.jar.JarFile(file.toFile())){
                var entry=jar.getJarEntry("umpaz/brewinandchewin/common/block/entity/KegBlockEntity.class");if(entry==null)continue;
                var host=new ClassNode();try(var input=jar.getInputStream(entry)){new ClassReader(input).accept(host,0);}
                var method=host.methods.stream().filter(row->row.name.equals("fluidExtract")).findFirst().orElseThrow();
                boolean amountLimited=false;
                for(var instruction:method.instructions)if(instruction instanceof MethodInsnNode call&&call.owner.endsWith("/AbstractedFluidStack")&&call.name.equals("amount")&&call.desc.equals("()J")){
                    var next=instruction.getNext();while(next!=null&&(next instanceof LabelNode||next instanceof LineNumberNode||next instanceof FrameNode))next=next.getNext();
                    if(next instanceof VarInsnNode&&next.getOpcode()==org.objectweb.asm.Opcodes.ALOAD){
                        next=next.getNext();
                        if(next instanceof MethodInsnNode operand&&operand.name.equals("get"))next=next.getNext();
                        if(next instanceof TypeInsnNode)next=next.getNext();
                        if(next instanceof MethodInsnNode unit&&unit.name.equals("getLoaderAmount")&&unit.desc.equals("()J")
                                &&next.getNext()!=null&&next.getNext().getOpcode()==org.objectweb.asm.Opcodes.LDIV)amountLimited=true;
                    }
                }
                if(!amountLimited)throw new AssertionError("Native keg pouring must divide actual remaining fluid amount by per-container loader amount");
                nativeChecked=true;break;
            }
        }
        if(directory!=null&&!nativeChecked)throw new AssertionError("Selected Brewin host required for native pouring-contract verification");
        int[][] cases={{0,250,4,64,0},{249,250,4,64,0},{250,250,4,64,1},{500,250,4,64,2},
                {750,250,64,64,3},{999,250,4,64,3},{1000,250,4,64,4},{500,250,1,64,1},
                {750,250,64,1,1},{500,100,8,64,5},{750,500,4,64,1}};
        for(int[] c:cases) {
            int servings=c[0]<c[1]?0:Mth.clamp(Math.min(c[2],c[3]),1,c[0]/c[1]);
            if(servings!=c[4]||servings*c[1]>c[0])throw new AssertionError("Incorrect serving count for "+java.util.Arrays.toString(c));
        }
        System.out.println("KegPouringLimitTest: "+(nativeChecked?"actual native remaining-fluid division verified; ":"host not supplied; policy only; ")+cases.length+" conservation boundary cases passed");
    }
}
