package it.giuseppefrattura.garminservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:startup_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
                "spring.jpa.hibernate.ddl-auto=none",
                "spring.liquibase.enabled=true",
                "DASHBOARD_USER=admin",
                "DASHBOARD_PASSWORD=admin",
                "GARMIN_API_KEY=test-key"
        }
)
class GarminServiceApplicationStartupTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void contextBootsAndServesHealthAndLogin() {
        ResponseEntity<String> health = restTemplate.getForEntity("/actuator/health", String.class);
        assertEquals(HttpStatus.OK, health.getStatusCode());

        ResponseEntity<String> login = restTemplate.getForEntity("/login.html", String.class);
        assertEquals(HttpStatus.OK, login.getStatusCode());
        assertNotNull(login.getBody());
        assertTrue(login.getBody().contains("action=\"/login\""));
        assertFalse(login.getBody().contains("/oauth2/authorization/google"));
        assertFalse(login.getBody().contains("btn-sso"));
    }
}
