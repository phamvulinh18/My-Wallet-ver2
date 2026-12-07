package com.mywallet;

import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

@SpringBootApplication
public class MyWalletApplication {

	public static void main(String[] args) {
		new SpringApplicationBuilder(MyWalletApplication.class)
				.headless(false)
				.web(WebApplicationType.NONE)
				.run(args);
	}

}
