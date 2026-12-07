package app.thoigian.auth.service;

import app.thoigian.MutableClock;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LoginThrottleTest {
	MutableClock clock = new MutableClock();
	LoginThrottle throttle = new LoginThrottle(clock);

	@Test
	void sixthAttemptBlockedAfterFiveFailures() {
		for (int i = 0; i < 5; i++) {
			assertThat(throttle.isLocked()).isFalse();
			throttle.recordFailure();
		}
		assertThat(throttle.isLocked()).isTrue();
	}

	@Test
	void unlocksAfter15Minutes() {
		for (int i = 0; i < 5; i++) throttle.recordFailure();
		clock.advanceMinutes(14);
		assertThat(throttle.isLocked()).isTrue();
		clock.advanceMinutes(1);
		assertThat(throttle.isLocked()).isFalse();
	}

	@Test
	void failuresOlderThan15MinutesDoNotCount() {
		for (int i = 0; i < 4; i++) throttle.recordFailure();
		clock.advanceMinutes(16);
		throttle.recordFailure();
		assertThat(throttle.isLocked()).isFalse();
	}

	@Test
	void successResetsCounter() {
		for (int i = 0; i < 4; i++) throttle.recordFailure();
		throttle.reset();
		throttle.recordFailure();
		assertThat(throttle.isLocked()).isFalse();
	}
}
