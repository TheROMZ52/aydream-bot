package ir.aydream.client;

import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

/** Uniform outcome of any HTTP call made through {@link AydreamApiService}. */
public record AydreamApiResult(Kind kind, int status, String body, String message) {
    public enum Kind { OK, HTTP_ERROR, TIMEOUT, OFFLINE, INVALID_REQUEST }

    public boolean ok() {
        return kind == Kind.OK;
    }

    public static AydreamApiResult fromResponse(HttpResponse<String> response) {
        int status = response.statusCode();
        String body = response.body() == null ? "" : response.body();
        Kind kind = status >= 200 && status < 300 ? Kind.OK : Kind.HTTP_ERROR;
        return new AydreamApiResult(kind, status, body, "HTTP " + status);
    }

    public static AydreamApiResult fromError(Throwable error) {
        Throwable cause = error;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException) && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof TimeoutException || cause instanceof HttpTimeoutException) {
            return new AydreamApiResult(Kind.TIMEOUT, 0, "", "Request timed out");
        }
        String text = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
        return new AydreamApiResult(Kind.OFFLINE, 0, "", text);
    }

    public static AydreamApiResult invalid(String message) {
        return new AydreamApiResult(Kind.INVALID_REQUEST, 0, "", message);
    }

    /** Short human-readable description for status lines. */
    public String describe() {
        return switch (kind) {
            case OK -> "OK";
            case HTTP_ERROR -> "HTTP " + status;
            case TIMEOUT -> "Request timed out";
            case OFFLINE -> "API offline";
            case INVALID_REQUEST -> message;
        };
    }
}
