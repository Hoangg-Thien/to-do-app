package app.thoigian.auth.filter;

import app.thoigian.auth.controller.AuthController;
import app.thoigian.auth.service.LoginTokens;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/** Mọi /api/** cần cookie hợp lệ, trừ đăng nhập và khóa công khai của Web Push. */
@Component
public class AuthFilter extends OncePerRequestFilter {
	private static final Set<String> OPEN = Set.of("/api/auth/login", "/api/push/public-key");
	private final LoginTokens tokens;

	public AuthFilter(LoginTokens tokens) { this.tokens = tokens; }

	@Override
	protected boolean shouldNotFilter(HttpServletRequest req) {
		// Không dùng getRequestURI(): đó là đường dẫn thô, "/%61pi/..." hay "/api;x/..." sẽ lọt qua
		// trong khi Spring vẫn giải mã ra /api/... Servlet path + path info đã giải mã và bỏ ";...".
		String path = req.getServletPath() + (req.getPathInfo() == null ? "" : req.getPathInfo());
		return !path.startsWith("/api/") || OPEN.contains(path);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
			throws ServletException, IOException {
		String token = null;
		if (req.getCookies() != null) {
			for (Cookie c : req.getCookies()) if (c.getName().equals(AuthController.COOKIE)) token = c.getValue();
		}
		if (token == null || token.isEmpty() || !tokens.isValid(token)) {
			res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
			return;
		}
		chain.doFilter(req, res);
	}
}
