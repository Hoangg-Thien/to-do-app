package app.thoigian.auth.service;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Một IP sai 5 lần trong 15 phút thì IP đó bị khóa 15 phút.
 * Đếm theo IP để người lạ không khóa được chủ app; IP thật sau Caddy lấy nhờ server.forward-headers-strategy.
 */
@Component
public class LoginThrottle {
	private static final int MAX_FAILURES = 5;
	private static final Duration WINDOW = Duration.ofMinutes(15);

	private final Clock clock;
	private final Map<String, Deque<Instant>> failures = new HashMap<>();

	public LoginThrottle(Clock clock) { this.clock = clock; }

	public synchronized boolean isLocked(String ip) {
		Deque<Instant> q = failures.get(ip);
		if (q == null) return false;
		Instant cutoff = cutoff();
		while (!q.isEmpty() && !q.peekFirst().isAfter(cutoff)) q.pollFirst();
		if (q.isEmpty()) failures.remove(ip);
		return q.size() >= MAX_FAILURES;
	}

	public synchronized void recordFailure(String ip) {
		Instant cutoff = cutoff();
		// Bỏ các IP không còn lần sai nào trong cửa sổ, để map không phình mãi khi bị dò từ nhiều IP
		failures.values().removeIf(q -> !q.peekLast().isAfter(cutoff));
		failures.computeIfAbsent(ip, k -> new ArrayDeque<>()).addLast(clock.instant());
	}

	public synchronized void reset(String ip) { failures.remove(ip); }

	private Instant cutoff() { return clock.instant().minus(WINDOW); }
}
