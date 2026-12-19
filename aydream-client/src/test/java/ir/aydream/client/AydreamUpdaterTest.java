package ir.aydream.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AydreamUpdaterTest {
    @Test
    void readsVersionAndAssetFromRelease() {
        String json = "{\"tag_name\":\"latest\",\"body\":\"version=9.9.9\",\"assets\":["
            + "{\"name\":\"other.jar\",\"browser_download_url\":\"https://x/other\"},"
            + "{\"name\":\"AydreamClient.jar\",\"browser_download_url\":\"https://x/a.jar\",\"digest\":\"sha256:abc\"}]}";
        AydreamUpdater.UpdateInfo info = AydreamUpdater.parseRelease(json);
        assertTrue(info.checked());
        assertEquals("9.9.9", info.version());
        assertEquals("https://x/a.jar", info.url());
        assertEquals("sha256:abc", info.digest());
        assertTrue(info.available());
    }

    @Test
    void fallsBackToTagName() {
        AydreamUpdater.UpdateInfo info = AydreamUpdater.parseRelease("{\"tag_name\":\"v2.0.0\",\"assets\":[]}");
        assertEquals("2.0.0", info.version());
        assertTrue(info.url().endsWith("AydreamClient.jar"));
    }

    @Test
    void garbageGivesNoUpdate() {
        for (String bad : new String[] {null, "", "oops", "[]"}) {
            AydreamUpdater.UpdateInfo info = AydreamUpdater.parseRelease(bad);
            assertFalse(info.checked());
            assertFalse(info.available());
        }
    }
}
