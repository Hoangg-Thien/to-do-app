package app.thoigian.push.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Một máy đã bật thông báo (một PushSubscription của trình duyệt). */
@Entity
public class PushSubscription {
	@Id
	private String endpoint;
	private String p256dh;
	private String auth;

	protected PushSubscription() {}

	public PushSubscription(String endpoint, String p256dh, String auth) {
		this.endpoint = endpoint;
		this.p256dh = p256dh;
		this.auth = auth;
	}

	public String endpoint() { return endpoint; }
	public String p256dh() { return p256dh; }
	public String auth() { return auth; }

	public void setKeys(String p256dh, String auth) {
		this.p256dh = p256dh;
		this.auth = auth;
	}
}
