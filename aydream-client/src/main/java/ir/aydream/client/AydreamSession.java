package ir.aydream.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Owns everything the dashboard needs from the network: config, live bot state,
 * GitHub Actions state and update state. All state is mutated on the Minecraft
 * main thread (results are marshalled by {@link AydreamApiService}), so the
 * screen only reads state and reacts to change notifications.
 */
public final class AydreamSession {
    /** What kind of state changed, so the screen can decide whether to rebuild its widgets. */
    public enum Scope { LISTS, INVENTORY, ACTIONS, UPDATE, LOGS, BOT }

    private static final long STATUS_INTERVAL_MS = 1000L;
    private static final long ACTIONS_INTERVAL_MS = 10_000L;
    private static final long UPDATE_INTERVAL_MS = 300_000L;
    private static final long LOG_INTERVAL_MS = 1000L;
    private static final int MAX_LOG_LINES = 200;

    private final Path gameDirectory;
    private final Consumer<Scope> listener;
    private final Executor mainThread;
    private final HttpClient http = HttpClient.newHttpClient();
    private final AydreamApiClient transport = new AydreamApiClient(http);
    private final AydreamApiService service;
    private final AydreamBotState botState = new AydreamBotState();
    private final AydreamActionsState actions = new AydreamActionsState();

    private volatile AydreamConfig config;
    private volatile String settingsMessage = "";
    private volatile AydreamUpdater.UpdateInfo updateInfo = AydreamUpdater.UpdateInfo.none();
    private volatile String updateMessage = "";
    private volatile boolean downloading = false;
    private volatile boolean disposed = false;

    private long nextStatusRefresh = 0L;
    private long nextActionsRefresh = 0L;
    private long nextUpdateCheck = 0L;
    private long commandSequence = 0L;
    private long nextLogRefresh = 0L;
    private volatile AydreamJson.SettingsSnapshot botSettings = null;
    private volatile String botSettingsMessage = "";

    public AydreamSession(Path gameDirectory, Consumer<Scope> listener) {
        this.gameDirectory = gameDirectory;
        this.listener = listener;
        this.mainThread = task -> MinecraftClient.getInstance().execute(task);
        this.service = new AydreamApiService(http, mainThread);
        this.config = AydreamConfig.load(gameDirectory);
    }

    public AydreamBotState botState() { return botState; }
    public AydreamActionsState actions() { return actions; }
    public AydreamConfig config() { return config; }
    public String settingsMessage() { return settingsMessage; }
    public AydreamUpdater.UpdateInfo updateInfo() { return updateInfo; }
    public String updateMessage() { return updateMessage; }
    public AydreamJson.SettingsSnapshot botSettings() { return botSettings; }
    public String botSettingsMessage() { return botSettingsMessage; }

    public void clearUpdateMessage() { updateMessage = ""; }

    /** Called when the screen closes: late responses must no longer touch anything. */
    public void dispose() {
        disposed = true;
        service.invalidateAll();
    }

    // ---------------------------------------------------------------- config

    public boolean saveConfig(String url, String token, String githubToken) {
        AydreamConfig next = new AydreamConfig(url, token, githubToken);
        boolean saved = AydreamConfig.save(gameDirectory, next);
        config = next;
        onConfigChanged();
        settingsMessage = saved ? "Saved" : "Save failed";
        return saved;
    }

    public void resetConfig() {
        saveConfig(AydreamConfig.DEFAULT_API_URL, "", "");
        settingsMessage = "Reset";
    }

    public void testConnection(String url, String token, String githubToken) {
        saveConfig(url, token, githubToken);
        settingsMessage = "Testing...";
        refreshStatus(true);
    }

    private void onConfigChanged() {
        service.invalidateAll();
        nextStatusRefresh = 0L;
        nextActionsRefresh = 0L;
        nextLogRefresh = 0L;
        actions.dispatching = false;
        actions.running = false;
        downloading = false;
    }

    // ------------------------------------------------------------ bot status

    public void forceRefresh() {
        refreshStatus(true);
        settingsMessage = "Refreshed";
    }

    public void refreshStatus(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now < nextStatusRefresh) return;
        nextStatusRefresh = now + STATUS_INTERVAL_MS;

        HttpRequest request = apiRequest("status", "/api/status", "GET", null);
        if (request == null) return;

        service.send("status", request, result -> {
            if (!result.ok() || result.status() != 200) {
                botState.apiOnline = false;
                settingsMessage = result.describe();
                return;
            }
            AydreamJson.StatusSnapshot snapshot = AydreamJson.parseStatus(result.body());
            boolean changed = !snapshot.players().equals(botState.nearbyPlayers)
                || !snapshot.homes().equals(botState.savedHomes);
            botState.nearbyPlayers = snapshot.players();
            botState.savedHomes = snapshot.homes();
            botState.botHealth = snapshot.health();
            botState.botFood = snapshot.food();
            botState.botTask = snapshot.task();
            botState.botBusy = snapshot.busy();
            botState.lastActivity = snapshot.lastActivity();
            botState.connectionState = snapshot.connectionState();
            botState.connectionReason = snapshot.connectionReason();
            botState.retryIn = snapshot.retryIn();
            if (!snapshot.position().equals("--")) botState.botPosition = snapshot.position();
            botState.apiOnline = true;
            settingsMessage = "Connected";
            if (changed) notifyChange(Scope.LISTS);
        });
    }

    public void refreshInventory() {
        HttpRequest request = apiRequest("inventory", "/api/inventory", "GET", null);
        if (request == null) {
            botState.inventoryItems = List.of();
            return;
        }
        service.send("inventory", request, result -> {
            if (!result.ok() || result.status() != 200) return;
            AydreamJson.InventorySnapshot snapshot = AydreamJson.parseInventory(result.body());
            botState.inventoryItems = snapshot.items();
            botState.heldItem = snapshot.heldItem();
            notifyChange(Scope.INVENTORY);
        });
    }

    // -------------------------------------------------------------- commands

    public void runCommand(String command) {
        long sequence = ++commandSequence;
        HttpRequest request = apiRequest(null, "/api/action", "POST", AydreamJson.commandBody(command));
        if (request == null) {
            botState.actionMessage = settingsMessage;
            botState.actionResponses = List.of();
            return;
        }
        botState.actionMessage = "Running: " + command;
        service.send(null, request, result -> {
            boolean latest = sequence == commandSequence;
            if (result.ok()) {
                List<String> messages = AydreamJson.stringArray(result.body(), "messages");
                if (latest) {
                    botState.actionResponses = messages;
                    botState.actionMessage = "Done: " + command;
                }
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null) {
                    for (String message : messages) {
                        client.player.sendMessage(Text.literal("[Aydream] " + message), false);
                    }
                }
            } else if (latest) {
                botState.actionResponses = List.of();
                botState.actionMessage = result.kind() == AydreamApiResult.Kind.HTTP_ERROR ? "Action failed" : result.describe();
            }
        });
    }

    private HttpRequest apiRequest(String channel, String path, String method, String body) {
        AydreamConfig current = config;
        HttpRequest request = transport.buildRequest(current.apiUrl(), current.apiToken(), path, method, body);
        if (request == null) {
            botState.apiOnline = false;
            settingsMessage = current.apiToken().isBlank() ? "API token missing" : "Invalid API URL";
            if (channel != null) service.cancel(channel);
        }
        return request;
    }

    // ------------------------------------------------------- logs and chat

    public void refreshLogs(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now < nextLogRefresh) return;
        nextLogRefresh = now + LOG_INTERVAL_MS;

        long since = botState.logLast;
        HttpRequest request = apiRequest("logs", "/api/logs?since=" + since + "&limit=100", "GET", null);
        if (request == null) return;

        service.send("logs", request, result -> {
            if (!result.ok() || result.status() != 200) return;
            AydreamJson.LogSnapshot snapshot = AydreamJson.parseLogs(result.body());
            List<String> merged;
            if (snapshot.last() < botState.logLast) {
                merged = new java.util.ArrayList<>(snapshot.lines());   // bot restarted, ids started over
            } else {
                merged = new java.util.ArrayList<>(botState.logLines);
                merged.addAll(snapshot.lines());
            }
            while (merged.size() > MAX_LOG_LINES) merged.remove(0);
            botState.logLines = List.copyOf(merged);
            botState.logLast = snapshot.last();
            if (!snapshot.lines().isEmpty()) notifyChange(Scope.LOGS);
        });
    }

    /** "/home" runs a server command, anything else is chat. */
    public void sendChat(String text) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) return;
        String command = value.startsWith("/") ? "!cmd " + value.substring(1) : "!say " + value;
        HttpRequest request = apiRequest(null, "/api/action", "POST", AydreamJson.commandBody(command));
        if (request == null) {
            botState.actionMessage = settingsMessage;
            return;
        }
        botState.actionMessage = "Sending...";
        service.send(null, request, result -> {
            botState.actionMessage = result.ok() ? "Sent" : (result.kind() == AydreamApiResult.Kind.HTTP_ERROR ? "Bot is offline" : result.describe());
            refreshLogs(true);
        });
    }

    public void clearLogs() {
        botState.logLines = List.of();
    }

    // --------------------------------------------- connection and bot settings

    public void reconnectBot() {
        HttpRequest request = apiRequest(null, "/api/reconnect", "POST", "{}");
        if (request == null) {
            botState.actionMessage = settingsMessage;
            return;
        }
        botState.actionMessage = "Reconnecting...";
        service.send(null, request, result -> {
            botState.actionMessage = result.ok() ? "Reconnect started" : result.describe();
            refreshStatus(true);
            refreshLogs(true);
        });
    }

    public void loadBotSettings() {
        HttpRequest request = apiRequest("bot-settings", "/api/settings", "GET", null);
        if (request == null) {
            botSettingsMessage = settingsMessage;
            notifyChange(Scope.BOT);
            return;
        }
        botSettingsMessage = "Loading...";
        service.send("bot-settings", request, result -> {
            if (result.ok() && result.status() == 200) {
                botSettings = AydreamJson.parseSettings(result.body());
                botSettingsMessage = "";
            } else {
                botSettingsMessage = result.describe();
            }
            notifyChange(Scope.BOT);
        });
    }

    public record BotForm(String host, String port, String username, String version,
                          String controller, String redirectCommand, String password) {}

    public void saveBotSettings(BotForm form, boolean reconnect) {
        String body = AydreamJson.settingsBody(form.host(), form.port(), form.username(), form.version(),
            form.controller(), form.redirectCommand(), form.password(), reconnect);
        HttpRequest request = apiRequest(null, "/api/settings", "POST", body);
        if (request == null) {
            botSettingsMessage = settingsMessage;
            return;
        }
        botSettingsMessage = "Saving...";
        service.send(null, request, result -> {
            if (result.ok()) {
                botSettingsMessage = reconnect ? "Saved, reconnecting..." : "Saved";
                if (reconnect) refreshStatus(true);
                loadBotSettings();
            } else if (result.kind() == AydreamApiResult.Kind.HTTP_ERROR) {
                String error = AydreamJson.errorMessage(result.body());
                botSettingsMessage = error.isEmpty() ? "Rejected: HTTP " + result.status() : "Rejected: " + error;
                notifyChange(Scope.BOT);
            } else {
                botSettingsMessage = result.describe();
                notifyChange(Scope.BOT);
            }
        });
    }

    // -------------------------------------------------------- GitHub Actions

    public void refreshGithubActions(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now < nextActionsRefresh) return;
        nextActionsRefresh = now + ACTIONS_INTERVAL_MS;

        HttpRequest request = githubRequest("github-runs",
            "/actions/workflows/" + AydreamGithub.WORKFLOW_FILE + "/runs?per_page=1", "GET", null);
        if (request == null) return;

        service.send("github-runs", request, result -> {
            if (!result.ok() || result.status() != 200) {
                actions.status = githubFailure("Refresh failed", result);
                actions.log = failureLog(result, "Could not load workflow runs.");
                return;
            }
            String body = result.body();
            String id = AydreamJson.firstArrayObjectNumber(body, "workflow_runs", "id");
            String status = AydreamJson.firstArrayObjectValue(body, "workflow_runs", "status");
            String conclusion = AydreamJson.firstArrayObjectValue(body, "workflow_runs", "conclusion");
            String title = AydreamJson.firstArrayObjectValue(body, "workflow_runs", "display_title");
            String branch = AydreamJson.firstArrayObjectValue(body, "workflow_runs", "head_branch");

            long runId = parseLong(id);
            boolean running = "in_progress".equals(status) || "queued".equals(status) || "requested".equals(status);
            boolean changed = running != actions.running;
            actions.activeRunId = runId;
            actions.running = running;
            actions.status = status.isBlank()
                ? "No workflow runs found"
                : status + (conclusion.isBlank() || "null".equals(conclusion) ? "" : " / " + conclusion);
            actions.log = (title.isBlank() ? "Latest workflow run" : title)
                + (branch.isBlank() ? "" : " [" + branch + "]")
                + (runId > 0 ? "  #" + runId : "");
            if (changed) notifyChange(Scope.ACTIONS);
        });
    }

    public void runGithubWorkflow() {
        if (actions.busy()) return;
        HttpRequest request = githubRequest(null,
            "/actions/workflows/" + AydreamGithub.WORKFLOW_FILE + "/dispatches", "POST", AydreamJson.dispatchBody("main"));
        if (request == null) return;
        actions.dispatching = true;
        actions.status = "Dispatching workflow...";
        actions.log = "Starting " + AydreamGithub.WORKFLOW_FILE;
        notifyChange(Scope.ACTIONS);
        service.send(null, request, result -> {
            actions.dispatching = false;
            if (result.ok()) {
                actions.status = "Workflow dispatched";
                actions.log = "Workflow started. Refresh to see its run.";
            } else {
                actions.status = githubFailure("Run failed", result);
                actions.log = failureLog(result, "GitHub rejected the request.");
            }
            nextActionsRefresh = 0L;
            notifyChange(Scope.ACTIONS);
        });
    }

    public void stopGithubWorkflow() {
        if (actions.activeRunId <= 0L) {
            actions.status = "No active run found";
            actions.log = "Refresh the workflow status first.";
            return;
        }
        HttpRequest request = githubRequest(null, "/actions/runs/" + actions.activeRunId + "/cancel", "POST", "{}");
        if (request == null) return;
        actions.status = "Stopping workflow...";
        service.send(null, request, result -> {
            if (result.ok() && result.status() == 202) {
                actions.status = "Cancel requested";
                actions.log = "Cancel requested";
            } else {
                actions.status = githubFailure("Stop failed", result);
                actions.log = failureLog(result, actions.status);
            }
            nextActionsRefresh = 0L;
            notifyChange(Scope.ACTIONS);
        });
    }

    private HttpRequest githubRequest(String channel, String path, String method, String body) {
        HttpRequest request = AydreamGithub.request(config.githubToken(), path, method, body);
        if (request == null) {
            actions.status = "GitHub token missing";
            actions.log = "Add a GitHub token in Settings.";
            if (channel != null) service.cancel(channel);
        }
        return request;
    }

    private static String githubFailure(String prefix, AydreamApiResult result) {
        return switch (result.kind()) {
            case HTTP_ERROR -> prefix + ": HTTP " + result.status();
            case TIMEOUT -> "GitHub timed out";
            default -> "GitHub offline";
        };
    }

    private static String failureLog(AydreamApiResult result, String fallback) {
        if (result.kind() == AydreamApiResult.Kind.HTTP_ERROR) {
            return result.body().isBlank() ? fallback : result.body();
        }
        return result.message() == null || result.message().isBlank() ? fallback : result.message();
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (Exception ignored) {
            return 0L;
        }
    }

    // --------------------------------------------------------------- updates

    public void checkForUpdates(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && now < nextUpdateCheck) return;
        nextUpdateCheck = now + UPDATE_INTERVAL_MS;
        service.send("update", AydreamUpdater.releaseRequest(), result -> {
            updateInfo = result.ok() && result.status() == 200
                ? AydreamUpdater.parseRelease(result.body())
                : AydreamUpdater.UpdateInfo.none();
            notifyChange(Scope.UPDATE);
        });
    }

    public void downloadUpdate() {
        if (downloading) return;
        downloading = true;
        updateMessage = "Downloading...";
        AydreamUpdater.download(http, updateInfo, result -> mainThread.execute(() -> {
            downloading = false;
            if (disposed) return;
            updateMessage = result;
            if (result.equals("Update downloaded")) AydreamUpdater.markDownloaded(updateInfo.version());
            notifyChange(Scope.UPDATE);
        }));
    }

    public void restartAndUpdate() {
        if (downloading) return;
        downloading = true;
        updateMessage = "Preparing update...";
        AydreamUpdater.download(http, updateInfo, result -> mainThread.execute(() -> {
            downloading = false;
            if (disposed) return;
            if (!result.equals("Update downloaded")) {
                updateMessage = result;
                return;
            }
            try {
                MinecraftClient client = MinecraftClient.getInstance();
                AydreamUpdater.scheduleReplacement(client.runDirectory.toPath(), updateInfo.version());
                client.scheduleStop();
            } catch (Exception error) {
                updateMessage = "Restart failed";
            }
        }));
    }

    private void notifyChange(Scope scope) {
        if (!disposed) listener.accept(scope);
    }
}
