package com.taskforge;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitAllStrategy;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(
				DockerImageName.parse("pgvector/pgvector:0.8.1-pg16")
						.asCompatibleSubstituteFor("postgres"))
				.waitingFor(new WaitAllStrategy()
						.withStrategy(Wait.forLogMessage(".*database system is ready to accept connections.*\\s", 2))
						.withStrategy(Wait.forListeningPort()));
	}

}
