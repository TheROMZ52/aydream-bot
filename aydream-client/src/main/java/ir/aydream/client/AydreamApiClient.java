package ir.aydream.client;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;

/**
 * Owns construction of authenticated requests to the local Aydream API.
 * UI screens decide what an endpoint means; this class only handles transport.
 */
public final class AydreamApiClient {
    private final HttpClient httpClient;

    public AydreamApiClient(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    public HttpRequest buildRequest(String baseUrl, String token, String path, String method, String body) {
        if (token == null || token.isBlank()) return null;
        if (baseUrl == null || path == null || !path.startsWith("/")) return null;

        try {
            URI uri = URI.create(baseUrl + path);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (!"http".equalsIgnoreCase(scheme)) return null;
            if (!"127.0.0.1".equals(host) && !"localhost".equalsIgnoreCase(host)) return null;

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(uri)
                .header("Authorization", "Bearer " + token)
                .timeout(java.time.Duration.ofSeconds(8));

            if ("POST".equalsIgnoreCase(method)) {
                builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body == null ? "" : body));
            } else if ("GET".equalsIgnoreCase(method)) {
                builder.GET();
            } else {
                return null;
            }
            return builder.build();
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    public HttpClient httpClient() {
        return httpClient;
    }
}
