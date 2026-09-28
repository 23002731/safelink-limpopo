package com.safelink.safelink_limpopo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync   // lets EmailService send emails in the background
@SpringBootApplication
public class SafelinkLimpopoApplication {

	public static void main(String[] args) {
		SpringApplication.run(SafelinkLimpopoApplication.class, args);
	}

}
