package org.example.sd18_websitesneaker.chat.service;

import org.springframework.stereotype.Component;

import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * In-memory per-user rate limiter using sliding window.
 * Tracks request timestamps per (userId + action) and rejects if limit exceeded.
 */
@Component
public class ChatRateLimiter {

    // Key: "userId:action", Value: deque of timestamps (ms)
    private final Map<String, Deque<Long>> requestLog = new ConcurrentHashMap<>();

    // Rate limit configs: max requests per window (ms)
    private static final int MSG_LIMIT = 10;           // 10 messages
    private static final long MSG_WINDOW = 10_000;     // per 10 seconds

    private static final int TYPING_LIMIT = 5;         // 5 typing events
    private static final long TYPING_WINDOW = 5_000;   // per 5 seconds

    private static final int REACTION_LIMIT = 10;      // 10 reactions
    private static final long REACTION_WINDOW = 10_000; // per 10 seconds

    private static final int UPLOAD_LIMIT = 5;         // 5 uploads
    private static final long UPLOAD_WINDOW = 60_000;  // per 60 seconds

    private static final int API_LIMIT = 30;           // 30 API calls
    private static final long API_WINDOW = 10_000;     // per 10 seconds

    public boolean allowSendMessage(Integer userId) {
        return allow(userId + ":msg", MSG_LIMIT, MSG_WINDOW);
    }

    public boolean allowTyping(Integer userId) {
        return allow(userId + ":typing", TYPING_LIMIT, TYPING_WINDOW);
    }

    public boolean allowReaction(Integer userId) {
        return allow(userId + ":reaction", REACTION_LIMIT, REACTION_WINDOW);
    }

    public boolean allowUpload(Integer userId) {
        return allow(userId + ":upload", UPLOAD_LIMIT, UPLOAD_WINDOW);
    }

    public boolean allowApiCall(Integer userId) {
        return allow(userId + ":api", API_LIMIT, API_WINDOW);
    }

    private boolean allow(String key, int maxRequests, long windowMs) {
        long now = System.currentTimeMillis();
        long windowStart = now - windowMs;

        Deque<Long> timestamps = requestLog.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());

        // Evict expired entries
        while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
            timestamps.pollFirst();
        }

        if (timestamps.size() >= maxRequests) {
            return false;
        }

        timestamps.addLast(now);
        return true;
    }

    /**
     * Periodic cleanup of stale keys (call from a scheduled task or leave for GC).
     * Keys with no recent activity are removed to prevent memory leak.
     */
    public void cleanup() {
        long now = System.currentTimeMillis();
        long maxWindow = 60_000; // Longest window
        requestLog.entrySet().removeIf(entry -> {
            Deque<Long> timestamps = entry.getValue();
            return timestamps.isEmpty() || timestamps.peekLast() < (now - maxWindow);
        });
    }
}
