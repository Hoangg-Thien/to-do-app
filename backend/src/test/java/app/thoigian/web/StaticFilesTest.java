package app.thoigian.web;

import app.thoigian.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Giao diện (bản build của frontend) được backend trả luôn, chung một tên miền với /api. */
class StaticFilesTest extends IntegrationTest {

	@Test
	void rootServesIndexWithoutLogin() throws Exception {
		mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
		mvc.perform(get("/index.html")).andExpect(status().isOk())
				.andExpect(content().string(containsString("trang-thu")))
				.andExpect(header().string("Cache-Control", "no-cache"));
	}

	@Test
	void serviceWorkerAlwaysRevalidated() throws Exception {
		// Không thì bản app mới không tới được iPhone
		mvc.perform(get("/sw.js")).andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-cache"));
	}

	@Test
	void assetsServed() throws Exception {
		mvc.perform(get("/assets/index-abc123.js")).andExpect(status().isOk())
				.andExpect(content().string(containsString("asset")));
	}

	@Test
	void manifestHasManifestContentType() throws Exception {
		mvc.perform(get("/manifest.json")).andExpect(status().isOk())
				.andExpect(header().string("Content-Type", containsString("application/json")));
	}

	@Test
	void apiStillNeedsLogin() throws Exception {
		mvc.perform(get("/api/today")).andExpect(status().isUnauthorized());
	}
}
