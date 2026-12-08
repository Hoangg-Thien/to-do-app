package app.thoigian.auth.service;

import app.thoigian.MutableClock;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LoginThrottleTest {
	static final String A = "203.0.113.5", B = "198.51.100.7";
	MutableClock clock = new MutableClock();
	LoginThrottle throttle = new LoginThrottle(clock);

	@Test
	void sixthAttemptBlockedAfterFiveFailures() {
		for (int i = 0; i < 5; i++) {
			assertThat(throttle.isLocked(A)).isFalse();
			throttle.recordFailure(A);
		}
		assertThat(throttle.isLocked(A)).isTrue();
	}

	@Test
	void countsPerIp() {
		for (int i = 0; i < 5; i++) throttle.recordFailure(A);
		assertThat(throttle.isLocked(A)).isTrue();
		assertThat(throttle.isLocked(B)).isFalse();
	}

	@Test
	void unlocksAfter15Minutes() {
		for (int i = 0; i < 5; i++) throttle.recordFailure(A);
		clock.advanceMinutes(14);
		assertThat(throttle.isLocked(A)).isTrue();
		clock.advanceMinutes(1);
		assertThat(throttle.isLocked(A)).isFalse();
	}

	@Test
	void failuresOlderThan15MinutesDoNotCount() {
		for (int i = 0; i < 4; i++) throttle.recordFailure(A);
		clock.advanceMinutes(16);
		throttle.recordFailure(A);
		assertThat(throttle.isLocked(A)).isFalse();
	}

	@Test
	void successResetsOnlyThatIp() {
		for (int i = 0; i < 4; i++) {
			throttle.recordFailure(A);
			throttle.recordFailure(B);
		}
		throttle.reset(A);
		throttle.recordFailure(A);
		throttle.recordFailure(B);
		assertThat(throttle.isLocked(A)).isFalse();
		assertThat(throttle.isLocked(B)).isTrue();
	}
}
