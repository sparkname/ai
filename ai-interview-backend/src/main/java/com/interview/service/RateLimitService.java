package com.interview.service;

import com.interview.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单机内存限流。适合当前 Compose 单实例部署。
 */
@Service
public class RateLimitService {

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public void check(String key, int limit, Duration window, String message) {
        long now = System.currentTimeMillis();
        long cutoff = now - window.toMillis();
        Deque<Long> queue = hits.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && queue.peekFirst() < cutoff) {
                queue.removeFirst();
            }
            if (queue.size() >= limit) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, message);
            }
            queue.addLast(now);
        }
    }
}
