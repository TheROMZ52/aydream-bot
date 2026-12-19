package ir.aydream.client;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.security.MessageDigest;
import java.util.function.Consumer;

public final class AydreamUpdater {
    private static final String RELEASE_URL = "https://api.github.com/repos/TheROMZ52/aydream-bot/releases/latest";
    private static final String ASSET_NAME = "AydreamClient.jar";

    private AydreamUpdater() {}

    public record UpdateInfo(String version, String url, String digest, boolean checked) {
        public static UpdateInfo none() {
            return new UpdateInfo("", "", "", false);
        }

        public boolean available() {
            return checked && compare(currentVersion(), version) < 0 && !url.isBlank();
        }
    }

    public static String currentVersion() {
        try (InputStream input = AydreamUpdater.class.getResourceAsStream("/aydream.version")) {
            if (input == null) return "0.0.0";
            return new String(input.readAllBytes()).trim();
        } catch (Exception ignored) {
            return "0.0.0";
        }
    }

    /** Request for the latest release; sent through AydreamApiService. */
    public static HttpRequest releaseRequest() {
        return HttpRequest.newBuilder(URI.create(RELEASE_URL))
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "AydreamClient")
            .timeout(Duration.ofSeconds(10))
            .GET()
            .build();
    }

    /** Decodes a GitHub "latest release" response; never throws. */
    public static UpdateInfo parseRelease(String body) {
        try {
            JsonElement parsed = JsonParser.parseString(body == null ? "" : body);
            if (!parsed.isJsonObject()) return UpdateInfo.none();
            JsonObject root = parsed.getAsJsonObject();

            String version = "";
            String notes = text(root, "body");
            Matcher matcher = Pattern.compile("version=(\\S+)").matcher(notes);
            if (matcher.find()) version = matcher.group(1);
            if (version.isBlank()) {
                String tag = text(root, "tag_name");
                version = tag.startsWith("v") ? tag.substring(1) : tag;
            }

            String url = "";
            String digest = "";
            JsonElement assets = root.get("assets");
            if (assets != null && assets.isJsonArray()) {
                for (JsonElement element : (JsonArray) assets) {
                    if (!element.isJsonObject()) continue;
                    JsonObject asset = element.getAsJsonObject();
                    if (!ASSET_NAME.equals(text(asset, "name"))) continue;
                    url = text(asset, "browser_download_url");
                    digest = text(asset, "digest");
                    break;
                }
            }
            if (url.isBlank()) url = "https://github.com/TheROMZ52/aydream-bot/releases/download/latest/" + ASSET_NAME;
            return new UpdateInfo(version, url, digest, !version.isBlank());
        } catch (RuntimeException error) {
            return UpdateInfo.none();
        }
    }

    private static String text(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
    }

    public static void download(HttpClient client, UpdateInfo info, Consumer<String> callback) {
        if (!info.available()) {
            callback.accept("No update available");
            return;
        }
        Thread.startVirtualThread(() -> {
            try {
                Path runDir = net.minecraft.client.MinecraftClient.getInstance().runDirectory.toPath();
                Path updateDir = runDir.resolve("mods").resolve(".aydream-update");
                Files.createDirectories(updateDir);
                Path target = updateDir.resolve(ASSET_NAME);
                HttpRequest request = HttpRequest.newBuilder(URI.create(info.url()))
                    .header("User-Agent", "AydreamClient")
                    .timeout(Duration.ofSeconds(60))
                    .GET()
                    .build();
                Path partial = updateDir.resolve(ASSET_NAME + ".part");
                HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
                if (response.statusCode() != 200) throw new IllegalStateException("Download failed");
                try (InputStream input = response.body(); OutputStream output = Files.newOutputStream(partial)) {
                    input.transferTo(output);
                }
                if (!info.digest().isBlank() && !info.digest().equalsIgnoreCase("sha256:" + sha256(partial))) {
                    Files.deleteIfExists(partial);
                    throw new IllegalStateException("Checksum mismatch");
                }
                Files.move(partial, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                callback.accept("Update downloaded");
            } catch (Exception error) {
                callback.accept("Update failed: " + (error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage()));
            }
        });
    }

    public static void markDownloaded(String version) {
        try {
            Path runDir = net.minecraft.client.MinecraftClient.getInstance().runDirectory.toPath();
            Files.writeString(runDir.resolve("mods").resolve(".aydream-update").resolve("version.txt"), version);
        } catch (Exception ignored) {}
    }

    public static void scheduleReplacement(Path runDir, String version) throws Exception {
        Path updateDir = runDir.resolve("mods").resolve(".aydream-update");
        Path source = updateDir.resolve(ASSET_NAME);
        if (!Files.exists(source)) throw new IllegalStateException("Update not downloaded");
        Path modsDir = runDir.resolve("mods");
        Path target = findInstalledJar(modsDir);
        Path script = updateDir.resolve("apply-update.bat");
        String sourcePath = source.toAbsolutePath().toString().replace("'", "''");
        String targetPath = target.toAbsolutePath().toString().replace("'", "''");
        String scriptPath = script.toAbsolutePath().toString().replace("'", "''");
        String content = "@echo off\r\n"
            + "timeout /t 3 /nobreak >nul\r\n"
            + "powershell -NoProfile -ExecutionPolicy Bypass -Command \"Copy-Item -LiteralPath '" + sourcePath + "' -Destination '" + targetPath + "' -Force\"\r\n"
            + "del /f /q \"" + scriptPath + "\"\r\n";
        Files.writeString(script, content);
        new ProcessBuilder("cmd", "/c", "start", "", "/b", script.toAbsolutePath().toString()).start();
    }

    private static Path findInstalledJar(Path modsDir) throws Exception {
        Files.createDirectories(modsDir);
        Path fixed = modsDir.resolve(ASSET_NAME);
        if (Files.exists(fixed)) return fixed;
        try (var stream = Files.list(modsDir)) {
            return stream
                .filter(path -> path.getFileName().toString().matches("AydreamClient(?:-[^/]+)?\\.jar"))
                .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                .findFirst()
                .orElse(fixed);
        }
    }

    private static int compare(String left, String right) {
        try {
            String[] a = left.split("\\.");
            String[] b = right.split("\\.");
            for (int i = 0; i < Math.max(a.length, b.length); i++) {
                int av = i < a.length ? Integer.parseInt(a[i].replaceAll("[^0-9].*", "")) : 0;
                int bv = i < b.length ? Integer.parseInt(b[i].replaceAll("[^0-9].*", "")) : 0;
                if (av != bv) return Integer.compare(av, bv);
            }
        } catch (Exception ignored) {}
        return left.compareToIgnoreCase(right);
    }

    private static String sha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(path)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) digest.update(buffer, 0, read);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) result.append(String.format("%02x", value));
        return result.toString();
    }
}
