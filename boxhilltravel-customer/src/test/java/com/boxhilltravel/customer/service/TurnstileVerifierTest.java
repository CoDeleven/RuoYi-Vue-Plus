package com.boxhilltravel.customer.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("dev")
@Tag("prod")
@Tag("local")
class TurnstileVerifierTest {

    /**
     * Verifier with the Cloudflare call stubbed out, so tests never touch the network.
     */
    private static class StubVerifier extends TurnstileVerifier {
        private final boolean siteverifyResult;
        private final AtomicInteger calls = new AtomicInteger();

        StubVerifier(String secret, boolean required, boolean siteverifyResult) {
            super(secret, "boxhilltravel.com", required);
            this.siteverifyResult = siteverifyResult;
        }

        @Override
        boolean callSiteverify(String token, String remoteIp) {
            calls.incrementAndGet();
            return siteverifyResult;
        }
    }

    @Test
    void notRequiredAndNoSecret_allowsSubmissionWithoutToken() {
        StubVerifier verifier = new StubVerifier("", false, false);
        assertTrue(verifier.verify(null, "1.2.3.4"));
        assertEquals(0, verifier.calls.get());
    }

    @Test
    void requiredAndNoSecret_failsClosed() {
        StubVerifier verifier = new StubVerifier("  ", true, true);
        assertFalse(verifier.verify(null, "1.2.3.4"));
        assertFalse(verifier.verify("some-token", "1.2.3.4"));
        assertEquals(0, verifier.calls.get());
    }

    @Test
    void secretSet_missingTokenIsRejectedInBothModes() {
        assertFalse(new StubVerifier("secret", false, true).verify("", "1.2.3.4"));
        assertFalse(new StubVerifier("secret", true, true).verify(null, "1.2.3.4"));
    }

    @Test
    void secretSet_tokenIsCheckedWithCloudflare() {
        StubVerifier ok = new StubVerifier("secret", true, true);
        assertTrue(ok.verify("token", "1.2.3.4"));
        assertEquals(1, ok.calls.get());

        StubVerifier bad = new StubVerifier("secret", true, false);
        assertFalse(bad.verify("token", "1.2.3.4"));
        assertEquals(1, bad.calls.get());
    }
}
