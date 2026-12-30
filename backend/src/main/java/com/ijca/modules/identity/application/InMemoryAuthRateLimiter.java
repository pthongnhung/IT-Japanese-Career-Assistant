package com.ijca.modules.identity.application;

import com.ijca.shared.api.ApiException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Giới hạn tần suất theo cửa sổ trượt (sliding window) cho các endpoint xác thực công khai
 * (ví dụ gửi lại thư xác minh tối đa 3 lần / 15 phút theo IP & email hash).
 */
@Component
public class InMemoryAuthRateLimiter {

    private final Map<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();

    public void checkAndConsume(String bucketKey, int maxRequests, Duration window, Instant now) {
        if (maxRequests <= 0) {
            return;
        }
        Deque<Instant> timestamps = buckets.computeIfAbsent(bucketKey, ignored -> new ArrayDeque<>());
        Instant cutoff = now.minus(window);
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
                timestamps.removeFirst();
            }
            if (timestamps.size() >= maxRequests) {
                throw new ApiException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "RATE_LIMITED",
                        "auth.rate_limit.exceeded",
                        List.of(),
                        true
                );
            }
            timestamps.addLast(now);
        }
    }

    public void reset() {
        buckets.clear();
    }
}
