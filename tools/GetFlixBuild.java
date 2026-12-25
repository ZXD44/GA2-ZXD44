import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.ConstantInstruction;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import kotori.io.KxrFile;

/** Keep the original method bodies, including methods CFR could not reconstruct. */
public final class GetFlixBuild {
    static int resources, classes, paths;
    static void copyResources(KxrFile.Entry node, String prefix, JarOutputStream out) throws IOException {
        for (KxrFile.Entry e : node.getList()) {
            String name = e.getName();
            if (name.isEmpty() || name.equals(".") || name.equals("..") || name.matches(".*[/:\\\\].*"))
                throw new IOException("Invalid archive entry " + name);
            if (e.isDirectory()) {
                // JarSource traverses explicit directory entries when resolving KWT resources.
                out.putNextEntry(new JarEntry(prefix + name + "/"));
                out.closeEntry();
                copyResources(e, prefix + name + "/", out);
            } else if (!name.endsWith(".class")) {
                byte[] b = new byte[e.size()];
                e.getData(b);
                out.putNextEntry(new JarEntry(prefix + name));
                out.write(b);
                out.closeEntry();
                resources++;
            }
        }
    }
    public static void main(String[] args) throws Exception {
        var cf = ClassFile.of();
        var root = Path.of(args[0]);
        try (var input = new JarFile(root.resolve("classes_getflix2.jar").toFile());
             var out = new JarOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[1]))))) {
            for (var entry : Collections.list(input.entries())) {
                if (!entry.getName().endsWith(".class")) continue;
                var model = cf.parse(input.getInputStream(entry).readAllBytes());
                if (model.majorVersion() != 69 || model.minorVersion() != 0)
                    throw new IOException("Unexpected bytecode " + entry);
                ClassTransform version = (b, e) -> {
                    if (e instanceof ClassFileVersion) b.withVersion(61, 0);
                    else b.with(e);
                };
                if (entry.getName().equals("ga2/client/GetAmped2.class")) {
                    version = version.andThen(ClassTransform.transformingMethodBodies(
                        m -> m.methodName().equalsString("initKWT"), (b, e) -> {
                            if (e instanceof ConstantInstruction l && l.constantValue() instanceof String s
                                    && s.matches("bin/([1-5]|gs|fs)\\.ga2")) {
                                b.ldc("/app/game/" + s);
                                paths++;
                            } else b.with(e);
                        }));
                }
                var bytes = cf.transformClass(model, version);
                if (cf.parse(bytes).majorVersion() != 61) throw new IOException("Version " + entry);
                out.putNextEntry(new JarEntry(entry.getName()));
                out.write(bytes);
                out.closeEntry();
                classes++;
            }
            KxrFile archive = KxrFile.open(args[2], "aoao", "r");
            try { copyResources(archive.getRoot(), "", out); }
            finally { archive.close(); }
        }
        System.out.printf("GetFlix2 target 17: %d classes, %d resources, %d HTTP paths%n", classes, resources, paths);
        if (classes != 3103 || resources != 79 || paths != 7) throw new IOException("Unexpected client package");
    }
}
