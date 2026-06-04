package ma.supmti.ids;

import org.springframework.boot.SpringApplication;

public class TestIdsApplication {

	public static void main(String[] args) {
		SpringApplication.from(IdsApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
