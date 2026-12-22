package ir.aydream.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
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
    private int sidebarScroll = 0;
    private int logScroll = 0;
    private TextFieldWidget chatField;
    private final List<TextFieldWidget> botFields = new ArrayList<>();
    private final List<FormLabel> formLabels = new ArrayList<>();

    private record FormLabel(String text, int x, int y) {}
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

    private static final String[] SIDEBAR_LABELS = {"Dashboard", "Players", "Movement", "Combat", "Homes", "Automation", "Activity", "Inventory", "Info", "Bot Settings", "GitHub Actions", "Settings", "Updates"};
    private static final String[] SIDEBAR_VALUES = {"dashboard", "players", "movement", "combat", "homes", "automation", "activity", "inventory", "info", "bot", "actions", "settings", "updates"};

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
        if (contentWidth() < 300) {
            addButton(Math.max(contentLeft() + 8, width - 58), 16, 44, 20, "X", this::close);
        } else {
            addButton(Math.max(contentLeft() + 8, width - 82), 27, 68, 24, "Close", this::close);
        }
    }

    private void buildDashboard() {
        int left = contentLeft() + 16;
        int available = Math.max(96, width - left - 20);
        int gap = 8;
        int buttonW = Math.max(38, (available - gap * 2) / 3);
        int top = Math.max(276, Math.min(292, height - 76));
        int[] columns = {left, left + buttonW + gap, left + (buttonW + gap) * 2};

        addButton(columns[0], top, buttonW, 26, "Movement", () -> open("movement"));
        addButton(columns[1], top, buttonW, 26, "Combat", () -> open("combat"));
        addButton(columns[2], top, buttonW, 26, "Homes", () -> open("homes"));
        addButton(columns[0], top + 32, buttonW, 26, "Automation", () -> open("automation"));
        addButton(columns[1], top + 32, buttonW, 26, "Inventory", () -> open("inventory"));
        addButton(columns[2], top + 32, buttonW, 26, "Players", () -> open("players"));
    }

    private void buildSidebar() {
        int x = 20;
        int y = 76;
        int spacing = sidebarSpacing();
        int buttonHeight = Math.min(20, spacing - 3);
        int buttonWidth = Math.max(58, sidebarWidth() - 28);
        int visible = sidebarVisibleCount();
        int total = SIDEBAR_LABELS.length;

        // keep the open page and the scroll position consistent
        int activeIndex = activeSidebarIndex();
        if (activeIndex >= 0) {
            if (activeIndex < sidebarScroll) sidebarScroll = activeIndex;
            if (activeIndex >= sidebarScroll + visible) sidebarScroll = activeIndex - visible + 1;
        }
        sidebarScroll = Math.max(0, Math.min(sidebarScroll, Math.max(0, total - visible)));

        for (int i = sidebarScroll; i < Math.min(total, sidebarScroll + visible); i++) {
            String value = SIDEBAR_VALUES[i];
            addButton(x, y + (i - sidebarScroll) * spacing, buttonWidth, buttonHeight, sidebarLabel(i), () -> open(value));
        }
    }

    /** How many sidebar entries fit between the header and the bottom edge. */
    private int sidebarVisibleCount() {
        int available = height - 16 - 76;
        return Math.max(3, Math.min(SIDEBAR_LABELS.length, available / sidebarSpacing()));
    }

    private int activeSidebarIndex() {
        String activeValue = category.startsWith("player:") ? "players" : category;
        for (int i = 0; i < SIDEBAR_VALUES.length; i++) {
            if (SIDEBAR_VALUES[i].equals(activeValue)) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX < sidebarWidth() + 12 && sidebarVisibleCount() < SIDEBAR_LABELS.length) {
            int max = SIDEBAR_LABELS.length - sidebarVisibleCount();
            int next = Math.max(0, Math.min(max, sidebarScroll + (verticalAmount < 0 ? 1 : -1)));
            if (next != sidebarScroll) {
                sidebarScroll = next;
                init();
            }
            return true;
        }
        if (category.equals("activity") && mouseX >= sidebarWidth() + 12) {
            logScroll = Math.max(0, logScroll + (verticalAmount > 0 ? 3 : -3));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private int dashboardPanelWidth() {
        return Math.min(760, Math.max(320, width - 40));
    }

    private int sidebarSpacing() {
        int available = Math.max(220, height - 112);
        return Math.max(19, Math.min(23, available / SIDEBAR_LABELS.length));
    }

    private String sidebarLabel(int index) {
        boolean updateReady = SIDEBAR_VALUES[index].equals("updates") && session.updateInfo().available();
        if (updateReady) return "Update!";
        if (width >= 720) return SIDEBAR_LABELS[index];
        return new String[]{"Dash", "Players", "Move", "Combat", "Homes", "Auto", "Logs", "Items", "Info", "Bot", "Actions", "Config", "Updates"}[index];
    }

    private int sidebarWidth() {
        return Math.max(88, Math.min(148, width / 4));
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
        if (category.equals("bot")) {
            buildBotSettings();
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

        List<AydreamCommands.Entry> entries = AydreamCommands.forCategory(category);
        int available = contentWidth() - 30;
        int gap = 10;
        int cols = AydreamLayout.columns(available, 150, gap);
        int cellW = AydreamLayout.cellWidth(available, cols, gap);
        int rowHeight = 34;
        int rows = Math.max(1, (height - top - 70) / rowHeight);
        int perPage = rows * cols;
        if (page * perPage >= entries.size()) page = 0;
        int start = page * perPage;
        int end = Math.min(start + perPage, entries.size());

        for (int i = start; i < end; i++) {
            AydreamCommands.Entry entry = entries.get(i);
            int col = (i - start) % cols;
            int row = (i - start) / cols;
            addButton(left + col * (cellW + gap), top + row * rowHeight, cellW, 28, entry.label(), () -> apiAction(entry.command()));
        }

        int navY = Math.min(top + rows * rowHeight + 6, height - 40);
        if (start > 0) {
            addButton(left, navY, 80, 24, "<", () -> {
                page--;
                init();
            });
        }
        if (end < entries.size()) {
            addButton(left + 90, navY, 80, 24, ">", () -> {
                page++;
                init();
            });
        }
    }

    private void buildPlayers() {
        int left = contentLeft() + 15;
        int top = 132;
        int available = Math.max(120, contentWidth() - 30);
        int gap = 10;
        int cols = AydreamLayout.columns(available, 205, gap);
        int cellW = AydreamLayout.cellWidth(available, cols, gap);
        int rowHeight = 62;
        int rowsPerPage = Math.max(1, (height - top - 48) / rowHeight);
        int perPage = rowsPerPage * cols;

        if (botState.nearbyPlayers.isEmpty()) {
            contextText = botState.apiOnline ? "No players detected." : "Bot API is offline.";
            return;
        }

        if (page * perPage >= botState.nearbyPlayers.size()) page = 0;
        int start = page * perPage;
        int end = Math.min(start + perPage, botState.nearbyPlayers.size());

        for (int i = start; i < end; i++) {
            String display = botState.nearbyPlayers.get(i);
            String player = extractPlayerName(display);
            int index = i - start;
            int col = index % cols;
            int row = index / cols;
            int x = left + col * (cellW + gap);
            int y = top + row * rowHeight;
            int actionGap = 4;
            int actionW = Math.max(36, (cellW - actionGap * 2) / 3);

            addButton(x, y, cellW, 26, player, () -> openPlayer(player));
            addButton(x, y + 30, actionW, 24, "Follow", () -> apiAction("!follow " + player));
            addButton(x + actionW + actionGap, y + 30, actionW, 24, "Come", () -> apiAction("!come " + player));
            addButton(x + (actionW + actionGap) * 2, y + 30, Math.max(36, cellW - (actionW + actionGap) * 2), 24, "Attack", () -> apiAction("!attack " + player));
        }

        int navY = Math.min(height - 30, top + rowsPerPage * rowHeight + 2);
        if (start > 0) addButton(left, navY, 64, 22, "<", () -> { page--; init(); });
        if (end < botState.nearbyPlayers.size()) addButton(left + 72, navY, 64, 22, ">", () -> { page++; init(); });
    }

    private void openPlayer(String player) {
        category = "player:" + player;
        page = 0;
        init();
    }

    private void buildPlayerDetail(String player) {
        contextText = findPlayerDisplay(player);
        addGrid(132, 140, 30, 10,
            cell("Follow", () -> apiAction("!follow " + player)),
            cell("Come", () -> apiAction("!come " + player)),
            cell("Attack", () -> apiAction("!attack " + player)),
            cell("Look At", () -> apiAction("!look " + player)),
            cell("Stop", () -> apiAction("!stop")),
            cell("Back", () -> open("players")));
    }

    private String findPlayerDisplay(String player) {
        for (String value : botState.nearbyPlayers) {
            if (extractPlayerName(value).equalsIgnoreCase(player)) return value;
        }
        return player;
    }

    private void buildHomes() {
        int left = contentLeft() + 15;
        int available = contentWidth() - 30;
        int bottom = addGrid(132, 120, 28, 8,
            cell("Save Current", () -> apiAction("!sethome")),
            cell("Refresh", this::forceRefresh),
            cell("Home", () -> apiAction("!home")));

        if (botState.savedHomes.isEmpty()) {
            contextText = botState.apiOnline ? "No saved homes." : "Bot API is offline.";
            return;
        }

        int gap = 10;
        int cols = AydreamLayout.columns(available, 250, gap);
        int cellW = AydreamLayout.cellWidth(available, cols, gap);
        int deleteW = 75;
        for (int i = 0; i < botState.savedHomes.size(); i++) {
            String home = botState.savedHomes.get(i);
            int x = left + (i % cols) * (cellW + gap);
            int y = bottom + 6 + (i / cols) * 40;
            if (y > height - 40) break;
            addButton(x, y, cellW - deleteW - 5, 28, "Go: " + home, () -> apiAction("!home " + home));
            addButton(x + cellW - deleteW, y, deleteW, 28, "Delete", () -> apiAction("!delhome " + home));
        }
    }

    private void buildAutomation() {
        addGrid(190, 150, 28, 10,
            cell("Auto Eat", () -> apiAction("!eat")),
            cell("Autopilot On", () -> apiAction("!autopilot on")),
            cell("Autopilot Off", () -> apiAction("!autopilot off")),
            cell("Wander", () -> apiAction("!wander")),
            cell("Chop 32 Wood", () -> apiAction("!wood 32")),
            cell("Get Stone", () -> apiAction("!gather sang 64")),
            cell("Get Coal", () -> apiAction("!gather zoghal 16")),
            cell("Get Iron", () -> apiAction("!gather ahan 16")),
            cell("Get Food", () -> apiAction("!gather food 8")),
            cell("Harvest Crops", () -> apiAction("!gather crops")),
            cell("Social On", () -> apiAction("!social on")),
            cell("Social Off", () -> apiAction("!social off")),
            cell("Clear Tasks", () -> apiAction("!clear")),
            cell("Stop Everything", () -> apiAction("!stop")),
            cell("Refresh Status", this::forceRefresh));
        contextText = "Task: " + botState.botTask + "  |  Busy: " + botState.botBusy;
    }

    private void buildActivity() {
        int left = contentLeft() + 15;
        int available = contentWidth() - 30;
        int gap = 6;
        int fieldY = height - 64;
        int buttonY = height - 38;

        chatField = new TextFieldWidget(textRenderer, left, fieldY, available, 20, Text.literal("Message or /command"));
        chatField.setMaxLength(200);
        chatField.setPlaceholder(Text.literal("Message, or /command"));
        addDrawableChild(chatField);

        int buttonW = AydreamLayout.cellWidth(available, 3, gap);
        addButton(left, buttonY, buttonW, 20, "Send", this::sendChatField);
        addButton(left + buttonW + gap, buttonY, buttonW, 20, "Reconnect", session::reconnectBot);
        addButton(left + (buttonW + gap) * 2, buttonY, buttonW, 20, "Clear", () -> {
            session.clearLogs();
            logScroll = 0;
        });
        contextText = "";
    }

    private void sendChatField() {
        if (chatField == null) return;
        String text = chatField.getText();
        if (text.isBlank()) return;
        session.sendChat(text);
        chatField.setText("");
        logScroll = 0;
    }

    private static final String[] BOT_LABELS = {
        "Server host", "Port", "Bot username", "Version", "Owner (controller)", "Command after login", "New password (empty = keep)"
    };

    private void buildBotSettings() {
        botFields.clear();
        formLabels.clear();
        AydreamJson.SettingsSnapshot saved = session.botSettings();
        String[] values = saved == null
            ? new String[] {"", "", "", "", "", "", ""}
            : new String[] {saved.host(), saved.port(), saved.username(), saved.version(), saved.controller(), saved.redirectCommand(), ""};

        int left = contentLeft() + 15;
        int available = contentWidth() - 30;
        int gap = 12;
        int cols = available >= 440 ? 2 : 1;
        int fieldW = AydreamLayout.cellWidth(available, cols, gap);
        int top = 120;
        int pitch = 34;

        for (int i = 0; i < BOT_LABELS.length; i++) {
            int x = left + (i % cols) * (fieldW + gap);
            int y = top + (i / cols) * pitch;
            TextFieldWidget field = new TextFieldWidget(textRenderer, x, y, fieldW, 18, Text.literal(BOT_LABELS[i]));
            field.setMaxLength(i == 6 ? 128 : 100);
            field.setText(values[i]);
            addDrawableChild(field);
            botFields.add(field);
            formLabels.add(new FormLabel(BOT_LABELS[i], x, y - 11));
        }

        int rows = (BOT_LABELS.length + cols - 1) / cols;
        addGrid(top + rows * pitch + 2, 100, 22, 6,
            cell("Save", () -> submitBotSettings(false)),
            cell("Save & Reconnect", () -> submitBotSettings(true)),
            cell("Reload", session::loadBotSettings));
        contextText = "";
    }

    private void submitBotSettings(boolean reconnect) {
        if (botFields.size() < BOT_LABELS.length) return;
        session.saveBotSettings(new AydreamSession.BotForm(
            botFields.get(0).getText(), botFields.get(1).getText(), botFields.get(2).getText(),
            botFields.get(3).getText(), botFields.get(4).getText(), botFields.get(5).getText(),
            botFields.get(6).getText()), reconnect);
        botFields.get(6).setText("");
    }

    private void buildInventory() {
        int left = contentLeft() + 15;
        int top = 150;
        int available = Math.max(120, contentWidth() - 30);
        int gap = 8;
        int cols = AydreamLayout.columns(available, 112, gap);
        int cellW = AydreamLayout.cellWidth(available, cols, gap);

        addButton(left, top, cellW, 26, "Refresh", session::refreshInventory);
        if (cols > 1) addButton(left + cellW + gap, top, cellW, 26, "Equip Armor", () -> apiAction("!armor"));
        else addButton(left, top + 32, cellW, 26, "Equip Armor", () -> apiAction("!armor"));
        if (cols > 2) addButton(left + (cellW + gap) * 2, top, cellW, 26, "Best Tool", () -> apiAction("!tool"));
        else addButton(left, top + 64, cellW, 26, "Best Tool", () -> apiAction("!tool"));

        contextText = "Held: " + botState.heldItem;
        int gridTop = top + (cols > 2 ? 38 : 96);
        int perPage = Math.max(1, cols * Math.max(1, (height - gridTop - 48) / 32));
        int start = page * perPage;
        int end = Math.min(start + perPage, botState.inventoryItems.size());
        for (int i = start; i < end; i++) {
            int index = i - start;
            int col = index % cols;
            int row = index / cols;
            addButton(left + col * (cellW + gap), gridTop + row * 32, cellW, 26, botState.inventoryItems.get(i), () -> {});
        }
        int navY = Math.min(height - 34, gridTop + ((end - start + cols - 1) / cols) * 32 + 4);
        if (start > 0) addButton(left, navY, 64, 22, "<", () -> { page--; init(); });
        if (end < botState.inventoryItems.size()) addButton(left + 72, navY, 64, 22, ">", () -> { page++; init(); });
    }

    private void openUpdates() {
        category = "updates";
        page = 0;
        session.clearUpdateMessage();
        session.checkForUpdates(true);
        init();
    }

    private void buildUpdates() {
        int top = 132;
        contextText = "Automatic update check uses the Aydream GitHub release.";
        if (session.updateInfo().available()) {
            addGrid(top + 70, 120, 30, 8,
                cell("Download Update", session::downloadUpdate),
                cell("Restart & Update", session::restartAndUpdate),
                cell("Later", () -> open("dashboard")));
        } else {
            addGrid(top + 70, 140, 30, 8, cell("Check Again", this::openUpdates));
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

        addGrid(top + 100, 100, 28, 8,
            cell("Save Settings", this::saveConfig),
            cell("Test API", this::testConnection),
            cell("Reset", this::resetConfig));
        contextText = "The API is restricted to this computer. Tokens are stored in the local Minecraft config.";
    }

    private String contextText = "";

    private void buildActions() {
        addGrid(205, 110, 30, 10,
            cell(actions.busy() ? "Running..." : "Run", session::runGithubWorkflow),
            cell("Stop", session::stopGithubWorkflow),
            cell("Refresh", () -> session.refreshGithubActions(true)));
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
        if (value.equals("activity")) {
            logScroll = 0;
            session.refreshLogs(true);
        }
        if (value.equals("bot")) session.loadBotSettings();
        if (value.equals("updates")) {
            session.clearUpdateMessage();
            session.checkForUpdates(true);
        }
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
            case LOGS -> false;
            case BOT -> category.equals("bot");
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
        int panelW = Math.max(140, width - panelX - 12);
        int panelY = 76;
        int panelH = Math.max(120, height - panelY - 12);

        AydreamUi.panel(context, 12, 12, sideW, height - 24, false);
        AydreamUi.panel(context, panelX, 12, panelW, 54, true);
        AydreamUi.panel(context, panelX, panelY, panelW, panelH, false);

        context.fill(24, 25, 50, 51, AydreamTheme.ACCENT);
        context.drawText(textRenderer, Text.literal("A"), 32, 31, AydreamTheme.WHITE, true);
        context.drawText(textRenderer, Text.literal("AYDREAM"), 58, 25, AydreamTheme.WHITE, true);
        int subtitleSpace = sideW - 54;
        String subtitle = textRenderer.getWidth("CLIENT CONTROL") <= subtitleSpace ? "CLIENT CONTROL"
            : textRenderer.getWidth("CONTROL") <= subtitleSpace ? "CONTROL" : "";
        if (!subtitle.isEmpty()) {
            context.drawText(textRenderer, Text.literal(subtitle), 58, 39, AydreamTheme.MUTED, false);
        }
        context.drawText(textRenderer, Text.literal("NAVIGATION"), 24, 62, AydreamTheme.DIM, true);

        int activeIndex = activeSidebarIndex();
        int visible = sidebarVisibleCount();
        if (activeIndex >= sidebarScroll && activeIndex < sidebarScroll + visible) {
            int y = 72 + (activeIndex - sidebarScroll) * sidebarSpacing();
            context.fill(18, y, sideW + 5, y + 22, AydreamTheme.ACCENT_SOFT);
            context.fill(18, y, 21, y + 22, AydreamTheme.ACCENT);
        }
        if (visible < SIDEBAR_LABELS.length) {
            if (sidebarScroll > 0) {
                context.drawText(textRenderer, Text.literal("^"), sideW - 6, 62, AydreamTheme.ACCENT, true);
            }
            if (sidebarScroll + visible < SIDEBAR_LABELS.length) {
                context.drawText(textRenderer, Text.literal("v"), sideW - 6, height - 24, AydreamTheme.ACCENT, true);
            }
        }

        String pageTitle = category.startsWith("player:")
            ? "PLAYER / " + category.substring(7).toUpperCase()
            : category.equals("dashboard") ? "Overview" : category.equals("actions") ? "GitHub Actions" : category.substring(0, 1).toUpperCase() + category.substring(1);
        String heading = "AYDREAM / " + pageTitle.toUpperCase();
        if (panelW < 300 && textRenderer.getWidth(heading) > panelW - 28) heading = "AYDREAM";
        context.drawText(textRenderer, Text.literal(heading), panelX + 12, 20, AydreamTheme.WHITE, true);
        if (panelW >= 330) {
            context.drawText(textRenderer, Text.literal("Minecraft 1.21.8 • Local API"), panelX + 12, 39, AydreamTheme.MUTED, false);
        }

        int statusColor = botStatusColor();
        int statusX = panelW < 300 ? panelX + 12 : Math.max(panelX + 12, width - 158);
        int statusY = panelW < 300 ? 43 : 28;
        context.fill(statusX, statusY, statusX + 10, statusY + 11, statusColor);
        context.drawText(textRenderer, Text.literal(botStatusLabel()), statusX + 15, statusY + 1, statusColor, true);

        if (category.equals("dashboard")) {
            context.drawText(textRenderer, Text.literal("Your bot at a glance"), panelX + 22, 91, AydreamTheme.WHITE, true);
            context.drawText(textRenderer, Text.literal("Live status from your local Aydream API"), panelX + 22, 106, AydreamTheme.MUTED, false);

            int innerX = panelX + 14;
            int innerW = Math.max(112, panelW - 28);
            int cardY = 126;
            int gap = innerW < 360 ? 5 : 8;
            int cardW = Math.max(34, (innerW - gap * 2) / 3);
            int x1 = innerX;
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
                context.drawText(textRenderer, Text.literal(dashboardHint()), x1 + 4, lineY, AydreamTheme.DIM, false);
            }
            int rightX = panelX + Math.max(90, panelW / 2);
            context.drawText(textRenderer, Text.literal("SAVED HOMES  " + botState.savedHomes.size()), rightX, 218, AydreamTheme.WHITE, true);
            for (int i = 0; i < Math.min(3, botState.savedHomes.size()); i++) {
                context.drawText(textRenderer, Text.literal("• " + botState.savedHomes.get(i)), rightX + 2, 235 + i * 13, AydreamTheme.MUTED, false);
            }
            context.drawText(textRenderer, Text.literal("QUICK CONTROLS"), innerX + 2, 270, AydreamTheme.ACCENT, true);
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

        context.drawText(textRenderer, Text.literal("/dream"), 22, height - 14, AydreamTheme.DIM, false);
        if (category.equals("activity")) renderLogs(context, panelX);
        if (category.equals("bot")) renderBotForm(context, panelX);
        super.render(context, mouseX, mouseY, delta);
    }

    private String botStatusLabel() {
        if (!botState.apiOnline) return "API OFFLINE";
        return switch (botState.connectionState) {
            case "connected" -> "BOT ONLINE";
            case "connecting" -> "CONNECTING";
            case "reconnecting" -> "RETRY " + botState.retryIn + "s";
            case "disconnected" -> "BOT OFFLINE";
            default -> "ONLINE";
        };
    }

    private int botStatusColor() {
        if (!botState.apiOnline) return AydreamTheme.RED;
        return switch (botState.connectionState) {
            case "connecting", "reconnecting" -> AydreamTheme.ORANGE;
            case "disconnected" -> AydreamTheme.RED;
            default -> AydreamTheme.GREEN;
        };
    }

    /** One line explaining why nothing is shown yet. */
    private String dashboardHint() {
        if (!botState.apiOnline) {
            String reason = session.settingsMessage();
            return reason.isEmpty() || reason.equals("Connected") ? "Waiting for API connection" : "API: " + reason;
        }
        if (!botState.connectionState.equals("connected") && !botState.connectionState.equals("unknown")) {
            String reason = botState.connectionReason.isEmpty() ? "" : " (" + botState.connectionReason + ")";
            return "Bot " + botState.connectionState + reason;
        }
        return "No players nearby";
    }

    private void renderLogs(DrawContext context, int panelX) {
        int x = contentLeft() + 15;
        int w = contentWidth() - 30;
        int top = 104;
        int bottom = height - 72;
        int lineHeight = 10;
        int rows = Math.max(2, (bottom - top) / lineHeight);

        context.drawText(textRenderer, Text.literal(botStatusLabel()), panelX + 100, 91, botStatusColor(), true);
        if (!botState.connectionReason.isEmpty() && !botState.connectionState.equals("connected")) {
            String reason = textRenderer.trimToWidth(botState.connectionReason, Math.max(40, w - 190));
            context.drawText(textRenderer, Text.literal(reason), panelX + 190, 91, AydreamTheme.MUTED, false);
        }
        if (!botState.actionMessage.isEmpty()) {
            context.drawText(textRenderer, Text.literal(botState.actionMessage), x, height - 14, AydreamTheme.ACCENT, false);
        }

        context.fill(x - 4, top - 4, x + w + 4, bottom + 2, 0x66000000);
        List<String> lines = botState.logLines;
        int total = lines.size();
        if (total == 0) {
            String empty = botState.apiOnline ? "No log lines yet" : "Connect to the bot API to see logs";
            context.drawText(textRenderer, Text.literal(empty), x, top, AydreamTheme.DIM, false);
            return;
        }
        logScroll = Math.min(logScroll, Math.max(0, total - rows));
        int end = total - logScroll;
        int start = Math.max(0, end - rows);
        for (int i = start; i < end; i++) {
            String line = lines.get(i);
            int color = line.startsWith("[!]") || line.contains("ERROR") ? AydreamTheme.RED
                : line.startsWith("[+]") ? AydreamTheme.GREEN
                : line.startsWith("[*]") || line.startsWith("[-]") ? AydreamTheme.ORANGE
                : line.startsWith("[SERVER]") ? AydreamTheme.WHITE : AydreamTheme.MUTED;
            context.drawText(textRenderer, Text.literal(textRenderer.trimToWidth(line, w)), x, top + (i - start) * lineHeight, color, false);
        }
        if (logScroll > 0) {
            context.drawText(textRenderer, Text.literal("v " + logScroll), x + w - 24, bottom - 8, AydreamTheme.ACCENT, true);
        }
    }

    private void renderBotForm(DrawContext context, int panelX) {
        String message = session.botSettingsMessage();
        if (!message.isEmpty()) {
            boolean good = message.startsWith("Saved");
            context.drawText(textRenderer, Text.literal(textRenderer.trimToWidth(message, Math.max(60, contentWidth() - 90))),
                panelX + 100, 91, good ? AydreamTheme.GREEN : AydreamTheme.ORANGE, false);
        }
        for (FormLabel label : formLabels) {
            context.drawText(textRenderer, Text.literal(label.text()), label.x(), label.y(), AydreamTheme.DIM, false);
        }
    }

    @Override
    public void tick() {
        super.tick();
        switch (category) {
            case "dashboard", "players", "homes", "automation" -> session.refreshStatus(false);
            case "activity" -> {
                session.refreshStatus(false);
                session.refreshLogs(false);
            }
            case "actions" -> session.refreshGithubActions(false);
            default -> { }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean enter = keyCode == 257 || keyCode == 335;
        if (enter && category.equals("activity") && chatField != null && chatField.isFocused()) {
            sendChatField();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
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

    private record Cell(String label, Runnable action) {}

    private static Cell cell(String label, Runnable action) {
        return new Cell(label, action);
    }

    /** Adds responsive rows of equally wide buttons; returns the y just below the last row. */
    private int addGrid(int top, int minWidth, int cellHeight, int gap, Cell... cells) {
        int left = contentLeft() + 15;
        int available = contentWidth() - 30;
        int cols = AydreamLayout.columns(available, minWidth, gap);
        int cellW = AydreamLayout.cellWidth(available, cols, gap);
        for (int i = 0; i < cells.length; i++) {
            Cell c = cells[i];
            addButton(left + (i % cols) * (cellW + gap), top + (i / cols) * (cellHeight + gap), cellW, cellHeight, c.label(), c.action());
        }
        int rows = (cells.length + cols - 1) / cols;
        return top + rows * (cellHeight + gap);
    }

}

