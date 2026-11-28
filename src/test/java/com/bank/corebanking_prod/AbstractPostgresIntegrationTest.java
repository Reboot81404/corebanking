package com.bank.corebanking_prod;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

@Tag("postgres-integration")
@SpringBootTest
@ExtendWith(PostgresIntegrationCondition.class)
public abstract class AbstractPostgresIntegrationTest {

    private static final String TEST_DB_URL = System.getenv("TEST_DB_URL");
    private static final String TEST_DB_USERNAME = System.getenv("TEST_DB_USERNAME");
    private static final String TEST_DB_PASSWORD = System.getenv("TEST_DB_PASSWORD");

    private static PostgreSQLContainer<?> postgresContainer;

    static {
        if ((TEST_DB_URL == null || TEST_DB_URL.isBlank()) && isDockerAvailable()) {
            postgresContainer = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("corebanking_test")
                    .withUsername("testuser")
                    .withPassword("testpass");
            postgresContainer.start();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                if (postgresContainer != null && postgresContainer.isRunning()) {
                    postgresContainer.stop();
                }
            }));
        }
    }

    private static boolean isDockerAvailable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable t) {
            return false;
        }
    }

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        if (TEST_DB_URL != null && !TEST_DB_URL.isBlank()) {
            if (TEST_DB_URL.toLowerCase().contains("corebanking_prod")) {
                throw new IllegalStateException("External test database URL must never target production database (corebanking_prod).");
            }
            registry.add("spring.datasource.url", () -> TEST_DB_URL);
            registry.add("spring.datasource.username", () -> TEST_DB_USERNAME != null ? TEST_DB_USERNAME : "postgres");
            registry.add("spring.datasource.password", () -> TEST_DB_PASSWORD != null ? TEST_DB_PASSWORD : "");
            registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        } else if (postgresContainer != null && postgresContainer.isRunning()) {
            registry.add("spring.datasource.url", postgresContainer::getJdbcUrl);
            registry.add("spring.datasource.username", postgresContainer::getUsername);
            registry.add("spring.datasource.password", postgresContainer::getPassword);
            registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        } else {
            registry.add("spring.datasource.url", () -> "jdbc:h2:mem:postgres_fallback;DB_CLOSE_DELAY=-1;MODE=PostgreSQL");
            registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
            registry.add("spring.datasource.username", () -> "sa");
            registry.add("spring.datasource.password", () -> "");
        }
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.flyway.baseline-on-migrate", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }
}
