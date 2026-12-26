package ga2.android;

import android.content.res.AssetManager;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Thai display strings only. Keep package IDs, scripts and network data in their original language. */
public final class ThaiText {
    private static final Map<String, String> labels = new HashMap<>();
    private static final Map<String, String> content = new HashMap<>();
    private ThaiText() {}

    public static void load(AssetManager assets) {
        try {
            read(assets, "th-ui.tsv", labels);
            read(assets, "th-content.tsv", content);
        } catch (IOException e) {
            Log.e("ThaiText", "Cannot read Thai translation", e);
        }
    }

    private static void read(AssetManager assets, String file, Map<String, String> target) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                assets.open(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int tab = line.indexOf('\t');
                if (tab <= 0 || tab == line.length() - 1) continue;
                target.put(line.substring(0, tab).replace("\\\\n", "\n").replace("\\n", "\n"),
                        line.substring(tab + 1).replace("\\\\n", "\n").replace("\\n", "\n"));
            }
        }
    }

    public static void apply(Map<String, String> dict) {
        int applied = 0;
        for (Map.Entry<String, String> entry : labels.entrySet()) {
            if (dict.containsKey(entry.getKey())) {
                dict.put(entry.getKey(), entry.getValue());
                applied++;
            }
        }
        Log.i("ThaiText", "Applied " + applied + " labels, loaded " + content.size() + " content strings");
    }

    public static boolean containsThai(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 'ก' && s.charAt(i) <= '๛') return true;
        }
        return false;
    }

    public static String display(String text) {
        return text == null ? null : content.getOrDefault(text, text);
    }
}
