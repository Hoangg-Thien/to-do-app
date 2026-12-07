package app.thoigian.auth.service;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

/** Sai 5 lần trong 15 phút thì khóa 15 phút. Chỉ có một tài khoản nên đếm chung. */
@Component
public class LoginThrottle {
	private static final int MAX_FAILURES = 5;
	private static final Duration WINDOW = Duration.ofMinutes(15);

	private final Clock clock;
	private final Deque<Instant> failures = new ArrayDeque<>();

	public LoginThrottle(Clock clock) { this.clock = clock; }

	public synchronized boolean isLocked() {
		Instant cutoff = clock.instant().minus(WINDOW);
		while (!failures.isEmpty() && !failures.peekFirst().isAfter(cutoff)) failures.pollFirst();
		return failures.size() >= MAX_FAILURES;
	}

	public synchronized void recordFailure() { failures.addLast(clock.instant()); }

	public synchronized void reset() { failures.clear(); }
}
