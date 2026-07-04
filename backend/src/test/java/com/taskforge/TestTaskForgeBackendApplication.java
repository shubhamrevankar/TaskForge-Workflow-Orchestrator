package com.taskforge;

import org.springframework.boot.SpringApplication;

public class TestTaskForgeBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(TaskForgeApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
