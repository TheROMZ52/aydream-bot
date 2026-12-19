package ir.aydream.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.text.Text;

public final class AydreamButton extends PressableWidget {
    private final Runnable action;

    public AydreamButton(int x, int y, int width, int height, String label, Runnable action) {
        super(x, y, width, height, Text.literal(label));
        this.action = action;
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        appendDefaultNarrations(builder);
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        int x = getX();
        int y = getY();
        int right = x + width;
        int bottom = y + height;
        boolean highlighted = isHovered() || isFocused();

        int background = !active
            ? 0xFF171A24
            : highlighted ? 0xFF30294A : 0xFF202433;
        int border = highlighted ? AydreamTheme.ACCENT : AydreamTheme.BORDER;
        int foreground = active ? AydreamTheme.WHITE : AydreamTheme.DIM;

        context.fill(x, y, right, bottom, background);
        context.fill(x, y, right, y + 1, border);
        context.fill(x, bottom - 1, right, bottom, border);
        context.fill(x, y, x + 1, bottom, border);
        context.fill(right - 1, y, right, bottom, border);
        if (highlighted && active) {
            context.fill(x + 1, y + 1, x + 3, bottom - 1, AydreamTheme.ACCENT);
        }

        drawMessage(context, MinecraftClient.getInstance().textRenderer, foreground);
    }
}
