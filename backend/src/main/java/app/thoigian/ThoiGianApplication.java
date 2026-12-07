package app.thoigian;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.ZoneId;

@SpringBootApplication
public class ThoiGianApplication {
	public static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

	public static void main(String[] args) {
		// java -jar app.jar hash-password <mật khẩu>  → in mã băm để điền APP_PASSWORD_HASH
		if (args.length == 2 && args[0].equals("hash-password")) {
			System.out.println(new BCryptPasswordEncoder().encode(args[1]));
			return;
		}
		SpringApplication.run(ThoiGianApplication.class, args);
	}

	@Bean
	Clock clock() {
		return Clock.system(VN);
	}
}
