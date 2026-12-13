package com.isabelperfumes.auth;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptServiceTest {

    private static final class FakeClock extends Clock {
        private long nowMillis;

        void advanceMillis(long delta) {
            nowMillis += delta;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.systemDefault();
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(nowMillis);
        }
    }

    @Test
    void allowsFourFailuresAndLocksOnFifth() {
        FakeClock clock = new FakeClock();
        LoginAttemptService service = new LoginAttemptService(clock);
        for (int i = 0; i < 4; i++) {
            service.registerFailure("admin", "127.0.0.1");
            assertFalse(service.isLocked("admin", "127.0.0.1"));
        }
        service.registerFailure("admin", "127.0.0.1");
        assertTrue(service.isLocked("admin", "127.0.0.1"));
    }

    @Test
    void resetUnlocksAccount() {
        FakeClock clock = new FakeClock();
        LoginAttemptService service = new LoginAttemptService(clock);
        for (int i = 0; i < 5; i++) {
            service.registerFailure("admin", "127.0.0.1");
        }
        assertTrue(service.isLocked("admin", "127.0.0.1"));
        service.reset("admin", "127.0.0.1");
        assertFalse(service.isLocked("admin", "127.0.0.1"));
    }

    @Test
    void failuresExpireAfterFifteenMinutes() {
        FakeClock clock = new FakeClock();
        LoginAttemptService service = new LoginAttemptService(clock);
        for (int i = 0; i < 5; i++) {
            service.registerFailure("admin", "127.0.0.1");
        }
        assertTrue(service.isLocked("admin", "127.0.0.1"));
        clock.advanceMillis(16 * 60 * 1000);
        assertFalse(service.isLocked("admin", "127.0.0.1"));
    }

    @Test
    void failuresAfterExpiredWindowCountFromZero() {
        FakeClock clock = new FakeClock();
        LoginAttemptService service = new LoginAttemptService(clock);
        for (int i = 0; i < 5; i++) {
            service.registerFailure("admin", "127.0.0.1");
        }
        assertTrue(service.isLocked("admin", "127.0.0.1"));

        clock.advanceMillis(16 * 60 * 1000);
        // Al consultar se descartan los intentos vencidos.
        assertFalse(service.isLocked("admin", "127.0.0.1"));

        for (int i = 0; i < 4; i++) {
            service.registerFailure("admin", "127.0.0.1");
            assertFalse(service.isLocked("admin", "127.0.0.1"));
        }
        service.registerFailure("admin", "127.0.0.1");
        assertTrue(service.isLocked("admin", "127.0.0.1"));
    }

    @Test
    void trackingIsPerUsernameAndIp() {
        FakeClock clock = new FakeClock();
        LoginAttemptService service = new LoginAttemptService(clock);
        for (int i = 0; i < 5; i++) {
            service.registerFailure("admin", "127.0.0.1");
        }
        assertTrue(service.isLocked("admin", "127.0.0.1"));
        assertFalse(service.isLocked("admin", "10.0.0.1"));
        assertFalse(service.isLocked("other", "127.0.0.1"));
    }
}
