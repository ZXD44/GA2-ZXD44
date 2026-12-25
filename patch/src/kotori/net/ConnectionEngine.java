package kotori.net;

import java.nio.channels.Selector;
import java.util.concurrent.LinkedBlockingQueue;
import kotori.kwt.KWTManager;
import kotori.util.AdjustableClock;

public class ConnectionEngine {
    final AdjustableClock clock = new AdjustableClock(KWTManager.getClock());
    private final LinkedBlockingQueue<Runnable> inbox = new LinkedBlockingQueue<>();

    public ConnectionEngine(String name) {
        Thread worker = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try { inbox.take().run(); }
                catch (InterruptedException e) { return; }
                catch (Exception e) { e.printStackTrace(); }
            }
        }, name);
        worker.setDaemon(true);
        worker.start();
    }

    public AdjustableClock getClock() { return clock; }
    public Selector getSelector() { return null; }
    void enqueue(Runnable task) { inbox.add(task); }
    void registerAndWait(Object o) { throw new UnsupportedOperationException("Only local connections are available"); }
    void registerDelay(Object o) { throw new UnsupportedOperationException("Only local connections are available"); }
}
