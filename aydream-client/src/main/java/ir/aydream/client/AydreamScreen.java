package ir.aydream.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import java.util.ArrayList;
import java.util.List;

public class AydreamScreen extends Screen {
    private final Screen parent;
    private String category = "dashboard";
    private int page = 0;
    private String apiBaseUrl = "http://127.0.0.1:31880";
    private String apiToken = "";
    private String githubToken = "";
    private net.minecraft.client.gui.widget.TextFieldWidget githubTokenField;
    private volatile String actionsStatus = "Not checked";
    private volatile String actionsLog = "Open GitHub Actions to load the latest workflow status.";
    private volatile long activeRunId = 0L;
    private volatile boolean actionsBusy = false;
    private long nextActionsRefresh = 0L;
    private net.minecraft.client.gui.widget.TextFieldWidget urlField;
    private net.minecraft.client.gui.widget.TextFieldWidget tokenField;
    private volatile String settingsMessage = "";
    private final HttpClient apiClient = HttpClient.newHttpClient();
    private volatile boolean apiOnline = false;
    private volatile String botTask = "offline";
    private volatile String botHealth = "--";
    private volatile String botFood = "--";
    private volatile String botPosition = "--";
    private volatile List<String> nearbyPlayers = List.of();
    private volatile List<String> savedHomes = List.of();
    private volatile List<String> inventoryItems = List.of();
    private volatile String heldItem = "empty";
    private volatile String actionMessage = "";
    private volatile List<String> actionResponses = List.of();
    private volatile String lastActivity = "--";
    private volatile String botBusy = "--";
    private volatile AydreamUpdater.UpdateInfo updateInfo = AydreamUpdater.UpdateInfo.none();
    private volatile String updateMessage = "";
    private long nextRefresh = 0L;
    private long nextUpdateCheck = 0L;

    private static final int PANEL = 0xD91A1D26;
    private static final int PANEL_LIGHT = 0xE0262935;
    private static final int GLASS = 0xB82A2E3A;
    private static final int ACCENT = 0xFF8B5CF6;
    private static final int ACCENT_SOFT = 0x338B5CF6;
    private static final int TEXT = 0xFFF5F5F7;
    private static final int MUTED = 0xFF9FA3B2;

    private static final String[] SIDEBAR_LABELS = {"Dashboard", "Players", "Movement", "Combat", "Homes", "Automation", "Activity", "Inventory", "Info", "GitHub Actions", "Settings"};
    private static final String[] SIDEBAR_VALUES = {"dashboard", "players", "movement", "combat", "homes", "automation", "activity", "inventory", "info", "actions", "settings"};

    public AydreamScreen(Screen parent) {
        super(Text.literal("Aydream Client"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearChildren();
        loadConfig();
        buildSidebar();
        if (category.equals("dashboard")) {
            buildDashboard();
            checkForUpdates();
            refreshStatus();
        } else {
            buildCategory();
        }
        addButton(Math.max(8, width - 82), 27, 68, 24, "Close", this::close);
    }

    private void buildDashboard() {
        int left = contentLeft() + 16;
        int available = Math.max(240, width - left - 34);
        int gap = 10;
        int buttonW = Math.max(86, (available - gap * 2) / 3);
        int top = 252;
        int[] columns = {left, left + buttonW + gap, left + (buttonW + gap) * 2};

        addButton(columns[0], top, buttonW, 28, "Movement", () -> open("movement"));
        addButton(columns[1], top, buttonW, 28, "Combat", () -> open("combat"));
        addButton(columns[2], top, buttonW, 28, "Homes", () -> open("homes"));
        addButton(columns[0], top + 36, buttonW, 28, "Automation", () -> open("automation"));
        addButton(columns[1], top + 36, buttonW, 28, "Inventory", () -> open("inventory"));
        addButton(columns[2], top + 36, buttonW, 28, "Players", () -> open("players"));
        addButton(columns[0], top + 82, buttonW, 28, "Quick Follow", () -> {
            if (!nearbyPlayers.isEmpty()) apiAction("!follow " + extractPlayerName(nearbyPlayers.get(0)));
        });
        addButton(columns[1], top + 82, buttonW, 28, "Stop Everything", () -> apiAction("!stop"));
        addButton(columns[2], top + 82, buttonW, 28, "Refresh", this::forceRefresh);
        addButton(columns[0], top + 118, buttonW, 28, "Settings", () -> open("settings"));
        addButton(columns[1], top + 118, buttonW, 28, updateInfo.available() ? "Update Ready" : "Updates", this::openUpdates);
        addButton(columns[2], top + 118, buttonW, 28, "Activity", () -> open("activity"));
    }

    private void buildSidebar() {
        int x = 20;
        int y = 76;
        int spacing = 23;
        int buttonWidth = Math.max(94, sidebarWidth() - 28);
        for (int i = 0; i < SIDEBAR_LABELS.length; i++) {
            String value = SIDEBAR_VALUES[i];
            addButton(x, y + i * spacing, buttonWidth, 20, SIDEBAR_LABELS[i], () -> open(value));
        }
    }

    private int dashboardPanelWidth() {
        return Math.min(760, Math.max(320, width - 40));
    }

    private int sidebarSpacing() {
        int available = Math.max(280, height - 120);
        return Math.max(29, Math.min(38, available / SIDEBAR_LABELS.length));
    }

    private int sidebarWidth() {
        return Math.max(112, Math.min(148, width / 4));
    }

    private int contentLeft() {
        return sidebarWidth() + 12;
    }

    private int contentWidth() {
        return Math.max(220, width - contentLeft() - 20);
    }

    private void buildCategory() {
        int left = contentLeft() + 15;
        int top = 132;
        if (category.startsWith("player:")) {
            buildPlayerDetail(category.substring(7));
            return;
        }
        if (category.equals("actions")) {
            buildActions();
            return;
        }
        if (category.equals("settings")) {
            buildSettings();
            return;
        }
        if (category.equals("updates")) {
            buildUpdates();
            return;
        }
        if (category.equals("players")) {
            buildPlayers();
            return;
        }
        if (category.equals("inventory")) {
            buildInventory();
            return;
        }
        if (category.equals("homes")) {
            buildHomes();
            return;
        }
        if (category.equals("automation")) {
            buildAutomation();
            return;
        }
        if (category.equals("activity")) {
            buildActivity();
            return;
        }

        List<Entry> entries = new ArrayList<>();

        switch (category) {
            case "movement" -> entries.addAll(List.of(
                e("Follow", "!follow"),
                e("Come", "!come"),
                e("Wander", "!wander"),
                e("Autopilot On", "!autopilot on"),
                e("Autopilot Off", "!autopilot off"),
                e("Sprint On", "!sprint on"),
                e("Sprint Off", "!sprint off"),
                e("Sneak On", "!sneak on"),
                e("Sneak Off", "!sneak off"),
                e("Jump", "!jump 2"),
                e("Stop", "!stop")
            ));
            case "combat" -> entries.addAll(List.of(
                e("Weapon", "!weapon"),
                e("Totem", "!totem"),
                e("Attack", "!attack"),
                e("Status", "!status"),
                e("Stop Combat", "!stop")
            ));
            case "homes" -> entries.addAll(List.of(
                e("Home", "!home"),
                e("Set Home", "!sethome"),
                e("Delete Home", "!delhome"),
                e("Where", "!coords")
            ));
            case "automation" -> entries.addAll(List.of(
                e("Auto Eat", "!eat"),
                e("Autopilot On", "!autopilot on"),
                e("Autopilot Off", "!autopilot off"),
                e("Clear Tasks", "!clear"),
                e("Stop", "!stop")
            ));
            case "inventory" -> entries.addAll(List.of(
                e("Inventory", "!inv"),
                e("Armor", "!armor"),
                e("Best Weapon", "!weapon"),
                e("Best Tool", "!tool"),
                e("Eat", "!eat"),
                e("Hand", "!hand"),
                e("Clear", "!clear")
            ));
            case "info" -> entries.addAll(List.of(
                e("Players", "!players"),
                e("Health", "!health"),
                e("Near", "!near 10"),
                e("Status", "!status"),
                e("Position", "!coords"),
                e("Time", "!time"),
                e("Look", "!look"),
                e("Scan", "!scan 16")
            ));
        }

        int perPage = 10;
        int start = page * perPage;
        int end = Math.min(start + perPage, entries.size());

        for (int i = start; i < end; i++) {
            Entry entry = entries.get(i);
            int col = (i - start) % 2;
            int row = (i - start) / 2;
            addButton(left + col * 205, top + row * 34, 195, 28, entry.label, () -> apiAction(entry.command));
        }

        if (start > 0) {
            addButton(left, top + 178, 80, 24, "<", () -> {
                page--;
                init();
            });
        }

        if (end < entries.size()) {
            addButton(left + 90, top + 178, 80, 24, ">", () -> {
                page++;
                init();
            });
        }
    }

    private void buildPlayers() {
        int left = contentLeft() + 15;
        int top = 132;

        if (nearbyPlayers.isEmpty()) {
            contextText = apiOnline ? "No players detected." : "Bot API is offline.";
            return;
        }

        int start = page * 6;
        int end = Math.min(start + 6, nearbyPlayers.size());

        for (int i = start; i < end; i++) {
            String display = nearbyPlayers.get(i);
            String player = extractPlayerName(display);
            int index = i - start;
            int col = index % 2;
            int row = index / 2;
            int x = left + col * 215;
            int y = top + row * 64;

            addButton(x, y, 200, 28, player, () -> openPlayer(player));
            addButton(x, y + 32, 62, 24, "Follow", () -> apiAction("!follow " + player));
            addButton(x + 68, y + 32, 62, 24, "Come", () -> apiAction("!come " + player));
            addButton(x + 136, y + 32, 64, 24, "Attack", () -> apiAction("!attack " + player));
        }

        if (start > 0) {
            addButton(left, top + 200, 80, 24, "<", () -> {
                page--;
                init();
            });
        }
        if (end < nearbyPlayers.size()) {
            addButton(left + 90, top + 200, 80, 24, ">", () -> {
                page++;
                init();
            });
        }
    }

    private void openPlayer(String player) {
        category = "player:" + player;
        page = 0;
        init();
    }

    private void buildPlayerDetail(String player) {
        int left = contentLeft() + 35;
        int top = 132;
        contextText = findPlayerDisplay(player);

        addButton(left, top, 185, 30, "Follow", () -> apiAction("!follow " + player));
        addButton(left + 200, top, 185, 30, "Come", () -> apiAction("!come " + player));
        addButton(left, top + 40, 185, 30, "Attack", () -> apiAction("!attack " + player));
        addButton(left + 200, top + 40, 185, 30, "Look At", () -> apiAction("!look " + player));
        addButton(left, top + 80, 185, 30, "Stop", () -> apiAction("!stop"));
        addButton(left + 200, top + 80, 185, 30, "Back", () -> open("players"));
    }

    private String findPlayerDisplay(String player) {
        for (String value : nearbyPlayers) {
            if (extractPlayerName(value).equalsIgnoreCase(player)) return value;
        }
        return player;
    }

    private void buildHomes() {
        int left = contentLeft() + 15;
        int top = 132;
        addButton(left, top, 185, 28, "Save Current", () -> apiAction("!sethome"));
        addButton(left + 195, top, 185, 28, "Refresh", this::forceRefresh);
        addButton(left + 390, top, 185, 28, "Home", () -> apiAction("!home"));

        if (savedHomes.isEmpty()) {
            contextText = apiOnline ? "No saved homes." : "Bot API is offline.";
            return;
        }

        for (int i = 0; i < savedHomes.size(); i++) {
            String home = savedHomes.get(i);
            int col = i % 2;
            int row = i / 2;
            int x = left + col * 290;
            int y = top + 42 + row * 48;
            addButton(x, y, 185, 28, "Go: " + home, () -> apiAction("!home " + home));
            addButton(x + 190, y, 75, 28, "Delete", () -> apiAction("!delhome " + home));
        }
    }

    private void buildAutomation() {
        int left = contentLeft() + 15;
        int top = 190;
        addButton(left, top, 185, 28, "Auto Eat", () -> apiAction("!eat"));
        addButton(left + 195, top, 185, 28, "Autopilot On", () -> apiAction("!autopilot on"));
        addButton(left + 390, top, 185, 28, "Autopilot Off", () -> apiAction("!autopilot off"));
        addButton(left, top + 40, 185, 28, "Wander", () -> apiAction("!wander"));
        addButton(left + 195, top + 40, 185, 28, "Clear Tasks", () -> apiAction("!clear"));
        addButton(left + 390, top + 40, 185, 28, "Stop Everything", () -> apiAction("!stop"));
        addButton(left, top + 80, 185, 28, "Refresh Status", this::forceRefresh);
        contextText = "Task: " + botTask + "  |  Busy: " + botBusy;
    }

    private void buildActivity() {
        int left = contentLeft() + 15;
        int top = 132;
        addButton(left, top, 185, 28, "Refresh", this::forceRefresh);
        addButton(left + 195, top, 185, 28, "Stop", () -> apiAction("!stop"));
        addButton(left + 390, top, 185, 28, "Clear", () -> apiAction("!clear"));
        contextText = "Last activity: " + lastActivity;
    }

    private void buildInventory() {
        if (inventoryItems.isEmpty()) refreshInventory();
        int left = contentLeft() + 15;
        int top = 170;

        addButton(left, top, 190, 28, "Refresh Inventory", this::refreshInventory);
        addButton(left + 200, top, 190, 28, "Equip Armor", () -> apiAction("!armor"));
        addButton(left + 400, top, 190, 28, "Best Tool", () -> apiAction("!tool"));

        contextText = "Held: " + heldItem;
        int start = page * 12;
        int end = Math.min(start + 12, inventoryItems.size());
        for (int i = start; i < end; i++) {
            int index = i - start;
            int col = index % 3;
            int row = index / 3;
            addButton(left + col * 200, top + 45 + row * 34, 190, 28, inventoryItems.get(i), () -> {});
        }
        if (start > 0) addButton(left, top + 190, 80, 24, "<", () -> { page--; init(); });
        if (end < inventoryItems.size()) addButton(left + 90, top + 190, 80, 24, ">", () -> { page++; init(); });
    }

    private void refreshInventory() {
        HttpRequest request = buildRequest("/api/inventory", "GET", null);
        if (request == null) {
            inventoryItems = List.of();
            return;
        }
        apiClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            if (response.statusCode() != 200) return;
            String body = response.body();
            List<String> items = new ArrayList<>();
            int cursor = 0;
            while (true) {
                int n = body.indexOf("\"name\":\"", cursor);
                if (n < 0) break;
                n += 9;
                int e = body.indexOf("\"", n);
                if (e < 0) break;
                String name = body.substring(n, e);
                int countStart = body.indexOf("\"count\":", e);
                String count = "--";
                if (countStart >= 0) {
                    countStart += 8;
                    int countEnd = countStart;
                    while (countEnd < body.length() && ",}".indexOf(body.charAt(countEnd)) < 0) countEnd++;
                    count = body.substring(countStart, countEnd).trim();
                }
                items.add(name + " x" + count);
                cursor = e + 1;
            }
            inventoryItems = items;
            int heldStart = body.indexOf("\"held\":");
            heldItem = heldStart >= 0 && body.indexOf("\"name\":\"", heldStart) >= 0
                ? value(body.substring(heldStart), "name") : "empty";
            MinecraftClient.getInstance().execute(() -> {
                if (MinecraftClient.getInstance().currentScreen == this) init();
            });
        }).exceptionally(error -> null);
    }

    private void checkForUpdates() {
        long now = System.currentTimeMillis();
        if (now < nextUpdateCheck) return;
        nextUpdateCheck = now + 300000L;
        AydreamUpdater.check(apiClient, info -> {
            updateInfo = info;
            MinecraftClient.getInstance().execute(() -> {
                if (MinecraftClient.getInstance().currentScreen == this) init();
            });
        });
    }

    private void openUpdates() {
        category = "updates";
        page = 0;
        updateMessage = "";
        AydreamUpdater.check(apiClient, updateInfo -> {
            this.updateInfo = updateInfo;
            MinecraftClient.getInstance().execute(() -> {
                if (MinecraftClient.getInstance().currentScreen == this) init();
            });
        });
        init();
    }

    private void buildUpdates() {
        int left = contentLeft() + 35;
        int top = 132;
        contextText = "Automatic update check uses the Aydream GitHub release.";
        if (updateInfo.available()) {
            addButton(left, top + 70, 180, 30, "Download Update", this::downloadUpdate);
            addButton(left + 190, top + 70, 180, 30, "Restart & Update", this::restartAndUpdate);
            addButton(left + 380, top + 70, 120, 30, "Later", () -> open("dashboard"));
        } else {
            addButton(left, top + 70, 180, 30, "Check Again", this::openUpdates);
        }
    }

    private void downloadUpdate() {
        updateMessage = "Downloading...";
        AydreamUpdater.download(apiClient, updateInfo, result -> {
            updateMessage = result;
            if (result.equals("Update downloaded")) {
                AydreamUpdater.markDownloaded(updateInfo.version());
            }
            MinecraftClient.getInstance().execute(() -> {
                if (MinecraftClient.getInstance().currentScreen == this) init();
            });
        });
    }

    private void restartAndUpdate() {
        updateMessage = "Preparing update...";
        AydreamUpdater.download(apiClient, updateInfo, result -> {
            if (!result.equals("Update downloaded")) {
                updateMessage = result;
                return;
            }
            MinecraftClient.getInstance().execute(() -> {
                try {
                    AydreamUpdater.scheduleReplacement(MinecraftClient.getInstance().runDirectory.toPath(), updateInfo.version());
                    MinecraftClient.getInstance().scheduleStop();
                } catch (Exception error) {
                    updateMessage = "Restart failed";
                }
            });
        });
    }

    private void buildSettings() {
        int left = contentLeft() + 20;
        int top = 130;
        int w = Math.min(470, Math.max(190, width - left - 38));

        urlField = new net.minecraft.client.gui.widget.TextFieldWidget(textRenderer, left, top, w, 22, Text.literal("Local Bot API URL"));
        urlField.setMaxLength(200);
        urlField.setText(apiBaseUrl);
        addDrawableChild(urlField);

        tokenField = new net.minecraft.client.gui.widget.TextFieldWidget(textRenderer, left, top + 32, w, 22, Text.literal("API Token"));
        tokenField.setMaxLength(200);
        tokenField.setText(apiToken);
        addDrawableChild(tokenField);

        githubTokenField = new net.minecraft.client.gui.widget.TextFieldWidget(textRenderer, left, top + 64, w, 22, Text.literal("GitHub Token (optional)"));
        githubTokenField.setMaxLength(500);
        githubTokenField.setText(githubToken);
        addDrawableChild(githubTokenField);

        addButton(left, top + 100, 112, 28, "Save Settings", this::saveConfig);
        addButton(left + 122, top + 100, 112, 28, "Test API", this::testConnection);
        addButton(left + 244, top + 100, 112, 28, "Reset", this::resetConfig);
        contextText = "The API is restricted to this computer. Tokens are stored in the local Minecraft config.";
    }

    private String contextText = "";

    private void buildActions() {
        int left = contentLeft() + 35;
        int top = 205;
        addButton(left, top, 130, 30, actionsBusy ? "Running..." : "Run", this::runGitHubWorkflow);
        addButton(left + 145, top, 130, 30, "Stop", this::stopGitHubWorkflow);
        addButton(left + 290, top, 130, 30, "Refresh", this::refreshGitHubActions);
        contextText = "Workflow: aydream-client.yml";
        if (nextActionsRefresh == 0L || System.currentTimeMillis() >= nextActionsRefresh) refreshGitHubActions();
    }

    private HttpRequest githubRequest(String path, String method, String body) {
        if (githubToken.isBlank()) {
            actionsStatus = "GitHub token missing";
            actionsLog = "Add a GitHub token in Settings.";
            return null;
        }
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("https://api.github.com/repos/TheROMZ52/aydream-bot" + path))
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("Authorization", "Bearer " + githubToken)
                .header("User-Agent", "AydreamClient");
            if ("POST".equals(method)) {
                builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body == null ? "{}" : body));
            } else {
                builder.GET();
            }
            return builder.build();
        } catch (Exception error) {
            actionsStatus = "Request error";
            actionsLog = error.getMessage() == null ? "Invalid GitHub request" : error.getMessage();
            return null;
        }
    }

    private void runGitHubWorkflow() {
        if (actionsBusy) return;
        HttpRequest request = githubRequest("/actions/workflows/aydream-client.yml/dispatches", "POST", "{\"ref\":\"main\"}");
        if (request == null) return;
        actionsBusy = true;
        actionsStatus = "Dispatching workflow...";
        actionsLog = "Starting aydream-client.yml";
        apiClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            if (response.statusCode() == 204 || response.statusCode() == 200) {
                actionsStatus = "Workflow dispatched";
                actionsLog = "Workflow started. Refresh to see its run.";
            } else {
                actionsStatus = "Run failed: HTTP " + response.statusCode();
                actionsLog = response.body().isBlank() ? "GitHub rejected the request." : response.body();
            }
            actionsBusy = false;
            nextActionsRefresh = 0L;
            MinecraftClient.getInstance().execute(() -> {
                if (MinecraftClient.getInstance().currentScreen == this) init();
            });
        }).exceptionally(error -> {
            actionsBusy = false;
            actionsStatus = "GitHub offline";
            actionsLog = error.getMessage() == null ? "Request failed" : error.getMessage();
            return null;
        });
    }

    private void stopGitHubWorkflow() {
        if (activeRunId <= 0L) {
            actionsStatus = "No active run found";
            actionsLog = "Refresh the workflow status first.";
            return;
        }
        HttpRequest request = githubRequest("/actions/runs/" + activeRunId + "/cancel", "POST", "{}");
        if (request == null) return;
        actionsStatus = "Stopping workflow...";
        apiClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            actionsStatus = response.statusCode() == 202 ? "Cancel requested" : "Stop failed: HTTP " + response.statusCode();
            actionsLog = response.body().isBlank() ? actionsStatus : response.body();
            nextActionsRefresh = 0L;
            MinecraftClient.getInstance().execute(() -> {
                if (MinecraftClient.getInstance().currentScreen == this) init();
            });
        }).exceptionally(error -> {
            actionsStatus = "GitHub offline";
            actionsLog = error.getMessage() == null ? "Request failed" : error.getMessage();
            return null;
        });
    }

    private void refreshGitHubActions() {
        nextActionsRefresh = System.currentTimeMillis() + 10000L;
        HttpRequest request = githubRequest("/actions/workflows/aydream-client.yml/runs?per_page=1", "GET", null);
        if (request == null) return;
        apiClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            if (response.statusCode() != 200) {
                actionsStatus = "Refresh failed: HTTP " + response.statusCode();
                actionsLog = response.body().isBlank() ? "Could not load workflow runs." : response.body();
                return;
            }
            String body = response.body();
            String id = jsonNumber(body, "id");
            activeRunId = id.isBlank() ? 0L : parseLong(id);
            String status = jsonValue(body, "status");
            String conclusion = jsonValue(body, "conclusion");
            String title = jsonValue(body, "display_title");
            String branch = jsonValue(body, "head_branch");
            actionsStatus = status.isBlank() ? "No workflow runs found" : status + (conclusion.isBlank() || "null".equals(conclusion) ? "" : " / " + conclusion);
            actionsLog = (title.isBlank() ? "Latest workflow run" : title) + (branch.isBlank() ? "" : " [" + branch + "]") + (activeRunId > 0 ? "  #" + activeRunId : "");
            actionsBusy = "in_progress".equals(status) || "queued".equals(status) || "requested".equals(status);

        }).exceptionally(error -> {
            actionsStatus = "GitHub offline";
            actionsLog = error.getMessage() == null ? "Request failed" : error.getMessage();
            return null;
        });
    }

    private String jsonValue(String json, String key) {
        String marker = "\"" + key + "\":";
        int i = json.indexOf(marker);
        if (i < 0) return "";
        int start = i + marker.length();
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) start++;
        if (start >= json.length() || json.charAt(start) != '"') return "";
        int end = json.indexOf('"', start + 1);
        return end > start ? json.substring(start + 1, end) : "";
    }

    private String jsonNumber(String json, String key) {
        String marker = "\"" + key + "\":";
        int i = json.indexOf(marker);
        if (i < 0) return "";
        int start = i + marker.length();
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) start++;
        int end = start;
        while (end < json.length() && Character.isDigit(json.charAt(end))) end++;
        return json.substring(start, end);
    }

    private long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private Path configPath() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("config").resolve("aydream-client.properties");
    }

    private String normalizeApiUrl(String value) {
        if (value == null || value.isBlank()) return "http://127.0.0.1:31880";
        try {
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (!"http".equalsIgnoreCase(scheme)) return "http://127.0.0.1:31880";
            if (!"127.0.0.1".equals(host) && !"localhost".equalsIgnoreCase(host)) return "http://127.0.0.1:31880";
            if (uri.getPath() != null && !uri.getPath().isEmpty() && !"/".equals(uri.getPath())) return "http://127.0.0.1:31880";
            int port = uri.getPort();
            if (port < 1 || port > 65535) return "http://127.0.0.1:31880";
            return "http://" + host + ":" + port;
        } catch (Exception ignored) {
            return "http://127.0.0.1:31880";
        }
    }

    private HttpRequest buildRequest(String path, String method, String body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(apiBaseUrl + path));
            if (apiToken.isBlank()) {
                apiOnline = false;
                return null;
            }
            builder.header("Authorization", "Bearer " + apiToken);
            if ("POST".equals(method)) {
                builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body == null ? "" : body));
            } else {
                builder.GET();
            }
            return builder.build();
        } catch (Exception error) {
            apiOnline = false;
            return null;
        }
    }

    private void loadConfig() {
        try {
            Path path = configPath();
            if (!Files.exists(path)) return;
            java.util.Properties properties = new java.util.Properties();
            try (var input = Files.newInputStream(path)) {
                properties.load(input);
            }
            apiBaseUrl = normalizeApiUrl(properties.getProperty("api.url", "http://127.0.0.1:31880"));
            apiToken = properties.getProperty("api.token", "");
            githubToken = properties.getProperty("github.token", "");
        } catch (Exception ignored) {
            apiBaseUrl = "http://127.0.0.1:31880";
        }
    }

    private void saveConfig() {
        if (urlField != null) apiBaseUrl = normalizeApiUrl(urlField.getText());
        if (tokenField != null) apiToken = tokenField.getText().trim();
        if (githubTokenField != null) githubToken = githubTokenField.getText().trim();
        try {
            Path path = configPath();
            Files.createDirectories(path.getParent());
            java.util.Properties properties = new java.util.Properties();
            properties.setProperty("api.url", apiBaseUrl);
            properties.setProperty("api.token", apiToken);
            properties.setProperty("github.token", githubToken);
            try (var output = Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
                properties.store(output, "Aydream Client");
            }
            settingsMessage = "Saved";
        } catch (Exception error) {
            settingsMessage = "Save failed";
        }
    }

    private void resetConfig() {
        apiBaseUrl = "http://127.0.0.1:31880";
        apiToken = "";
        githubToken = "";
        settingsMessage = "Reset";
        init();
    }

    private void testConnection() {
        saveConfig();
        refreshStatus();
        settingsMessage = "Testing...";
    }

    private void open(String value) {
        category = value;
        page = 0;
        init();
    }

    private void addButton(int x, int y, int w, int h, String label, Runnable action) {
        addDrawableChild(
            ButtonWidget.builder(Text.literal(label), b -> action.run())
                .dimensions(x, y, w, h)
                .build()
        );
    }

    private void apiAction(String command) {
        String json = "{\"command\":\"" + command.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
        HttpRequest request = buildRequest("/api/action", "POST", json);
        if (request == null) {
            actionMessage = "Invalid API URL";
            actionResponses = List.of();
            return;
        }
        actionMessage = "Running: " + command;
        apiClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                List<String> messages = extractJsonStringArray(response.body(), "messages");
                actionResponses = messages;
                actionMessage = "Done: " + command;
                if (!messages.isEmpty()) {
                    MinecraftClient.getInstance().execute(() -> {
                        if (MinecraftClient.getInstance().player != null) {
                            for (String message : messages) {
                                MinecraftClient.getInstance().player.sendMessage(Text.literal("[Aydream] " + message), false);
                            }
                        }
                    });
                }
            } else {
                actionResponses = List.of();
                actionMessage = "Action failed";
            }
        }).exceptionally(error -> {
            actionResponses = List.of();
            actionMessage = "API offline";
            return null;
        });
    }

    private List<String> extractJsonStringArray(String json, String key) {
        List<String> values = new ArrayList<>();
        String marker = "\"" + key + "\":[";
        int start = json.indexOf(marker);
        if (start < 0) return values;
        start += marker.length();
        int end = json.indexOf("]", start);
        if (end < 0) return values;

        String array = json.substring(start, end);
        boolean escaped = false;
        StringBuilder current = null;

        for (int i = 0; i < array.length(); i++) {
            char ch = array.charAt(i);
            if (current == null) {
                if (ch == '"') current = new StringBuilder();
                continue;
            }
            if (escaped) {
                current.append(switch (ch) {
                    case '\\' -> '\\';
                    case '"' -> '"';
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    default -> ch;
                });
                escaped = false;
            } else if (ch == '\\') {
                escaped = true;
            } else if (ch == '"') {
                values.add(current.toString());
                current = null;
            } else {
                current.append(ch);
            }
        }

        return values;
    }

    private void forceRefresh() {
        nextRefresh = 0L;
        refreshStatus();
        settingsMessage = "Refreshed";
    }

    private void refreshStatus() {
        long now = System.currentTimeMillis();
        if (now < nextRefresh) return;
        nextRefresh = now + 1000L;
        HttpRequest request = buildRequest("/api/status", "GET", null);
        if (request == null) return;
        apiClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            if (response.statusCode() != 200) {
                apiOnline = false;
                return;
            }
            String body = response.body();
            apiOnline = true;
            settingsMessage = "Connected";
            List<String> newPlayers = parsePlayers(body);
            List<String> newHomes = parseHomeNames(body);
            boolean changed = !newPlayers.equals(nearbyPlayers) || !newHomes.equals(savedHomes);
            nearbyPlayers = newPlayers;
            savedHomes = newHomes;
            if (changed && category.equals("dashboard")) {
                MinecraftClient.getInstance().execute(() -> {
                    if (MinecraftClient.getInstance().currentScreen == this) init();
                });
            }
            botHealth = value(body, "health");
            botFood = value(body, "food");
            botTask = value(body, "task");
            botBusy = value(body, "busy");
            lastActivity = value(body, "lastActivity");
            String x = value(body, "x");
            String y = value(body, "y");
            String z = value(body, "z");
            if (!x.equals("--") && !y.equals("--") && !z.equals("--")) botPosition = x + " " + y + " " + z;
        }).exceptionally(error -> {
            apiOnline = false;
            return null;
        });
    }

    private List<String> parsePlayers(String json) {
        List<String> result = new ArrayList<>();
        int start = json.indexOf("\"players\":[");
        if (start < 0) return result;
        int end = json.indexOf("],\"homes\"", start);
        if (end < 0) end = json.length();
        String section = json.substring(start, end);
        int cursor = 0;
        while (cursor < section.length()) {
            int nameStart = section.indexOf("\"name\":\"", cursor);
            if (nameStart < 0) break;
            nameStart += 8;
            int nameEnd = section.indexOf("\"", nameStart);
            if (nameEnd < 0) break;
            String name = section.substring(nameStart, nameEnd);
            int distanceStart = section.indexOf("\"distance\":", nameEnd);
            String distance = "--";
            if (distanceStart >= 0) {
                distanceStart += 11;
                int distanceEnd = distanceStart;
                while (distanceEnd < section.length() && ",}".indexOf(section.charAt(distanceEnd)) < 0) distanceEnd++;
                distance = section.substring(distanceStart, distanceEnd).trim();
            }
            result.add(distance.equals("null") ? name : name + "  " + distance + "m");
            cursor = nameEnd + 1;
        }
        return result;
    }

    private List<String> parseHomeNames(String json) {
        List<String> result = new ArrayList<>();
        int start = json.indexOf("\"homes\":{");
        if (start < 0) return result;
        start += 9;
        int end = json.lastIndexOf("}}");
        if (end < start) end = json.length();
        String section = json.substring(start, end);
        int cursor = 0;
        while (cursor < section.length()) {
            int keyStart = section.indexOf("\"", cursor);
            if (keyStart < 0) break;
            int keyEnd = section.indexOf("\"", keyStart + 1);
            if (keyEnd < 0) break;
            int objectStart = keyEnd + 1;
            while (objectStart < section.length() && Character.isWhitespace(section.charAt(objectStart))) objectStart++;
            if (objectStart + 1 < section.length() && section.charAt(objectStart) == ':' && section.charAt(objectStart + 1) == '{') {
                result.add(section.substring(keyStart + 1, keyEnd));
            }
            cursor = keyEnd + 1;
        }
        return result;
    }

    private String extractPlayerName(String value) {
        int separator = value.indexOf("  ");
        return separator > 0 ? value.substring(0, separator) : value;
    }

    private String value(String json, String key) {
        String pattern = "\"" + key + "\":";
        int i = json.indexOf(pattern);
        if (i < 0) return "--";
        int start = i + pattern.length();
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) start++;
        if (start >= json.length()) return "--";
        if (json.charAt(start) == '"') {
            int end = json.indexOf('"', start + 1);
            return end > start ? json.substring(start + 1, end) : "--";
        }
        int end = start;
        while (end < json.length() && ",}\n".indexOf(json.charAt(end)) < 0) end++;
        return json.substring(start, end).trim();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xFF090B12);

        int sideW = sidebarWidth();
        int panelX = sideW + 12;
        int panelW = Math.max(180, width - panelX - 12);
        int panelY = 76;
        int panelH = Math.max(120, height - panelY - 12);

        AydreamUi.panel(context, 12, 12, sideW, height - 24, false);
        AydreamUi.panel(context, panelX, 12, panelW, 54, true);
        AydreamUi.panel(context, panelX, panelY, panelW, panelH, false);

        context.fill(24, 25, 50, 51, AydreamTheme.ACCENT);
        context.drawText(textRenderer, Text.literal("A"), 32, 31, AydreamTheme.WHITE, true);
        context.drawText(textRenderer, Text.literal("AYDREAM"), 58, 25, AydreamTheme.WHITE, true);
        context.drawText(textRenderer, Text.literal("CLIENT CONTROL"), 58, 39, AydreamTheme.MUTED, false);
        context.drawText(textRenderer, Text.literal("NAVIGATION"), 24, 62, AydreamTheme.DIM, true);

        String activeValue = category.startsWith("player:") ? "players" : category;
        for (int i = 0; i < SIDEBAR_VALUES.length; i++) {
            if (SIDEBAR_VALUES[i].equals(activeValue)) {
                int y = 72 + i * 23;
                context.fill(18, y, sideW + 5, y + 22, AydreamTheme.ACCENT_SOFT);
                context.fill(18, y, 21, y + 22, AydreamTheme.ACCENT);
                break;
            }
        }

        String pageTitle = category.startsWith("player:")
            ? "PLAYER / " + category.substring(7).toUpperCase()
            : category.equals("dashboard") ? "Overview" : category.equals("actions") ? "GitHub Actions" : category.substring(0, 1).toUpperCase() + category.substring(1);
        context.drawText(textRenderer, Text.literal("AYDREAM  /  " + pageTitle.toUpperCase()), panelX + 20, 25, AydreamTheme.WHITE, true);
        context.drawText(textRenderer, Text.literal("Minecraft 1.21.8  •  Local companion interface"), panelX + 20, 41, AydreamTheme.MUTED, false);

        int statusColor = apiOnline ? AydreamTheme.GREEN : AydreamTheme.RED;
        context.fill(width - 158, 28, width - 145, 41, statusColor);
        context.drawText(textRenderer, Text.literal(apiOnline ? "CONNECTED" : "DISCONNECTED"), width - 137, 30, statusColor, true);

        if (category.equals("dashboard")) {
            context.drawText(textRenderer, Text.literal("Your bot at a glance"), panelX + 22, 91, AydreamTheme.WHITE, true);
            context.drawText(textRenderer, Text.literal("Live status from your local Aydream API"), panelX + 22, 106, AydreamTheme.MUTED, false);

            int cardY = 126;
            int gap = 10;
            int cardW = Math.max(64, (panelW - 54) / 3);
            int x1 = panelX + 20;
            int x2 = x1 + cardW + gap;
            int x3 = x2 + cardW + gap;
            AydreamUi.card(context, x1, cardY, cardW, 48, "HEALTH", botHealth, AydreamTheme.GREEN);
            AydreamUi.card(context, x2, cardY, cardW, 48, "FOOD", botFood, AydreamTheme.ORANGE);
            AydreamUi.card(context, x3, cardY, cardW, 48, "CURRENT TASK", botTask, AydreamTheme.ACCENT);

            context.drawText(textRenderer, Text.literal("POSITION  " + botPosition), x1 + 2, 181, AydreamTheme.MUTED, false);
            context.drawText(textRenderer, Text.literal("ACTIVITY  " + lastActivity), x1 + 2, 196, AydreamTheme.MUTED, false);
            context.drawText(textRenderer, Text.literal("NEARBY PLAYERS  " + nearbyPlayers.size()), x1 + 2, 218, AydreamTheme.WHITE, true);
            int lineY = 235;
            for (int i = 0; i < Math.min(3, nearbyPlayers.size()); i++) {
                context.drawText(textRenderer, Text.literal("• " + nearbyPlayers.get(i)), x1 + 4, lineY, AydreamTheme.MUTED, false);
                lineY += 13;
            }
            if (nearbyPlayers.isEmpty()) {
                context.drawText(textRenderer, Text.literal(apiOnline ? "No players nearby" : "Waiting for API connection"), x1 + 4, lineY, AydreamTheme.DIM, false);
            }
            int rightX = panelX + panelW / 2;
            context.drawText(textRenderer, Text.literal("SAVED HOMES  " + savedHomes.size()), rightX, 218, AydreamTheme.WHITE, true);
            for (int i = 0; i < Math.min(3, savedHomes.size()); i++) {
                context.drawText(textRenderer, Text.literal("• " + savedHomes.get(i)), rightX + 2, 235 + i * 13, AydreamTheme.MUTED, false);
            }
            context.drawText(textRenderer, Text.literal("QUICK CONTROLS"), panelX + 22, 168, AydreamTheme.ACCENT, true);
            if (!actionMessage.isEmpty()) {
                context.drawText(textRenderer, Text.literal(actionMessage), panelX + 22, panelY + panelH - 16, AydreamTheme.ACCENT, false);
            }
        } else {
            context.drawText(textRenderer, Text.literal(pageTitle.toUpperCase()), panelX + 22, 91, AydreamTheme.WHITE, true);
            if (!contextText.isEmpty()) {
                String line = contextText.length() > 105 ? contextText.substring(0, 105) + "…" : contextText;
                context.drawText(textRenderer, Text.literal(line), panelX + 22, 108, AydreamTheme.MUTED, false);
            }
            if (category.equals("actions")) {
                context.drawText(textRenderer, Text.literal("WORKFLOW STATUS  " + actionsStatus), panelX + 22, 145, AydreamTheme.ACCENT, true);
                context.drawText(textRenderer, Text.literal(actionsLog.length() > 110 ? actionsLog.substring(0, 110) + "…" : actionsLog), panelX + 22, 166, AydreamTheme.MUTED, false);
                context.drawText(textRenderer, Text.literal("TheROMZ52 / aydream-bot  •  aydream-client.yml"), panelX + 22, 190, AydreamTheme.DIM, false);
            }
            if (category.equals("settings")) {
                context.drawText(textRenderer, Text.literal("LOCAL CONNECTION"), panelX + 22, 280, AydreamTheme.ACCENT, true);
                context.drawText(textRenderer, Text.literal(settingsMessage), panelX + 22, 299, apiOnline ? AydreamTheme.GREEN : AydreamTheme.MUTED, false);
            }
            if (category.equals("updates")) {
                context.drawText(textRenderer, Text.literal("INSTALLED  " + AydreamUpdater.currentVersion()), panelX + 22, 142, AydreamTheme.MUTED, false);
                context.drawText(textRenderer, Text.literal("LATEST  " + (updateInfo.checked() ? updateInfo.version() : "Checking…")), panelX + 22, 160, AydreamTheme.ACCENT, true);
                context.drawText(textRenderer, Text.literal(updateMessage), panelX + 22, 184, AydreamTheme.MUTED, false);
            }
            if (category.equals("automation") || category.equals("activity")) {
                context.drawText(textRenderer, Text.literal("LIVE BOT STATE"), panelX + 22, 145, AydreamTheme.ACCENT, true);
                context.drawText(textRenderer, Text.literal("Task: " + botTask + "   •   Busy: " + botBusy), panelX + 22, 164, AydreamTheme.WHITE, false);
            }
            if (category.equals("inventory")) {
                context.drawText(textRenderer, Text.literal("HELD ITEM  " + heldItem), panelX + 22, 145, AydreamTheme.MUTED, false);
            }
        }

        context.drawText(textRenderer, Text.literal("/dream"), 22, height - 20, AydreamTheme.DIM, false);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private Entry e(String label, String command) {
        return new Entry(label, command);
    }

    private record Entry(String label, String command) {}
}

