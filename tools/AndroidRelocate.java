import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;

/**
 * Pure Java 17 bytecode constant-pool relocator for Android ART.
 * Moves desktop-only JDK package references (java.awt, javax.swing, javax.imageio,
 * javax.sound, java.lang.management) into ga2.compat.* without changing constant
 * pool indices, bytecode offsets, StackMapTable, NestMembers, or BootstrapMethods.
 */
public final class AndroidRelocate {
    private static final String[][] MAPPINGS = {
        { "java/awt/", "ga2/compat/awt/" },
        { "javax/swing/", "ga2/compat/swing/" },
        { "javax/imageio/", "ga2/compat/imageio/" },
        { "javax/sound/", "ga2/compat/sound/" },
        { "java/lang/management/", "ga2/compat/mgmt/" },
    };

    private static final byte[][] OLD_PREFIX_BYTES;
    private static final byte[][] NEW_PREFIX_BYTES;
    private static final byte[][] OLD_DESC_BYTES;
    private static final byte[][] NEW_DESC_BYTES;

    static {
        OLD_PREFIX_BYTES = new byte[MAPPINGS.length][];
        NEW_PREFIX_BYTES = new byte[MAPPINGS.length][];
        OLD_DESC_BYTES = new byte[MAPPINGS.length][];
        NEW_DESC_BYTES = new byte[MAPPINGS.length][];
        for (int i = 0; i < MAPPINGS.length; i++) {
            OLD_PREFIX_BYTES[i] = MAPPINGS[i][0].getBytes(StandardCharsets.US_ASCII);
            NEW_PREFIX_BYTES[i] = MAPPINGS[i][1].getBytes(StandardCharsets.US_ASCII);
            OLD_DESC_BYTES[i] = ("L" + MAPPINGS[i][0]).getBytes(StandardCharsets.US_ASCII);
            NEW_DESC_BYTES[i] = ("L" + MAPPINGS[i][1]).getBytes(StandardCharsets.US_ASCII);
        }
    }

    private static int u2(byte[] b, int off) {
        return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF);
    }

    private static boolean startsWith(byte[] data, int off, int len, byte[] prefix) {
        if (len < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (data[off + i] != prefix[i]) return false;
        }
        return true;
    }

    private static int indexOf(byte[] data, int from, int end, byte[] pat) {
        outer:
        for (int i = from; i <= end - pat.length; i++) {
            for (int j = 0; j < pat.length; j++) {
                if (data[i + j] != pat[j]) continue outer;
            }
            return i;
        }
        return -1;
    }

    private static byte[] replaceBytes(byte[] src, byte[] oldPat, byte[] newPat) {
        int idx = indexOf(src, 0, src.length, oldPat);
        if (idx < 0) return src;
        ByteArrayOutputStream out = new ByteArrayOutputStream(src.length + 16);
        int pos = 0;
        while (idx >= 0) {
            out.write(src, pos, idx - pos);
            out.write(newPat, 0, newPat.length);
            pos = idx + oldPat.length;
            idx = indexOf(src, pos, src.length, oldPat);
        }
        out.write(src, pos, src.length - pos);
        return out.toByteArray();
    }

    private static byte[] relocateUtf8(byte[] data, int off, int len) {
        byte[] cur = null;
        for (int i = 0; i < MAPPINGS.length; i++) {
            if (startsWith(data, off, len, OLD_PREFIX_BYTES[i])) {
                cur = new byte[NEW_PREFIX_BYTES[i].length + (len - OLD_PREFIX_BYTES[i].length)];
                System.arraycopy(NEW_PREFIX_BYTES[i], 0, cur, 0, NEW_PREFIX_BYTES[i].length);
                System.arraycopy(data, off + OLD_PREFIX_BYTES[i].length, cur, NEW_PREFIX_BYTES[i].length, len - OLD_PREFIX_BYTES[i].length);
                break;
            }
        }
        if (cur == null) {
            boolean found = false;
            int end = off + len;
            for (int i = 0; i < MAPPINGS.length; i++) {
                if (indexOf(data, off, end, OLD_DESC_BYTES[i]) >= 0) {
                    found = true;
                    break;
                }
            }
            if (!found) return null;
            cur = Arrays.copyOfRange(data, off, end);
        }
        for (int i = 0; i < MAPPINGS.length; i++) {
            cur = replaceBytes(cur, OLD_DESC_BYTES[i], NEW_DESC_BYTES[i]);
        }
        return cur;
    }

    private static final class ParsedCP {
        int cpCount;
        int cpEnd;
        int[] tag;
        int[] off;
        int[] len;
        boolean[] isStringUtf8;
        boolean[] isClassUtf8;
        boolean[] isDescUtf8;
    }

    private static ParsedCP parseCP(byte[] cls, String name) throws IOException {
        if (cls.length < 10 || cls[0] != (byte) 0xCA || cls[1] != (byte) 0xFE || cls[2] != (byte) 0xBA || cls[3] != (byte) 0xBE) {
            throw new IOException("Invalid class magic: " + name);
        }
        ParsedCP cp = new ParsedCP();
        cp.cpCount = u2(cls, 8);
        cp.tag = new int[cp.cpCount];
        cp.off = new int[cp.cpCount];
        cp.len = new int[cp.cpCount];
        cp.isStringUtf8 = new boolean[cp.cpCount];
        cp.isClassUtf8 = new boolean[cp.cpCount];
        cp.isDescUtf8 = new boolean[cp.cpCount];

        int pos = 10;
        for (int i = 1; i < cp.cpCount; i++) {
            int t = cls[pos++] & 0xFF;
            cp.tag[i] = t;
            cp.off[i] = pos;
            switch (t) {
                case 1 -> {
                    int l = u2(cls, pos);
                    cp.len[i] = l;
                    pos += 2 + l;
                }
                case 3, 4, 9, 10, 11, 12, 17, 18 -> pos += 4;
                case 5, 6 -> {
                    pos += 8;
                    i++;
                }
                case 7, 8, 16, 19, 20 -> pos += 2;
                case 15 -> pos += 3;
                default -> throw new IOException("Unknown constant pool tag " + t + " in " + name + " at index " + i);
            }
        }
        cp.cpEnd = pos;
        for (int i = 1; i < cp.cpCount; i++) {
            int t = cp.tag[i];
            if (t == 7) {
                int idx = u2(cls, cp.off[i]);
                if (idx > 0 && idx < cp.cpCount && cp.tag[idx] == 1) cp.isClassUtf8[idx] = true;
            } else if (t == 8) {
                int idx = u2(cls, cp.off[i]);
                if (idx > 0 && idx < cp.cpCount && cp.tag[idx] == 1) cp.isStringUtf8[idx] = true;
            } else if (t == 12) {
                int descIdx = u2(cls, cp.off[i] + 2);
                if (descIdx > 0 && descIdx < cp.cpCount && cp.tag[descIdx] == 1) cp.isDescUtf8[descIdx] = true;
            } else if (t == 16) {
                int descIdx = u2(cls, cp.off[i]);
                if (descIdx > 0 && descIdx < cp.cpCount && cp.tag[descIdx] == 1) cp.isDescUtf8[descIdx] = true;
            }
        }
        return cp;
    }

    private static int[] relocateClass(byte[] cls, String name, ByteArrayOutputStream out) throws IOException {
        ParsedCP cp = parseCP(cls, name);
        int changed = 0;
        int overlap = 0;
        out.reset();
        out.write(cls, 0, 10);
        for (int i = 1; i < cp.cpCount; i++) {
            int t = cp.tag[i];
            int p = cp.off[i];
            if (t == 1) {
                int l = cp.len[i];
                boolean mustRewrite = cp.isClassUtf8[i] || cp.isDescUtf8[i];
                if (cp.isStringUtf8[i] && mustRewrite) overlap++;
                boolean skip = cp.isStringUtf8[i] && !mustRewrite;
                byte[] repl = skip ? null : relocateUtf8(cls, p + 2, l);
                if (repl != null) {
                    if (repl.length > 65535) {
                        throw new IOException("UTF8 overflow in " + name + " idx=" + i);
                    }
                    out.write(1);
                    out.write((repl.length >>> 8) & 0xFF);
                    out.write(repl.length & 0xFF);
                    out.write(repl, 0, repl.length);
                    changed++;
                } else {
                    out.write(1);
                    out.write(cls, p, 2 + l);
                }
            } else {
                out.write(t);
                switch (t) {
                    case 3, 4, 9, 10, 11, 12, 17, 18 -> out.write(cls, p, 4);
                    case 5, 6 -> {
                        out.write(cls, p, 8);
                        i++;
                    }
                    case 7, 8, 16, 19, 20 -> out.write(cls, p, 2);
                    case 15 -> out.write(cls, p, 3);
                    default -> throw new IOException("Unexpected tag " + t);
                }
            }
        }
        out.write(cls, cp.cpEnd, cls.length - cp.cpEnd);
        return new int[]{ changed, overlap };
    }

    private static int verifyClass(byte[] cls, String name) throws IOException {
        ParsedCP cp = parseCP(cls, name);
        int bad = 0;
        for (int i = 1; i < cp.cpCount; i++) {
            if (cp.tag[i] != 1) continue;
            boolean mustClean = cp.isClassUtf8[i] || cp.isDescUtf8[i] || !cp.isStringUtf8[i];
            if (!mustClean) continue;
            int start = cp.off[i] + 2;
            int len = cp.len[i];
            int end = start + len;
            for (int m = 0; m < MAPPINGS.length; m++) {
                if (startsWith(cls, start, len, OLD_PREFIX_BYTES[m]) || indexOf(cls, start, end, OLD_DESC_BYTES[m]) >= 0) {
                    String s = new String(cls, start, len, StandardCharsets.UTF_8);
                    System.err.println("UNRELOCATED in " + name + " idx=" + i + " class=" + cp.isClassUtf8[i] + " desc=" + cp.isDescUtf8[i] + " -> " + s);
                    bad++;
                    break;
                }
            }
        }
        return bad;
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("usage: AndroidRelocate <input.jar> <output.jar>");
            System.exit(2);
        }
        Path inPath = Path.of(args[0]);
        Path outPath = Path.of(args[1]);
        Files.createDirectories(outPath.toAbsolutePath().getParent());

        int totalClasses = 0;
        int relocatedClasses = 0;
        int relocatedUtf8 = 0;
        int overlaps = 0;
        int otherEntries = 0;
        ByteArrayOutputStream buf = new ByteArrayOutputStream(32768);

        try (JarFile inJar = new JarFile(inPath.toFile());
             JarOutputStream outJar = new JarOutputStream(new BufferedOutputStream(Files.newOutputStream(outPath)))) {
            for (JarEntry entry : Collections.list(inJar.entries())) {
                String name = entry.getName();
                JarEntry outEntry = new JarEntry(name);
                outEntry.setTime(entry.getTime());
                outJar.putNextEntry(outEntry);
                if (name.endsWith(".class")) {
                    byte[] raw = inJar.getInputStream(entry).readAllBytes();
                    int[] res = relocateClass(raw, name, buf);
                    totalClasses++;
                    if (res[0] > 0) {
                        relocatedClasses++;
                        relocatedUtf8 += res[0];
                    }
                    overlaps += res[1];
                    outJar.write(res[0] > 0 ? buf.toByteArray() : raw);
                } else {
                    if (!entry.isDirectory()) {
                        inJar.getInputStream(entry).transferTo(outJar);
                        otherEntries++;
                    }
                }
                outJar.closeEntry();
            }
        }

        // Self-verify output JAR
        int violations = 0;
        try (JarFile checkJar = new JarFile(outPath.toFile())) {
            for (JarEntry entry : Collections.list(checkJar.entries())) {
                if (!entry.getName().endsWith(".class")) continue;
                byte[] raw = checkJar.getInputStream(entry).readAllBytes();
                violations += verifyClass(raw, entry.getName());
            }
        }
        System.out.printf("AndroidRelocate: %d classes (%d relocated, %d utf8 entries, %d str-overlaps), %d resources, %d violations%n",
            totalClasses, relocatedClasses, relocatedUtf8, overlaps, otherEntries, violations);
        if (violations > 0) {
            throw new IOException("Verification failed with " + violations + " unrelocated desktop references");
        }
    }
}
