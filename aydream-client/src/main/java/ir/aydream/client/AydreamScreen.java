package ir.aydream.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

public class AydreamScreen extends Screen {
    private final Screen parent;
    private final AydreamSession session;
    private final AydreamBotState botState;
    private final AydreamActionsState actions;
    private String category = "dashboard";
    private int page = 0;
    private int sidebarScroll = 0;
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

        int statusColor = botState.apiOnline ? AydreamTheme.GREEN : AydreamTheme.RED;
        int statusX = panelW < 300 ? panelX + 12 : Math.max(panelX + 12, width - 158);
        int statusY = panelW < 300 ? 43 : 28;
        context.fill(statusX, statusY, statusX + 10, statusY + 11, statusColor);
        context.drawText(textRenderer, Text.literal(botState.apiOnline ? "ONLINE" : "OFFLINE"), statusX + 15, statusY + 1, statusColor, true);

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
                context.drawText(textRenderer, Text.literal(botState.apiOnline ? "No players nearby" : "Waiting for API connection"), x1 + 4, lineY, AydreamTheme.DIM, false);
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

