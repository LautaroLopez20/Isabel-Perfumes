package com.isabelperfumes.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final long WINDOW_MILLIS = 15 * 60 * 1000;

    private final Clock clock;
    private final Map<String, List<Long>> attemptsByKey = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService() {
        this(Clock.systemDefaultZone());
    }

    public LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public boolean isLocked(String username, String ip) {
        String key = key(username, ip);
        List<Long> attempts = attemptsByKey.get(key);
        if (attempts == null) {
            return false;
        }
        removeExpired(attempts);
        if (attempts.isEmpty()) {
            attemptsByKey.remove(key, attempts);
            return false;
        }
        return attempts.size() >= MAX_ATTEMPTS;
    }

    public void registerFailure(String username, String ip) {
        String key = key(username, ip);
        attemptsByKey.computeIfAbsent(key, k -> new ArrayList<>()).add(clock.millis());
    }

    public void reset(String username, String ip) {
        attemptsByKey.remove(key(username, ip));
    }

    private void removeExpired(List<Long> attempts) {
        long now = clock.millis();
        attempts.removeIf(t -> now - t >= WINDOW_MILLIS);
    }

    private String key(String username, String ip) {
        return username + ":" + ip;
    }
}
