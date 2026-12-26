package ga2.client;

import android.content.Context;
import android.util.Log;
import android.view.SurfaceView;
import ga2.android.AndroidHudScaler;
import ga2.android.AndroidPaths;
import ga2.android.ThaiText;
import ga2.server.ChannelServer;
import java.io.IOException;
import kotori.app.AndroidConsole;
import kotori.app.Console;
import kotori.net.ConnectionEngine;

/** Launches the authentic 2008 GetFlix2 66334 engine on Android ART + EGL14 + TCP. */
public final class AndroidClient extends GetAmped2 {
    private static final String TAG = "AndroidClient";
    private static volatile AndroidClient active;
    private static volatile AndroidConsole activeConsole;

    private final boolean hostMode;
    private final String advertisedHost;
    private volatile java.util.function.Consumer<Boolean> onBattleChanged;
    private volatile boolean inBattle;
    private ChannelServer hostServer;
    private ConnectionEngine serverEngine;

    private AndroidClient(boolean hostMode, String advertisedHost) {
        this.hostMode = hostMode;
        this.advertisedHost = advertisedHost != null && !advertisedHost.isEmpty() ? advertisedHost : "127.0.0.1";
    }

    public static AndroidConsole getAndroidConsole() {
        return activeConsole;
    }

    public static synchronized void launch(
            Context ctx,
            SurfaceView surfaceView,
            boolean hostMode,
            String advertisedHost,
            String targetIp,
            Runnable onShowKb,
            Runnable onHideKb,
            java.util.function.Consumer<Boolean> onBattleChanged) {
        if (active != null) {
            active.onBattleChanged = onBattleChanged;
            onBattleChanged.accept(active.inBattle);
            if (activeConsole != null) activeConsole.attachSurfaceView(surfaceView, onShowKb, onHideKb);
            return;
        }
        AndroidPaths.init(ctx);
        System.setProperty("ga2.reso", "0");

        AndroidConsole console = new AndroidConsole();
        console.attachSurfaceView(surfaceView, onShowKb, onHideKb);
        Console.setConsole(console);
        activeConsole = console;

        AndroidClient client = new AndroidClient(hostMode, advertisedHost);
        client.onBattleChanged = onBattleChanged;
        active = client;
        GetAmped2.ga2 = client;

        String connectIp = hostMode ? "127.0.0.1" : (targetIp == null || targetIp.isEmpty() ? "127.0.0.1" : targetIp);
        client.entranceip = new String[]{connectIp};
        Thread gameThread = new Thread(() -> {
            try {
                Log.i(TAG, "Starting GetFlix2 66334 hostMode=" + hostMode + " connectIp=" + connectIp);
                ThaiText.load(ctx.getAssets());
                client.appmain(console, new String[]{"-kxrres", "-kxrgs"});
            } catch (Throwable t) {
                Log.e(TAG, "Game thread crashed", t);
                t.printStackTrace();
            }
        }, "GA2-Main");
        gameThread.setDaemon(true);
        gameThread.start();
    }

    @Override
    void startUp() throws IOException {
        if (this.kwt != null && screenw > 0 && screenh > 0) {
            this.kwt.setCanvasSize(screenw, screenh);
        }
        if (hostMode && hostServer == null) {
            try {
                serverEngine = new ConnectionEngine("GA2.Server");
                hostServer = new ChannelServer(serverEngine, advertisedHost);
            } catch (Throwable t) {
                Log.e(TAG, "Failed to start embedded ChannelServer", t);
                t.printStackTrace();
            }
        }
        super.startUp();
    }

    @Override
    protected void process() {
        if (hostServer != null) {
            try {
                hostServer.updateAllStage();
            } catch (Throwable t) {
                Log.w(TAG, "updateAllStage error: " + t.getMessage());
            }
        }
        super.process();
        AndroidHudScaler.apply(this);
        ga2.stage.StageConnector scene = getStageConnector();
        // The launcher keeps the last connector alive after returning to the title.
        kotori.kwt.Container panel = scene == null ? null : scene.getStagePanel();
        boolean battle = (scene instanceof ga2.stage.ArcadeScene || scene instanceof ga2.stage.StageConnector.EventScene)
                && panel instanceof ga2.stage.ui.ArcadeStagePanel && panel.isVisible()
                && kwt != null && panel.getRootContainer() == kwt.getRootContainer();
        if (battle != inBattle) {
            inBattle = battle;
            onBattleChanged.accept(battle);
        }
    }
}
