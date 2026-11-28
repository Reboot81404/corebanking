package com.bank.corebanking_prod;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.testcontainers.DockerClientFactory;

public class PostgresIntegrationCondition implements ExecutionCondition {

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        String testDbUrl = System.getenv("TEST_DB_URL");
        if (testDbUrl != null && !testDbUrl.isBlank()) {
            if (testDbUrl.toLowerCase().contains("corebanking_prod")) {
                return ConditionEvaluationResult.disabled("Rejected execution: TEST_DB_URL points to corebanking_prod");
            }
            return ConditionEvaluationResult.enabled("External TEST_DB_URL is provided for PostgreSQL integration testing.");
        }

        try {
            if (DockerClientFactory.instance().isDockerAvailable()) {
                return ConditionEvaluationResult.enabled("Docker daemon is available for Testcontainers PostgreSQL.");
            }
        } catch (Throwable t) {
            return ConditionEvaluationResult.disabled("Docker is not available: " + t.getMessage());
        }

        return ConditionEvaluationResult.disabled(
                "PostgreSQL integration tests require Docker or explicit TEST_DB_* environment variables."
        );
    }
}
