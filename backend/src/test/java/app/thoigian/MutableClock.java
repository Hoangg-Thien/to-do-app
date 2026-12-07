package app.thoigian;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Đồng hồ giả cho test, luôn ở giờ Việt Nam. */
public class MutableClock extends Clock {
	public static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
	private Instant now = Instant.parse("2026-12-08T03:00:00Z"); // 10:00 giờ VN

	public void set(Instant instant) { now = instant; }
	public void setVn(String localDateTime) { now = LocalDateTime.parse(localDateTime).atZone(VN).toInstant(); }
	public void advanceMinutes(long m) { now = now.plusSeconds(m * 60); }

	@Override public ZoneId getZone() { return VN; }
	@Override public Clock withZone(ZoneId zone) { throw new UnsupportedOperationException(); }
	@Override public Instant instant() { return now; }
}
