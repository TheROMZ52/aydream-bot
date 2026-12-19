package ir.aydream.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class AydreamScreen extends Screen {
    private final Screen parent;
    private final AydreamSession session;
    private final AydreamBotState botState;
    private final AydreamActionsState actions;
    private String category = "dashboard";
    private int page = 0;
    private net.minecraft.client.gui.widget.TextFieldWidget githubTokenField;
    private net.minecraft.client.gui.widget.TextFieldWidget urlField;
    private net.minecraft.client.gui.widget.TextFieldWidget tokenField;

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
        this.session = new AydreamSession(MinecraftClient.getInstance().runDirectory.toPath(), this::onSessionChange);
        this.botState = session.botState();
        this.actions = session.actions();
    }

    @Override
    protected void init() {
        clearChildren();
        buildSidebar();
        if (category.equals("dashboard")) {
            buildDashboard();
            session.checkForUpdates(false);
            session.refreshStatus(false);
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
            if (!botState.nearbyPlayers.isEmpty()) apiAction("!follow " + extractPlayerName(botState.nearbyPlayers.get(0)));
        });
        addButton(columns[1], top + 82, buttonW, 28, "Stop Everything", () -> apiAction("!stop"));
        addButton(columns[2], top + 82, buttonW, 28, "Refresh", this::forceRefresh);
        addButton(columns[0], top + 118, buttonW, 28, "Settings", () -> open("settings"));
        addButton(columns[1], top + 118, buttonW, 28, session.updateInfo().available() ? "Update Ready" : "Updates", this::openUpdates);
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

        if (botState.nearbyPlayers.isEmpty()) {
            contextText = botState.apiOnline ? "No players detected." : "Bot API is offline.";
            return;
        }

        if (page * 6 >= botState.nearbyPlayers.size()) page = 0;
        int start = page * 6;
        int end = Math.min(start + 6, botState.nearbyPlayers.size());

        for (int i = start; i < end; i++) {
            String display = botState.nearbyPlayers.get(i);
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
        if (end < botState.nearbyPlayers.size()) {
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
        for (String value : botState.nearbyPlayers) {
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

        if (botState.savedHomes.isEmpty()) {
            contextText = botState.apiOnline ? "No saved homes." : "Bot API is offline.";
            return;
        }

        for (int i = 0; i < botState.savedHomes.size(); i++) {
            String home = botState.savedHomes.get(i);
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
        contextText = "Task: " + botState.botTask + "  |  Busy: " + botState.botBusy;
    }

    private void buildActivity() {
        int left = contentLeft() + 15;
        int top = 190;
        addButton(left, top, 185, 28, "Refresh", this::forceRefresh);
        addButton(left + 195, top, 185, 28, "Stop", () -> apiAction("!stop"));
        addButton(left + 390, top, 185, 28, "Clear", () -> apiAction("!clear"));
        contextText = "Last activity: " + botState.lastActivity;
    }

    private void buildInventory() {
        int left = contentLeft() + 15;
        int top = 170;

        addButton(left, top, 190, 28, "Refresh Inventory", session::refreshInventory);
        addButton(left + 200, top, 190, 28, "Equip Armor", () -> apiAction("!armor"));
        addButton(left + 400, top, 190, 28, "Best Tool", () -> apiAction("!tool"));

        contextText = "Held: " + botState.heldItem;
        int start = page * 12;
        int end = Math.min(start + 12, botState.inventoryItems.size());
        for (int i = start; i < end; i++) {
            int index = i - start;
            int col = index % 3;
            int row = index / 3;
            addButton(left + col * 200, top + 45 + row * 34, 190, 28, botState.inventoryItems.get(i), () -> {});
        }
        if (start > 0) addButton(left, top + 190, 80, 24, "<", () -> { page--; init(); });
        if (end < botState.inventoryItems.size()) addButton(left + 90, top + 190, 80, 24, ">", () -> { page++; init(); });
    }

    private void openUpdates() {
        category = "updates";
        page = 0;
        session.clearUpdateMessage();
        session.checkForUpdates(true);
        init();
    }

    private void buildUpdates() {
        int left = contentLeft() + 35;
        int top = 132;
        contextText = "Automatic update check uses the Aydream GitHub release.";
        if (session.updateInfo().available()) {
            addButton(left, top + 70, 180, 30, "Download Update", session::downloadUpdate);
            addButton(left + 190, top + 70, 180, 30, "Restart & Update", session::restartAndUpdate);
            addButton(left + 380, top + 70, 120, 30, "Later", () -> open("dashboard"));
        } else {
            addButton(left, top + 70, 180, 30, "Check Again", this::openUpdates);
        }
    }

    private void buildSettings() {
        int left = contentLeft() + 20;
        int top = 130;
        int w = Math.min(470, Math.max(190, width - left - 38));

        urlField = new net.minecraft.client.gui.widget.TextFieldWidget(textRenderer, left, top, w, 22, Text.literal("Local Bot API URL"));
        urlField.setMaxLength(200);
        urlField.setText(session.config().apiUrl());
        addDrawableChild(urlField);

        tokenField = new net.minecraft.client.gui.widget.TextFieldWidget(textRenderer, left, top + 32, w, 22, Text.literal("API Token"));
        tokenField.setMaxLength(200);
        tokenField.setText(session.config().apiToken());
        addDrawableChild(tokenField);

        githubTokenField = new net.minecraft.client.gui.widget.TextFieldWidget(textRenderer, left, top + 64, w, 22, Text.literal("GitHub Token (optional)"));
        githubTokenField.setMaxLength(500);
        githubTokenField.setText(session.config().githubToken());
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
        addButton(left, top, 130, 30, actions.busy() ? "Running..." : "Run", session::runGithubWorkflow);
        addButton(left + 145, top, 130, 30, "Stop", session::stopGithubWorkflow);
        addButton(left + 290, top, 130, 30, "Refresh", () -> session.refreshGithubActions(true));
        contextText = "Workflow: aydream-client.yml";
    }

    private void saveConfig() {
        session.saveConfig(fieldText(urlField, session.config().apiUrl()),
            fieldText(tokenField, session.config().apiToken()),
            fieldText(githubTokenField, session.config().githubToken()));
        if (urlField != null) urlField.setText(session.config().apiUrl());
    }

    private void testConnection() {
        session.testConnection(fieldText(urlField, session.config().apiUrl()),
            fieldText(tokenField, session.config().apiToken()),
            fieldText(githubTokenField, session.config().githubToken()));
        if (urlField != null) urlField.setText(session.config().apiUrl());
    }

    private void resetConfig() {
        session.resetConfig();
        init();
    }

    private static String fieldText(net.minecraft.client.gui.widget.TextFieldWidget field, String fallback) {
        return field == null ? fallback : field.getText();
    }

    private void open(String value) {
        category = value;
        page = 0;
        init();
        if (value.equals("inventory")) session.refreshInventory();
        if (value.equals("actions")) session.refreshGithubActions(false);
    }

    private void addButton(int x, int y, int w, int h, String label, Runnable action) {
        addDrawableChild(new AydreamButton(x, y, w, h, label, action));
    }

    private void apiAction(String command) {
        session.runCommand(command);
    }

    private void forceRefresh() {
        session.forceRefresh();
    }

    /** Called on the main thread when session state changed; rebuild widgets only where they depend on it. */
    private void onSessionChange(AydreamSession.Scope scope) {
        if (MinecraftClient.getInstance().currentScreen != this) return;
        boolean rebuild = switch (scope) {
            case LISTS -> category.equals("dashboard") || category.equals("players") || category.equals("homes");
            case INVENTORY -> category.equals("inventory");
            case ACTIONS -> category.equals("actions");
            case UPDATE -> category.equals("dashboard") || category.equals("updates");
        };
        if (rebuild) init();
    }

    private String extractPlayerName(String value) {
        int separator = value.indexOf("  ");
        return separator > 0 ? value.substring(0, separator) : value;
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

        int statusColor = botState.apiOnline ? AydreamTheme.GREEN : AydreamTheme.RED;
        context.fill(width - 158, 28, width - 145, 41, statusColor);
        context.drawText(textRenderer, Text.literal(botState.apiOnline ? "CONNECTED" : "DISCONNECTED"), width - 137, 30, statusColor, true);

        if (category.equals("dashboard")) {
            context.drawText(textRenderer, Text.literal("Your bot at a glance"), panelX + 22, 91, AydreamTheme.WHITE, true);
            context.drawText(textRenderer, Text.literal("Live status from your local Aydream API"), panelX + 22, 106, AydreamTheme.MUTED, false);

            int cardY = 126;
            int gap = 10;
            int cardW = Math.max(64, (panelW - 54) / 3);
            int x1 = panelX + 20;
            int x2 = x1 + cardW + gap;
            int x3 = x2 + cardW + gap;
            AydreamUi.card(context, x1, cardY, cardW, 48, "HEALTH", botState.botHealth, AydreamTheme.GREEN);
            AydreamUi.card(context, x2, cardY, cardW, 48, "FOOD", botState.botFood, AydreamTheme.ORANGE);
            AydreamUi.card(context, x3, cardY, cardW, 48, "CURRENT TASK", botState.botTask, AydreamTheme.ACCENT);

            context.drawText(textRenderer, Text.literal("POSITION  " + botState.botPosition), x1 + 2, 181, AydreamTheme.MUTED, false);
            context.drawText(textRenderer, Text.literal("ACTIVITY  " + botState.lastActivity), x1 + 2, 196, AydreamTheme.MUTED, false);
            context.drawText(textRenderer, Text.literal("NEARBY PLAYERS  " + botState.nearbyPlayers.size()), x1 + 2, 218, AydreamTheme.WHITE, true);
            int lineY = 235;
            for (int i = 0; i < Math.min(3, botState.nearbyPlayers.size()); i++) {
                context.drawText(textRenderer, Text.literal("• " + botState.nearbyPlayers.get(i)), x1 + 4, lineY, AydreamTheme.MUTED, false);
                lineY += 13;
            }
            if (botState.nearbyPlayers.isEmpty()) {
                context.drawText(textRenderer, Text.literal(botState.apiOnline ? "No players nearby" : "Waiting for API connection"), x1 + 4, lineY, AydreamTheme.DIM, false);
            }
            int rightX = panelX + panelW / 2;
            context.drawText(textRenderer, Text.literal("SAVED HOMES  " + botState.savedHomes.size()), rightX, 218, AydreamTheme.WHITE, true);
            for (int i = 0; i < Math.min(3, botState.savedHomes.size()); i++) {
                context.drawText(textRenderer, Text.literal("• " + botState.savedHomes.get(i)), rightX + 2, 235 + i * 13, AydreamTheme.MUTED, false);
            }
            context.drawText(textRenderer, Text.literal("QUICK CONTROLS"), panelX + 22, 168, AydreamTheme.ACCENT, true);
            if (!botState.actionMessage.isEmpty()) {
                context.drawText(textRenderer, Text.literal(botState.actionMessage), panelX + 22, panelY + panelH - 16, AydreamTheme.ACCENT, false);
            }
        } else {
            context.drawText(textRenderer, Text.literal(pageTitle.toUpperCase()), panelX + 22, 91, AydreamTheme.WHITE, true);
            if (!contextText.isEmpty()) {
                String line = contextText.length() > 105 ? contextText.substring(0, 105) + "…" : contextText;
                context.drawText(textRenderer, Text.literal(line), panelX + 22, 108, AydreamTheme.MUTED, false);
            }
            if (category.equals("actions")) {
                context.drawText(textRenderer, Text.literal("WORKFLOW STATUS  " + actions.status), panelX + 22, 145, AydreamTheme.ACCENT, true);
                context.drawText(textRenderer, Text.literal(actions.log.length() > 110 ? actions.log.substring(0, 110) + "…" : actions.log), panelX + 22, 166, AydreamTheme.MUTED, false);
                context.drawText(textRenderer, Text.literal("TheROMZ52 / aydream-bot  •  aydream-client.yml"), panelX + 22, 190, AydreamTheme.DIM, false);
            }
            if (category.equals("settings")) {
                context.drawText(textRenderer, Text.literal("LOCAL CONNECTION"), panelX + 22, 280, AydreamTheme.ACCENT, true);
                context.drawText(textRenderer, Text.literal(session.settingsMessage()), panelX + 22, 299, botState.apiOnline ? AydreamTheme.GREEN : AydreamTheme.MUTED, false);
            }
            if (category.equals("updates")) {
                context.drawText(textRenderer, Text.literal("INSTALLED  " + AydreamUpdater.currentVersion()), panelX + 22, 142, AydreamTheme.MUTED, false);
                context.drawText(textRenderer, Text.literal("LATEST  " + (session.updateInfo().checked() ? session.updateInfo().version() : "Checking…")), panelX + 22, 160, AydreamTheme.ACCENT, true);
                context.drawText(textRenderer, Text.literal(session.updateMessage()), panelX + 22, 184, AydreamTheme.MUTED, false);
            }
            if (category.equals("automation") || category.equals("activity")) {
                context.drawText(textRenderer, Text.literal("LIVE BOT STATE"), panelX + 22, 145, AydreamTheme.ACCENT, true);
                context.drawText(textRenderer, Text.literal("Task: " + botState.botTask + "   •   Busy: " + botState.botBusy), panelX + 22, 164, AydreamTheme.WHITE, false);
            }
            if (category.equals("inventory")) {
                context.drawText(textRenderer, Text.literal("HELD ITEM  " + botState.heldItem), panelX + 22, 145, AydreamTheme.MUTED, false);
            }
        }

        context.drawText(textRenderer, Text.literal("/dream"), 22, height - 20, AydreamTheme.DIM, false);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void tick() {
        super.tick();
        switch (category) {
            case "dashboard", "players", "homes", "automation", "activity" -> session.refreshStatus(false);
            case "actions" -> session.refreshGithubActions(false);
            default -> { }
        }
    }

    @Override
    public void removed() {
        session.dispose();
        super.removed();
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

