import java.io.File;
import java.util.jar.JarFile;
import ga2.data.*;
import ga2.setting.*;
import kotori.io.*;
import kotori.util.ResourceManager;

public class GetFlixCheck {
    public static void main(String[] args) throws Exception {
        int count = 0, drivers = 0;
        try (var jar = new JarFile(args[0])) {
            for (var entry : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                String name = entry.getName().replace('/', '.').replaceFirst("\\.class$", "");
                if (name.startsWith("ga2.client.drv.lwjgl3.") && args.length == 2) drivers++;
                else Class.forName(name, false, GetFlixCheck.class.getClassLoader());
                count++;
            }
        }
        System.out.println("Loaded " + (count-drivers) + "/" + count + " classes on JVM " + Runtime.version() + ", desktop-only=" + drivers);
        Externalizer.setDefault(AmpedExternalizer.getExternalizer());
        File bin = new File(args[1], "bin");
        for (int i = 1; i <= 5; i++) {
            KxrFile kxr = KxrFile.open(new File(bin, i + ".ga2").getPath(), "aoao", "r");
            ResourceManager.addResource(new KxrResource(kxr.getRoot()));
        }
        GameSetting.initSettingForMakePkg(new File(bin, "gs.ga2"));
        FluidSetting.initSetting(new File(bin, "fs.ga2"));
        var gs = GameSetting.getSetting();
        for (String key : new String[]{"nameplate.conf", "chat.conf", "endless.conf"})
            if (GameSetting.packedConf(key) == null) throw new AssertionError(key);
        if (ResourceManager.getResource("/lang/" + gs.language) == null || FluidSetting.getSetting() == null)
            throw new AssertionError("Incomplete settings");
        var fs = FluidSetting.getSetting();
        ChatSetting.reload();
        NameplateSetting.reload();
        float scale = kotori.kwt.UiScaleConfig.getCombatUiScale();
        if (EndlessSetting.getStarterPicks() <= 0 || ChatSetting.bubbleAllLabel.isEmpty()
                || !(scale > 0) || GameOption.getSpeed(GameOption.defaultValue()) != -1f)
            throw new AssertionError("Client options");
        System.out.println("PASS Chat, Nameplate, Endless picks=" + EndlessSetting.getStarterPicks()
                + " UI scale=" + scale + " GameOption default speed");
        long products = count(fs.shop.item), draws = count(fs.gacha), quests = count(gs.quest);
        System.out.println("shop=" + products + " gacha=" + draws + " quests=" + quests);
        if (count != 3103 || gs.version != 66334 || !"tw".equals(gs.language)
                || products == 0 || draws == 0 || quests == 0) throw new AssertionError("Incomplete package");
        System.out.println("PASS version=" + gs.version + " language=" + gs.language + " packed conf=3");
    }

    private static long count(Object[] array) {
        return java.util.Arrays.stream(array).filter(java.util.Objects::nonNull).count();
    }
}
