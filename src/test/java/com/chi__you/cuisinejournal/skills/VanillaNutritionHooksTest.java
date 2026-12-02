package com.chi__you.cuisinejournal.skills;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class VanillaNutritionHooksTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        nutritionHooks();
        System.out.println("VanillaNutritionHooksTest: " + checks + " checks passed");
    }

    private static void nutritionHooks() throws Exception {
        var node = new org.objectweb.asm.tree.ClassNode();
        try (var stream = VanillaNutritionHooksTest.class.getClassLoader()
                .getResourceAsStream("net/minecraft/world/food/FoodData.class")) {
            new org.objectweb.asm.ClassReader(Objects.requireNonNull(stream)).accept(node, 0);
        }
        var tick = node.methods.stream().filter(method -> method.name.equals("tick")).findFirst().orElseThrow();
        var heals = new ArrayList<org.objectweb.asm.tree.MethodInsnNode>();
        int fullConstants = 0;
        for (var instruction : tick.instructions) {
            if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode call && call.name.equals("heal")) heals.add(call);
            if (instruction instanceof org.objectweb.asm.tree.IntInsnNode value && value.operand == 20) fullConstants++;
        }
        check(heals.size() == 2 && heals.get(0).desc.equals("(F)V"),
                "saturation heal hook targets first of exactly two natural healing calls");
        check(fullConstants == 1, "full-hunger regeneration cap has exactly one injection target");

        var add = node.methods.stream().filter(method -> method.name.equals("add") && method.desc.equals("(IF)V"))
                .findFirst().orElseThrow();
        int caps = 0;
        int floatMin = 0;
        for (var instruction : add.instructions) {
            if (instruction instanceof org.objectweb.asm.tree.IntInsnNode value && value.operand == 20) caps++;
            if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode call
                    && call.owner.equals("net/minecraft/util/Mth") && call.name.equals("clamp")
                    && call.desc.equals("(FFF)F")) floatMin++;
        }
        check(caps == 1 && floatMin == 1, "nutrition clamp hooks have unique host targets");

        for (var instruction : add.instructions.toArray()) {
            if (instruction instanceof org.objectweb.asm.tree.IntInsnNode value && value.operand == 20) {
                add.instructions.insert(instruction, new org.objectweb.asm.tree.MethodInsnNode(
                        org.objectweb.asm.Opcodes.INVOKESTATIC, "test/TwilightCap", "food", "(I)I", false));
            }
        }
        long intClamps = 0;
        for (var instruction : add.instructions) {
            if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode call
                    && call.owner.equals("net/minecraft/util/Mth") && call.name.equals("clamp")
                    && call.desc.equals("(III)I")) intClamps++;
        }
        check(intClamps == 1, "food clamp argument remains injectable after Twilight rewrites constant");

        var hook = new org.objectweb.asm.tree.ClassNode();
        try (var input = VanillaNutritionHooksTest.class.getClassLoader().getResourceAsStream(
                "com/chi__you/cuisinejournal/mixin/food/FoodDataMixin.class")) {
            new org.objectweb.asm.ClassReader(Objects.requireNonNull(input)).accept(hook, 0);
        }
        var capHook = hook.methods.stream().filter(method -> method.name.equals("cuisinejournal$hungerCap"))
                .findFirst().orElseThrow();
        check(capHook.visibleAnnotations.stream().anyMatch(annotation -> annotation.desc.endsWith("/ModifyArg;")),
                "food cap no longer competes for ModifyConstant");

        String hostJar = System.getenv("CUISINEJOURNAL_TWILIGHT_JAR");
        if (hostJar != null) try (var jar = new java.util.jar.JarFile(hostJar)) {
            var host = new org.objectweb.asm.tree.ClassNode();
            try (var input = jar.getInputStream(jar.getJarEntry(
                    "xy177/twilightsparksdelight/common/food/ExtendedFoodProgression.class"))) {
                new org.objectweb.asm.ClassReader(input).accept(host, 0);
            }
            for (String method : List.of("getMaxFood", "getMaxSaturation")) {
                String returnType = method.equals("getMaxFood") ? "I" : "F";
                check(host.methods.stream().anyMatch(candidate -> candidate.name.equals(method)
                                && candidate.desc.equals("(Lnet/minecraft/world/entity/player/Player;)" + returnType)),
                        "installed Twilight cap API " + method);
            }
            var hostMixin = new org.objectweb.asm.tree.ClassNode();
            try (var input = jar.getInputStream(jar.getJarEntry(
                    "xy177/twilightsparksdelight/mixin/ExtendedFoodDataMixin.class"))) {
                new org.objectweb.asm.ClassReader(input).accept(hostMixin, 0);
            }
            check(hostMixin.methods.stream().anyMatch(method -> method.name.equals("tsd$foodCap")
                            && method.desc.equals("(I)I")),
                    "installed host constant modifier confirms reproduced conflict");
            var bind = hostMixin.methods.stream().filter(method -> method.name.equals("tsd$setOwner"))
                    .findFirst().orElseThrow();
            check(java.util.Arrays.stream(bind.instructions.toArray())
                            .anyMatch(instruction -> instruction instanceof org.objectweb.asm.tree.MethodInsnNode call
                                    && call.owner.equals("xy177/twilightsparksdelight/common/food/ExtendedFoodProgression")
                                    && call.name.equals("getMaxFood")),
                    "installed host runtime clamp reads bridged cap API");
        }

        close(36, VanillaSkillNutrition.higherCap(36, 24));
        close(40, VanillaSkillNutrition.higherCap(36, 40));
        close(40, VanillaSkillNutrition.higherCap(20, 40));
        close(20, VanillaSkillNutrition.higherCap(20, 20));
        close(36, VanillaSkillNutrition.higherCap(36, 20));
        for (double bonus : new double[]{0, .1, .4}) {
            float saturation = 6;
            float base = saturation / 6;
            close(base * (1 + bonus), base * VanillaSkillNutrition.recovery(bonus));
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    private static void close(double expected, double actual) {
        check(Math.abs(expected - actual) < 1e-6, "expected " + expected + " got " + actual);
    }
}
