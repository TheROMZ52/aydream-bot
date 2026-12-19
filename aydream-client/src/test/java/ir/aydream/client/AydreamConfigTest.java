package ir.aydream.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AydreamConfigTest {
    private static final String DEFAULT = AydreamConfig.DEFAULT_API_URL;

    @Test
    void acceptsLocalHttpUrls() {
        assertEquals("http://127.0.0.1:31880", AydreamConfig.normalizeApiUrl("http://127.0.0.1:31880"));
        assertEquals("http://localhost:1234", AydreamConfig.normalizeApiUrl(" http://localhost:1234/ "));
    }

    @Test
    void rejectsUnsafeUrls() {
        for (String bad : new String[] {null, "", "  ", "https://127.0.0.1:1", "http://example.com:80",
            "http://127.0.0.1", "http://127.0.0.1:99999", "http://127.0.0.1:1/api", "not a url"}) {
            assertEquals(DEFAULT, AydreamConfig.normalizeApiUrl(bad), String.valueOf(bad));
        }
    }

    @Test
    void trimsTokens() {
        AydreamConfig config = new AydreamConfig(null, "  abc ", null);
        assertEquals("abc", config.apiToken());
        assertEquals("", config.githubToken());
        assertEquals(DEFAULT, config.apiUrl());
    }

    @Test
    void saveAndLoadRoundTrip(@TempDir Path dir) {
        assertTrue(AydreamConfig.save(dir, new AydreamConfig("http://localhost:4000", "tok", "gh")));
        AydreamConfig loaded = AydreamConfig.load(dir);
        assertEquals("http://localhost:4000", loaded.apiUrl());
        assertEquals("tok", loaded.apiToken());
        assertEquals("gh", loaded.githubToken());
    }

    @Test
    void missingFileGivesDefaults(@TempDir Path dir) {
        AydreamConfig loaded = AydreamConfig.load(dir);
        assertEquals(DEFAULT, loaded.apiUrl());
        assertEquals("", loaded.apiToken());
    }
}
