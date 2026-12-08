package app.thoigian.push.service;

import app.thoigian.push.entity.PushSubscription;

/** Gửi một payload tới một máy, trả mã HTTP của dịch vụ push (Apple/Google). Test thay bằng bản giả. */
public interface PushGateway {
	int send(PushSubscription s, byte[] payload) throws Exception;
}
