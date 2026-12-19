package ir.aydream.client;

import org.junit.jupiter.api.Test;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AydreamApiResultTest {
    @Test
    void timeoutsAreRecognisedEvenWhenWrapped() {
        assertEquals(AydreamApiResult.Kind.TIMEOUT,
            AydreamApiResult.fromError(new CompletionException(new TimeoutException())).kind());
        assertEquals(AydreamApiResult.Kind.TIMEOUT,
            AydreamApiResult.fromError(new HttpTimeoutException("slow")).kind());
    }

    @Test
    void connectionFailuresAreOffline() {
        AydreamApiResult result = AydreamApiResult.fromError(new CompletionException(new ConnectException("refused")));
        assertEquals(AydreamApiResult.Kind.OFFLINE, result.kind());
        assertEquals("API offline", result.describe());
        assertFalse(result.ok());
    }

    @Test
    void invalidRequestDescribesItself() {
        assertEquals("API token missing", AydreamApiResult.invalid("API token missing").describe());
    }
}
