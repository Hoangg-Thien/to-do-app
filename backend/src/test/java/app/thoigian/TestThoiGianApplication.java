package app.thoigian;

import org.springframework.boot.SpringApplication;

public class TestThoiGianApplication {

	public static void main(String[] args) {
		SpringApplication.from(ThoiGianApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
