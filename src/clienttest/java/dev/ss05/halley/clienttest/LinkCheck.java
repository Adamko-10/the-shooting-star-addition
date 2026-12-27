package dev.ss05.halley.clienttest;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.minecraftforge.fml.ModList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * 2.0.2: the addon is compiled against RimuLib 1.3.1, the last one whose inner classes can be compiled against, and runs with
 * a newer one. This reads the addon's own classes and asks the running game for everything of RimuLib's and The Shooting
 * Star's they name (classes, methods, fields, what the mixins hook), and logs what isn't there: a call that no test happens to
 * make would only fail in a player's game.
 */
final class LinkCheck {
    private static final String THEIRS = "cyou/rimuru/";
    private final Set<String> missing = new TreeSet<>();
    private final Set<String> seen = new TreeSet<>();
    private final ClassLoader loader = LinkCheck.class.getClassLoader();

    private LinkCheck() {
    }

    static void run() {
        LinkCheck check = new LinkCheck();
        int classes = 0;
        try {
            Path root = ModList.get().getModFileById("shooting_star_addition").getFile().findResource("dev", "ss05", "halley");
            List<Path> files;
            try (Stream<Path> walk = Files.walk(root)) {
                files = walk.filter(p -> p.toString().endsWith(".class")).toList();
            }
            for (Path file : files) {
                ClassNode node = new ClassNode();
                new ClassReader(Files.readAllBytes(file)).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                check.read(node);
                classes++;
            }
        } catch (Throwable failed) {
            Harness.log("link check failed: " + failed);
            return;
        }
        for (String one : check.missing) {
            Harness.log("link check MISSING: " + one);
        }
        Harness.log("link check: " + classes + " classes of ours, " + check.seen.size() + " things of RimuLib and The Shooting Star they use, "
            + check.missing.size() + " missing");
    }

    private void read(ClassNode node) {
        this.type(node.superName, node.name);
        node.interfaces.forEach(one -> this.type(one, node.name));
        this.mixin(node);
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call) {
                    this.method(call.owner, call.name, call.desc, node.name);
                } else if (insn instanceof FieldInsnNode get) {
                    this.field(get.owner, get.name, get.desc, node.name);
                } else if (insn instanceof InvokeDynamicInsnNode dynamic) {
                    for (Object arg : dynamic.bsmArgs) {
                        if (arg instanceof org.objectweb.asm.Handle handle && handle.getDesc().startsWith("(")) {
                            this.method(handle.getOwner(), handle.getName(), handle.getDesc(), node.name);
                        }
                    }
                }
            }
        }
    }

    private Class<?> type(String name, String by) {
        if (name == null || !name.startsWith(THEIRS)) {
            return null;
        }
        this.seen.add(name);
        try {
            return Class.forName(name.replace('/', '.'), false, this.loader);
        } catch (Throwable absent) {
            this.missing.add("class " + name + " (" + absent.getClass().getSimpleName() + ") used by " + by);
            return null;
        }
    }

    private void method(String owner, String name, String desc, String by) {
        Class<?> type = this.type(owner, by);
        if (type != null) {
            this.seen.add(owner + "." + name + desc);
            if (!this.has(type, name, desc)) {
                this.missing.add("method " + owner + "." + name + desc + " used by " + by);
            }
        }
    }

    private boolean has(Class<?> type, String name, String desc) {
        try {
            if (name.equals("<init>")) {
                for (Constructor<?> one : type.getDeclaredConstructors()) {
                    if (Type.getConstructorDescriptor(one).equals(desc)) {
                        return true;
                    }
                }
                return false;
            }
            for (Class<?> at = type; at != null; at = at.getSuperclass()) {
                for (Method one : at.getDeclaredMethods()) {
                    if (one.getName().equals(name) && Type.getMethodDescriptor(one).equals(desc)) {
                        return true;
                    }
                }
            }
            for (Method one : type.isInterface() ? Object.class.getMethods() : new Method[0]) {
                if (one.getName().equals(name) && Type.getMethodDescriptor(one).equals(desc)) {
                    return true;
                }
            }
            for (Method one : type.getMethods()) {
                if (one.getName().equals(name) && Type.getMethodDescriptor(one).equals(desc)) {
                    return true;
                }
            }
            return false;
        } catch (LinkageError unreadable) {
            this.missing.add("unreadable " + type.getName() + ": " + unreadable);
            return true;
        }
    }

    private void field(String owner, String name, String desc, String by) {
        Class<?> type = this.type(owner, by);
        if (type == null) {
            return;
        }
        this.seen.add(owner + "." + name);
        for (Class<?> at = type; at != null; at = at.getSuperclass()) {
            for (Field one : at.getDeclaredFields()) {
                if (one.getName().equals(name) && Type.getDescriptor(one.getType()).equals(desc)) {
                    return;
                }
            }
        }
        this.missing.add("field " + owner + "." + name + " " + desc + " used by " + by);
    }

    /** What a mixin into one of theirs hooks: optional there (require = 0), so nothing else would say that it is gone. */
    private void mixin(ClassNode node) {
        for (AnnotationNode mark : node.invisibleAnnotations == null ? List.<AnnotationNode>of() : node.invisibleAnnotations) {
            if (!mark.desc.endsWith("/Mixin;") || !(value(mark, "targets") instanceof List<?> targets)) {
                continue;
            }
            for (Object target : targets) {
                String owner = target.toString().replace('.', '/');
                Class<?> type = this.type(owner, node.name);
                if (type == null) {
                    continue;
                }
                for (MethodNode method : node.methods) {
                    for (AnnotationNode hook : method.visibleAnnotations == null ? List.<AnnotationNode>of() : method.visibleAnnotations) {
                        if (value(hook, "method") instanceof List<?> names) {
                            for (Object one : names) {
                                String text = one.toString();
                                int open = text.indexOf('(');
                                if (open > 0) {
                                    this.seen.add(owner + "#" + text);
                                    if (!this.has(type, text.substring(0, open), text.substring(open))) {
                                        this.missing.add("hook " + owner + "." + text + " of " + node.name);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static Object value(AnnotationNode mark, String name) {
        for (int i = 0; mark.values != null && i + 1 < mark.values.size(); i += 2) {
            if (mark.values.get(i).equals(name)) {
                return mark.values.get(i + 1);
            }
        }
        return null;
    }
}
