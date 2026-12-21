package ir.aydream.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AydreamVersionTest {
    @Test
    void installedVersionIsExpandedAtBuildTime() {
        String version = AydreamUpdater.currentVersion();
        assertFalse(version.contains("$"), "version resource was not expanded: " + version);
        assertTrue(version.matches("\\d+(\\.\\d+)+"), "unexpected version: " + version);
    }

    @Test
    void sameVersionIsNotAnUpdate() {
        String current = AydreamUpdater.currentVersion();
        AydreamUpdater.UpdateInfo same = new AydreamUpdater.UpdateInfo(current, "https://x/a.jar", "", true);
        assertFalse(same.available());
        AydreamUpdater.UpdateInfo newer = new AydreamUpdater.UpdateInfo("999.0.0", "https://x/a.jar", "", true);
        assertTrue(newer.available());
    }
}
