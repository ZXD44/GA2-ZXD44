package kotori.io;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.StreamCorruptedException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** Android-safe JarSource that synthesizes virtual directories when APK tools strip trailing-'/' entries. */
public class JarSource {
    File filepath;
    JarFile jar;
    JarEntry[] entries;
    JarResource root;

    public JarSource(File f) throws IOException {
        this.filepath = f;
        this.jar = new JarFile(f);
        ArrayList<JarEntry> list = new ArrayList<>();
        Enumeration<JarEntry> e = this.jar.entries();
        while (e.hasMoreElements()) {
            list.add(e.nextElement());
        }
        this.entries = list.toArray(new JarEntry[0]);
        this.root = new JarResource(this);
    }

    public JarResource getRoot() {
        return this.root;
    }

    Resource[] getJarList(String path) {
        String prefix = (path == null || path.isEmpty() || path.endsWith("/"))
                ? (path == null ? "" : path)
                : (path + "/");
        LinkedHashSet<String> seenDirs = new LinkedHashSet<>();
        ArrayList<JarResource> a = new ArrayList<>();
        for (JarEntry e : this.entries) {
            String s = e.getName();
            if (!s.startsWith(prefix) || s.length() <= prefix.length()) continue;
            int slash = s.indexOf('/', prefix.length());
            if (slash < 0) {
                a.add(new JarResource(this, e));
            } else {
                String dirPath = s.substring(0, slash + 1);
                if (seenDirs.add(dirPath)) {
                    a.add(new JarResource(this, dirPath));
                }
            }
        }
        return a.toArray(new JarResource[0]);
    }

    public class JarResource extends Resource {
        JarEntry entry;
        String path;

        JarResource(JarSource owner) {
            this.name = "/";
            this.path = "";
            this.isdir = true;
        }

        JarResource(JarSource owner, String dirPath) {
            this.entry = null;
            this.path = dirPath;
            this.isdir = true;
            this.name = dirPath.substring(dirPath.lastIndexOf('/', dirPath.length() - 2) + 1, dirPath.length() - 1);
        }

        JarResource(JarSource owner, JarEntry e) {
            this.entry = e;
            this.path = e.getName();
            this.isdir = e.isDirectory();
            this.name = this.isdir
                    ? this.path.substring(this.path.lastIndexOf('/', this.path.length() - 2) + 1, this.path.length() - 1)
                    : this.path.substring(this.path.lastIndexOf('/') + 1);
        }

        @Override
        public InputStream getInputStream() {
            if (this.entry == null) return null;
            try {
                return JarSource.this.jar.getInputStream(this.entry);
            } catch (Exception e) {
                return null;
            }
        }

        @Override
        public void loadContent() {
            if (this.entry == null) return;
            try {
                try (BufferedInputStream bis = new BufferedInputStream(JarSource.this.jar.getInputStream(this.entry));
                     ExternalizerInputStream eis = new ExternalizerInputStream(bis)) {
                    this.cache = eis.readObject();
                } catch (StreamCorruptedException sce) {
                    try (InputStream is = JarSource.this.jar.getInputStream(this.entry)) {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream(
                                this.entry.getSize() > 0 ? (int) this.entry.getSize() : 4096);
                        byte[] buf = new byte[4096];
                        int n;
                        while ((n = is.read(buf)) >= 0) baos.write(buf, 0, n);
                        this.cache = baos.toByteArray();
                    }
                }
            } catch (Exception e) {
                System.out.println("Resource[" + String.valueOf(this.entry) + "] loading error.");
                System.out.println("path:" + this.name);
                e.printStackTrace();
            }
        }

        @Override
        public void loadList() {
            this.list = JarSource.this.getJarList(this.path);
            for (int l = 0; l < this.list.length; ++l) {
                this.list[l].parent = this;
            }
        }

        @Override public Resource create(String name, Object o) { return null; }
        @Override public void update(Object o) {}
        @Override public void delete() {}
    }
}
