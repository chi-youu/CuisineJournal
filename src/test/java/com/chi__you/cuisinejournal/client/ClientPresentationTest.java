package com.chi__you.cuisinejournal.client;

import com.chi__you.cuisinejournal.network.Packets;
import net.minecraft.SharedConstants;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Presentation contracts without starting a renderer or awarding real advancements. */
public final class ClientPresentationTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        // Plain Java regressions need item registries, not Forge's transformed network bootstrap.
        net.minecraft.server.Bootstrap.bootStrap();
        for (var item : List.of(Items.BREAD, Items.HONEY_BOTTLE, Items.MILK_BUCKET, Items.POTION)) {
            check(com.chi__you.cuisinejournal.client.journal.JournalText.canConsumeInHand(item.getDefaultInstance()),
                    item + " retains its hand-held eating or drinking preview");
        }
        for (var item : List.of(Items.CAKE, Items.STONE, Items.BOW)) {
            check(!com.chi__you.cuisinejournal.client.journal.JournalText.canConsumeInHand(item.getDefaultInstance()),
                    item + " has no hand-held food preview");
        }
        check(!com.chi__you.cuisinejournal.client.journal.JournalText.canConsumeInHand(net.minecraft.world.item.ItemStack.EMPTY),
                "empty items have no hand-held food preview");
        var food = ResourceLocation.parse("minecraft:cooked_mutton");
        for (var kind : Packets.Notify.Kind.values()) {
            var notice = JournalNotification.advancement(new Packets.Notify(kind, food, 3));
            var display = Objects.requireNonNull(notice.value().display().orElseThrow());
            check(display.getIcon().is(Items.COOKED_MUTTON), kind + " retains the subject item icon");
            if(kind!=Packets.Notify.Kind.MILESTONE&&kind!=Packets.Notify.Kind.CHALLENGE)
                check(display.getTitle().equals(Items.COOKED_MUTTON.getDefaultInstance().getHoverName()),
                        kind + " lower line contains only the food name");
            else check(display.getTitle().getContents() instanceof TranslatableContents,
                    kind+" resolves its definition name rather than looking for an item");
            check(display instanceof JournalNotification.Display data && data.heading().getContents() instanceof TranslatableContents,
                    kind + " event heading remains separate from the subject");
            check(display.getDescription().equals(display.getTitle()), kind + " alternative toast descriptions do not repeat the event");
            check(display.getType() == AdvancementType.TASK, kind + " cannot play an uncontrolled challenge fanfare");
            check(display.shouldShowToast() && !display.shouldAnnounceChat() && display.isHidden(),
                    kind + " is toast-only, not a chat announcement");
            check(notice.value().parent().isEmpty()
                    && notice.value().criteria().isEmpty() && notice.value().requirements().requirements().isEmpty()
                    && notice.value().rewards() == AdvancementRewards.EMPTY && !notice.value().sendsTelemetryEvent(),
                    kind + " has no progress, rewards, parent, or telemetry");
            check(notice.id().getNamespace().equals("cuisinejournal")
                    && notice.id().getPath().startsWith("notification/"), kind + " has a namespaced display identity");
        }
        var level = JournalNotification.advancement(new Packets.Notify(Packets.Notify.Kind.LEVEL_UP, null, 7));
        check(level.value().display().orElseThrow().getIcon().is(Items.BOOK), "subjectless notifications use a nonempty fallback icon");
        check(((JournalNotification.Display)level.value().display().orElseThrow()).heading().getContents() instanceof TranslatableContents title
                && title.getKey().equals("cuisinejournal.notify.level_up")
                && title.getArgs()[0].equals(7L), "level-up heading retains its level");
        check(level.value().display().orElseThrow().getTitle().getContents() instanceof TranslatableContents title
                && title.getKey().equals("cuisinejournal.name"), "subjectless notice has a short lower line");
        var unknown = JournalNotification.advancement(new Packets.Notify(Packets.Notify.Kind.MILESTONE,
                ResourceLocation.parse("missing:achievement"), 0));
        check(unknown.value().display().orElseThrow().getIcon().is(Items.BOOK), "non-item subjects safely use the fallback");
        check(unknown.value().display().orElseThrow().getTitle().getString().equals("achievement"),"unknown milestone without translations keeps a readable path fallback");
        for(var event:List.of(
                new Packets.Notify(Packets.Notify.Kind.MILESTONE,ResourceLocation.parse("cuisinejournal:home_cook"),0),
                new Packets.Notify(Packets.Notify.Kind.CHALLENGE,ResourceLocation.parse("cuisinejournal:first_steps"),0),
                new Packets.Notify(Packets.Notify.Kind.CHALLENGE,ResourceLocation.parse("cuisinejournal:daily/test"),0))){
            var display=JournalNotification.advancement(event).value().display().orElseThrow();
            String key=event.kind()==Packets.Notify.Kind.MILESTONE?"cuisinejournal.milestone.cuisinejournal.home_cook"
                    :event.subject().getPath().startsWith("daily/")?"cuisinejournal.challenge.generated.daily.title":"cuisinejournal.challenge.cuisinejournal.first_steps.title";
            check(display.getTitle().getContents() instanceof TranslatableContents named&&named.getKey().equals(key),"named notification uses its own subject translation: "+event.subject());
            check(display.getIcon().is(Items.BOOK),"non-item achievement keeps existing book icon: "+event.subject());
            for(String language:List.of("en_us","zh_cn")){
                var json=com.google.gson.JsonParser.parseString(Files.readString(com.chi__you.cuisinejournal.PortTestPaths.of("src/main/resources/assets/cuisinejournal/lang/"+language+".json"))).getAsJsonObject();
                check(json.has(key)&&!json.get(key).getAsString().isBlank(),"notification subject has actual "+language+" translation: "+key);
            }
        }
        notificationBridges();

        for (String screen : List.of("JournalScreen", "ClientSettingsScreen")) {
            var type = compiled("journal/" + screen);
            check(type.methods.stream().noneMatch(method -> method.name.equals("renderBackground")),
                    screen + " inherits the vanilla background and Forge event");
            var renderCalls = calls(type, "render");
            int background = indexOf(renderCalls, screen.equals("JournalScreen") ? "render" : "renderBackground");
            int panel = indexOf(renderCalls, "panel");
            check(background >= 0 && panel > background, screen + " draws vanilla background before its panels");
            check(renderCalls.stream().filter(call -> screen.equals("JournalScreen")
                    ? call.owner.equals("net/minecraft/client/gui/screens/Screen") && call.name.equals("render")
                    : call.name.equals("renderBackground")).count() == 1
                    && (!screen.equals("JournalScreen") || renderCalls.stream().noneMatch(call -> call.name.equals("renderBackground"))),
                    screen + " renders the background exactly once");
            check(type.methods.stream().flatMap(method -> calls(type, method.name).stream()).noneMatch(call ->
                    call.owner.contains("PostChain") || call.owner.contains("RenderSystem") || call.owner.contains("JournalBlur")),
                    screen + " never installs a post chain or mutates the renderer state");
        }
        var toasts = calls(compiled("CuisineJournalClient"), "showToast");
        check(toasts.stream().anyMatch(call -> call.owner.equals("net/minecraft/client/gui/components/toasts/AdvancementToast")
                && call.name.equals("<init>")), "notifications enter the real vanilla advancement toast path");
        check(toasts.stream().noneMatch(call -> call.owner.contains("SystemToast")), "no tutorial/system toast blue box remains");
        check(Files.notExists(com.chi__you.cuisinejournal.PortTestPaths.of("src/main/resources/assets/cuisinejournal/shaders/post/journal_blur.json")),
                "obsolete journal shader resource removed");
        check(Files.notExists(com.chi__you.cuisinejournal.PortTestPaths.of("src/main/java/com/chi__you/cuisinejournal/client/journal/JournalBlur.java")),
                "obsolete journal postprocessor removed");
        System.out.println("ClientPresentationTest: " + checks + " checks passed");
    }

    private static void notificationBridges() throws Exception {
        var notice=JournalNotification.advancement(new Packets.Notify(Packets.Notify.Kind.MASTERY_RANK,
                ResourceLocation.parse("minecraft:cooked_mutton"),0));
        var nativeType=com.chi__you.cuisinejournal.DetachedMixinFixture.load("com.chi__you.cuisinejournal.mixin.client.JournalAdvancementToastMixin");
        var nativeBridge=nativeType.getDeclaredConstructor().newInstance();
        var advancement=nativeType.getDeclaredField("advancement");advancement.setAccessible(true);advancement.set(nativeBridge,notice);
        var heading=nativeType.getDeclaredMethod("cuisinejournal$heading",AdvancementType.class);heading.setAccessible(true);
        var expected=((JournalNotification.Display)notice.value().display().orElseThrow()).heading();
        check(heading.invoke(nativeBridge,AdvancementType.TASK).equals(expected),"native advancement heading is the journal event");
        var ordinary=new net.minecraft.advancements.DisplayInfo(Items.APPLE.getDefaultInstance(),
                net.minecraft.network.chat.Component.literal("Normal advancement"),net.minecraft.network.chat.Component.empty(),
                java.util.Optional.empty(),AdvancementType.GOAL,true,true,false);
        advancement.set(nativeBridge,new net.minecraft.advancements.AdvancementHolder(ResourceLocation.parse("test:normal"),
                new net.minecraft.advancements.Advancement(java.util.Optional.empty(),java.util.Optional.of(ordinary),
                AdvancementRewards.EMPTY,java.util.Map.of(),net.minecraft.advancements.AdvancementRequirements.EMPTY,false)));
        check(heading.invoke(nativeBridge,AdvancementType.GOAL).equals(AdvancementType.GOAL.getDisplayName()),
                "ordinary advancement keeps vanilla's own heading");
        var fancyType=com.chi__you.cuisinejournal.DetachedMixinFixture.load("com.chi__you.cuisinejournal.mixin.client.FancyJournalToastMixin");
        var fancyBridge=fancyType.getDeclaredConstructor().newInstance();
        var capture=fancyType.getDeclaredMethod("cuisinejournal$capture",net.minecraft.advancements.DisplayInfo.class,
                org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);capture.setAccessible(true);
        var announcement=fancyType.getDeclaredMethod("cuisinejournal$announcement",
                org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable.class);announcement.setAccessible(true);
        var untouched=new org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.network.chat.Component>("getAnnouncement",true);
        capture.invoke(fancyBridge,ordinary,new org.spongepowered.asm.mixin.injection.callback.CallbackInfo("<init>",false));
        announcement.invoke(fancyBridge,untouched);
        check(!untouched.isCancelled(),"FancyToasts ordinary announcements remain untouched");
        capture.invoke(fancyBridge,notice.value().display().orElseThrow(),new org.spongepowered.asm.mixin.injection.callback.CallbackInfo("<init>",false));
        var replaced=new org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.network.chat.Component>("getAnnouncement",true);
        announcement.invoke(fancyBridge,replaced);
        check(replaced.isCancelled()&&replaced.getReturnValue().equals(expected),"FancyToasts journal announcement uses the event heading");
        var vanilla=compiledResource("net/minecraft/client/gui/components/toasts/AdvancementToast");
        long labels=calls(vanilla,"render").stream().filter(c->c.owner.equals("net/minecraft/advancements/AdvancementType")
                &&c.name.equals("getDisplayName")).count();
        check(labels==2,"vanilla single-line and multiline announcement paths are both covered");
        var field=vanilla.fields.stream().filter(f->f.name.equals("advancement")).findFirst().orElseThrow();
        check(field.desc.equals("Lnet/minecraft/advancements/AdvancementHolder;"),"native toast shadow type matches");
        String mods=System.getenv("CUISINEJOURNAL_LEGACY_MODS");
        if(mods!=null)try(var paths=Files.list(Path.of(mods))){
            for(var file:paths.filter(p->p.getFileName().toString().startsWith("fancytoasts-")&&p.toString().endsWith(".jar")).toList())
                try(var jar=new java.util.jar.JarFile(file.toFile())){
                    var target=new ClassNode();try(var input=jar.getInputStream(jar.getJarEntry("net/bivrik/fancytoasts/platform/utility/ToastDisplayInfo.class"))){new ClassReader(input).accept(target,0);}
                    check(com.chi__you.cuisinejournal.compat.OptionalMixinContracts.incompatibility(
                            compiledResource("com/chi__you/cuisinejournal/mixin/client/FancyJournalToastMixin"),target,n->null)==null,
                            "installed FancyToasts announcement/constructor contracts match");
                }
        }
    }

    private static ClassNode compiledResource(String path) throws Exception {
        var type=new ClassNode();
        try(var input=ClientPresentationTest.class.getClassLoader().getResourceAsStream(path+".class")){
            new ClassReader(Objects.requireNonNull(input,path)).accept(type,0);
        }return type;
    }

    private static ClassNode compiled(String path) throws Exception {
        var type = new ClassNode();
        try (var input = ClientPresentationTest.class.getClassLoader().getResourceAsStream(
                "com/chi__you/cuisinejournal/client/" + path + ".class")) {
            new ClassReader(Objects.requireNonNull(input, path)).accept(type, 0);
        }
        return type;
    }

    private static List<MethodInsnNode> calls(ClassNode type, String methodName) {
        var result = new ArrayList<MethodInsnNode>();
        for (var method : type.methods) if (method.name.equals(methodName))
            for (var instruction : method.instructions)
                if (instruction instanceof MethodInsnNode call) result.add(call);
        return result;
    }

    private static int indexOf(List<MethodInsnNode> calls, String name) {
        for (int i = 0; i < calls.size(); i++) if (calls.get(i).name.equals(name)) return i;
        return -1;
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        checks++;
    }
}
