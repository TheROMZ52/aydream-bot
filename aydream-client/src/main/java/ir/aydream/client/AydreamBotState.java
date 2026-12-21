package ir.aydream.client;

import java.util.List;

/**
 * Thread-safe snapshot state shared by the screen and asynchronous API callbacks.
 */
public final class AydreamBotState {
    public volatile boolean apiOnline = false;
    public volatile String botTask = "offline";
    public volatile String botHealth = "--";
    public volatile String botFood = "--";
    public volatile String botPosition = "--";
    public volatile List<String> nearbyPlayers = List.of();
    public volatile List<String> savedHomes = List.of();
    public volatile List<String> inventoryItems = List.of();
    public volatile String heldItem = "empty";
    public volatile String actionMessage = "";
    public volatile List<String> actionResponses = List.of();
    public volatile String lastActivity = "--";
    public volatile String botBusy = "--";
    public volatile String connectionState = "unknown";
    public volatile String connectionReason = "";
    public volatile int retryIn = 0;
    public volatile List<String> logLines = List.of();
    public volatile long logLast = 0L;
}
