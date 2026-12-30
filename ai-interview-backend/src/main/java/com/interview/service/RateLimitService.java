package com.interview.service;

import com.interview.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 单机内存限流。适合当前 Compose 单实例部署。
 */
@Service
public class RateLimitService {

    private static final long STALE_AFTER_MS = Duration.ofHours(1).toMillis();

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final AtomicInteger checks = new AtomicInteger();

    public void check(String key, int limit, Duration window, String message) {
        long now = System.currentTimeMillis();
        long cutoff = now - window.toMillis();
        if (checks.incrementAndGet() % 64 == 0 || hits.size() > 5_000) {
            evictStale(now);
        }
        while (true) {
            Deque<Long> queue = hits.computeIfAbsent(key, ignored -> new ArrayDeque<>());
            synchronized (queue) {
                if (hits.get(key) != queue) {
                    continue;
                }
                while (!queue.isEmpty() && queue.peekFirst() < cutoff) {
                    queue.removeFirst();
                }
                if (queue.size() >= limit) {
                    throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, message);
                }
                queue.addLast(now);
                return;
            }
        }
    }

    private void evictStale(long now) {
        long staleBefore = now - STALE_AFTER_MS;
        hits.entrySet().removeIf(entry -> {
            Deque<Long> queue = entry.getValue();
            synchronized (queue) {
                if (hits.get(entry.getKey()) != queue) {
                    return false;
                }
                Long last = queue.peekLast();
                return last == null || last < staleBefore;
            }
        });
    }
}
