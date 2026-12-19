package ir.aydream.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;

public final class AydreamUi {
    private AydreamUi() {
    }

    public static void panel(DrawContext context, int x, int y, int width, int height, boolean highlighted) {
        if (width <= 0 || height <= 0) return;
        context.fill(x, y, x + width, y + height, AydreamTheme.SURFACE);
        context.fill(x, y, x + width, y + 1, AydreamTheme.BORDER);
        context.fill(x, y, x + 1, y + height, AydreamTheme.BORDER);
        context.fill(x + width - 1, y, x + width, y + height, AydreamTheme.BORDER);
        context.fill(x, y + height - 1, x + width, y + height, AydreamTheme.BORDER);
        if (highlighted) context.fill(x + 1, y + 1, x + width - 1, y + 3, AydreamTheme.ACCENT);
    }

    public static void card(DrawContext context, int x, int y, int width, int height, String label, String value, int accent) {
        if (width <= 0 || height <= 0) return;
        context.fill(x, y, x + width, y + height, AydreamTheme.SURFACE_RAISED);
        context.fill(x, y, x + 3, y + height, accent);
        context.drawText(net.minecraft.client.MinecraftClient.getInstance().textRenderer,
            Text.literal(label), x + 10, y + 8, AydreamTheme.MUTED, true);
        String shown = value == null || value.isBlank() ? "--" : value;
        if (shown.length() > Math.max(6, (width - 18) / 6)) {
            shown = shown.substring(0, Math.max(3, (width - 24) / 6)) + "…";
        }
        context.drawText(net.minecraft.client.MinecraftClient.getInstance().textRenderer,
            Text.literal(shown), x + 10, y + 25, AydreamTheme.WHITE, true);
    }
}
