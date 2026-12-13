package com.isabelperfumes;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
public class ContextLoadsIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    Flyway flyway;

    @Test
    void contextLoadsWithFlywayApplied() {
        assertEquals(3, flyway.info().applied().length, "Flyway debería haber aplicado las 3 migraciones");
    }
}