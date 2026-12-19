package ir.aydream.client;

/** Pure layout math so pages adapt to any window size. */
public final class AydreamLayout {
    private AydreamLayout() {}

    /** How many columns of at least {@code minWidth} fit in {@code available} pixels. */
    public static int columns(int available, int minWidth, int gap) {
        return Math.max(1, (available + gap) / (minWidth + gap));
    }

    /** Width of one cell when {@code columns} cells share {@code available} pixels. */
    public static int cellWidth(int available, int columns, int gap) {
        return Math.max(40, (available - gap * (columns - 1)) / Math.max(1, columns));
    }
}
