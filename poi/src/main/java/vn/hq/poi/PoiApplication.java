package vn.hq.poi;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootApplication
public class PoiApplication {
    private static final Logger log = LoggerFactory.getLogger(PoiApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(PoiApplication.class, args);
    }

    @Bean
    SmartInitializingSingleton warmPoiDatabase(JdbcTemplate db) {
        // Open the pool before Tomcat accepts traffic. The first geofence call has a 3s budget.
        return () -> {
            try {
                db.queryForObject("SELECT 1", Integer.class);
            } catch (CannotGetJdbcConnectionException unavailable) {
                // Keep the health endpoint available while SQL Server recovers.
                log.warn("POI database unavailable at startup. The pool will retry on the next health check.");
            }
        };
    }
}
