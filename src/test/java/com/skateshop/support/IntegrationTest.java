package com.skateshop.support;

import com.skateshop.catalog.application.CatalogQueryService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base for integration tests: full Spring context on PostgreSQL (Testcontainers), a movable clock, fixtures, and a
 * clean database before every test. Tests are NOT wrapped in a transaction on purpose — the code under test owns its
 * transactions (MANDATORY propagation, row locks, concurrency).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, IntegrationTest.Config.class, Fixtures.class})
public abstract class IntegrationTest {

    public static final Instant T0 = Instant.parse("2026-10-29T03:00:00Z");

    @TestConfiguration(proxyBeanMethods = false)
    static class Config {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(T0);
        }
    }

    @Autowired protected JdbcClient jdbc;
    @Autowired protected MutableClock clock;
    @Autowired protected Fixtures fx;
    @Autowired private CatalogQueryService catalog;

    @BeforeEach
    void cleanDatabase() {
        List<String> tables = jdbc.sql("""
                SELECT tablename FROM pg_tables
                 WHERE schemaname = 'public' AND tablename <> 'flyway_schema_history'
                """).query(String.class).list();
        jdbc.sql("TRUNCATE " + String.join(", ", tables) + " RESTART IDENTITY CASCADE").update();
        catalog.evictNavigation();
        clock.set(T0);
        fx.reset();
    }
}
