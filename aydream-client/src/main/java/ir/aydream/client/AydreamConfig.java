package ir.aydream.client;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Shared persistent configuration for the Aydream client UI and commands. */
public record AydreamConfig(String apiUrl, String apiToken, String githubToken) {
    public static final String DEFAULT_API_URL = "http://127.0.0.1:31880";

    public AydreamConfig {
        apiUrl = normalizeApiUrl(apiUrl);
        apiToken = apiToken == null ? "" : apiToken.trim();
        githubToken = githubToken == null ? "" : githubToken.trim();
    }

    public static AydreamConfig load(Path gameDirectory) {
        Path path = configPath(gameDirectory);
        Properties properties = new Properties();
        try (InputStream input = Files.exists(path) ? Files.newInputStream(path) : InputStream.nullInputStream()) {
            properties.load(input);
            return new AydreamConfig(
                properties.getProperty("api.url", DEFAULT_API_URL),
                properties.getProperty("api.token", ""),
                properties.getProperty("github.token", "")
            );
        } catch (Exception ignored) {
            return new AydreamConfig(DEFAULT_API_URL, "", "");
        }
    }

    public static boolean save(Path gameDirectory, AydreamConfig config) {
        Path path = configPath(gameDirectory);
        Properties properties = new Properties();
        properties.setProperty("api.url", config.apiUrl());
        properties.setProperty("api.token", config.apiToken());
        properties.setProperty("github.token", config.githubToken());
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream output = Files.newOutputStream(path)) {
                properties.store(output, "Aydream Client");
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static String normalizeApiUrl(String value) {
        if (value == null || value.isBlank()) return DEFAULT_API_URL;
        try {
            java.net.URI uri = java.net.URI.create(value.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (!"http".equalsIgnoreCase(scheme)) return DEFAULT_API_URL;
            if (!"127.0.0.1".equals(host) && !"localhost".equalsIgnoreCase(host)) return DEFAULT_API_URL;
            if (uri.getPath() != null && !uri.getPath().isEmpty() && !"/".equals(uri.getPath())) return DEFAULT_API_URL;
            int port = uri.getPort();
            if (port < 1 || port > 65535) return DEFAULT_API_URL;
            return "http://" + host + ":" + port;
        } catch (Exception ignored) {
            return DEFAULT_API_URL;
        }
    }

    private static Path configPath(Path gameDirectory) {
        return gameDirectory.resolve("config").resolve("aydream-client.properties");
    }
}
