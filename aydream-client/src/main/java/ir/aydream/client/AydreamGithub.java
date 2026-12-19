package ir.aydream.client;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;

/** Builds authenticated requests for the Aydream repository's GitHub API. */
public final class AydreamGithub {
    public static final String REPO_API = "https://api.github.com/repos/TheROMZ52/aydream-bot";
    public static final String WORKFLOW_FILE = "aydream-client.yml";

    private AydreamGithub() {}

    /** Returns null when the token is blank or the request cannot be built. */
    public static HttpRequest request(String token, String path, String method, String body) {
        if (token == null || token.isBlank()) return null;
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(REPO_API + path))
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("Authorization", "Bearer " + token)
                .header("User-Agent", "AydreamClient")
                .timeout(Duration.ofSeconds(10));
            if ("POST".equals(method)) {
                builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body == null ? "{}" : body));
            } else {
                builder.GET();
            }
            return builder.build();
        } catch (IllegalArgumentException error) {
            return null;
        }
    }
}
