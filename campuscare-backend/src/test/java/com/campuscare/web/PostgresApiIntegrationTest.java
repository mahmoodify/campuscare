package com.campuscare.web;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Runs every test of ApiIntegrationTest against a real PostgreSQL 16 started in Docker.
 * That also proves that the Flyway migrations (db/migration) apply on an empty database, that the entities match the
 * tables (Hibernate runs in "validate" mode) and that the database constraints accept everything the app does.
 * Skipped automatically when Docker is not running.
 */
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles(profiles = "postgres", inheritProfiles = false)
class PostgresApiIntegrationTest extends ApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
}
