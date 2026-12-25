import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.attribute.MethodParametersAttribute;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import kotori.io.KxrFile;

/**
 * Repackage GetFlix2 66334 bytecode from Java 25 (major 69) to Java 17 (major 61)
 * for Android D8/ART while preserving original relative resource paths (bin/*.ga2).
 */
public final class AndroidGetFlixBuild {
    static int resources, classes;

    static void copyResources(KxrFile.Entry node, String prefix, JarOutputStream out) throws IOException {
        for (KxrFile.Entry e : node.getList()) {
            String name = e.getName();
            if (name.isEmpty() || name.equals(".") || name.equals("..") || name.matches(".*[/:\\\\].*"))
                throw new IOException("Invalid archive entry " + name);
            if (e.isDirectory()) {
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
        if (args.length < 3) {
            System.err.println("usage: AndroidGetFlixBuild <extract/GetFlix2> <out.jar> <sources/.../classes.ga2>");
            System.exit(2);
        }
        var cf = ClassFile.of();
        var root = Path.of(args[0]);
        Path outPath = Path.of(args[1]);
        Files.createDirectories(outPath.toAbsolutePath().getParent());
        try (var input = new JarFile(root.resolve("classes_getflix2.jar").toFile());
             var out = new JarOutputStream(new BufferedOutputStream(Files.newOutputStream(outPath)))) {
            for (var entry : Collections.list(input.entries())) {
                if (!entry.getName().endsWith(".class")) continue;
                var model = cf.parse(input.getInputStream(entry).readAllBytes());
                if (model.majorVersion() != 69 || model.minorVersion() != 0)
                    throw new IOException("Unexpected bytecode " + entry + " major=" + model.majorVersion());
                ClassTransform version = ((ClassTransform) (b, e) -> {
                    if (e instanceof ClassFileVersion) b.withVersion(61, 0);
                    else b.with(e);
                }).andThen(ClassTransform.transformingMethods((b, e) -> {
                    if (!(e instanceof MethodParametersAttribute)) b.with(e);
                }));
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
        System.out.printf("GetFlix2 Android target 17: %d classes, %d resources%n", classes, resources);
        if (classes != 3103 || resources != 79) {
            throw new IOException("Unexpected client package: classes=" + classes + " resources=" + resources);
        }
    }
}
