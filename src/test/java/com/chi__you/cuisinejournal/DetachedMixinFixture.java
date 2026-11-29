package com.chi__you.cuisinejournal;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.ClassNode;

/** Executes original hook bytecode in a test-only class outside the reserved Mixin package. */
public final class DetachedMixinFixture {
    private static final AtomicInteger IDS = new AtomicInteger();
    private DetachedMixinFixture() {}

    public static Class<?> load(String original) throws IOException {
        ClassNode source = new ClassNode();
        try (var input = DetachedMixinFixture.class.getClassLoader().getResourceAsStream(original.replace('.', '/') + ".class")) {
            if (input == null) throw new IOException("Missing hook fixture " + original);
            new ClassReader(input).accept(source, 0);
        }
        String renamed = "com/chi__you/cuisinejournal/testing/DetachedHook" + IDS.incrementAndGet();
        source.access &= ~Opcodes.ACC_ABSTRACT;
        source.visibleAnnotations = null;
        source.invisibleAnnotations = null;
        var writer = new ClassWriter(0);
        source.accept(new ClassRemapper(writer, new SimpleRemapper(source.name, renamed)));
        byte[] bytes = writer.toByteArray();
        class FixtureLoader extends ClassLoader {
            FixtureLoader() { super(DetachedMixinFixture.class.getClassLoader()); }
            Class<?> define() { return defineClass(renamed.replace('/', '.'), bytes, 0, bytes.length); }
        }
        return new FixtureLoader().define();
    }
}
