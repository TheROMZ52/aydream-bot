package ir.aydream.client;

/** State of the GitHub Actions page; only mutated on the Minecraft main thread. */
public final class AydreamActionsState {
    public volatile String status = "Not checked";
    public volatile String log = "Open GitHub Actions to load the latest workflow status.";
    public volatile long activeRunId = 0L;
    /** Latest known run is queued or in progress. */
    public volatile boolean running = false;
    /** A dispatch request is currently in flight. */
    public volatile boolean dispatching = false;

    public boolean busy() {
        return running || dispatching;
    }
}
