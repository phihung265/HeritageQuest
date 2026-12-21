package vn.hq.poi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

class PoiStartupTest {
    @Test void opensDatabaseDuringContextRefreshWithoutAnHttpRequest() {
        var db = mock(JdbcTemplate.class);
        try (var context = new GenericApplicationContext()) {
            context.registerBean(SmartInitializingSingleton.class, () -> new PoiApplication().warmPoiDatabase(db));
            context.refresh();
            verify(db).queryForObject("SELECT 1", Integer.class);
        }
    }

    @Test void transientDatabaseOutageDoesNotPreventStartup() {
        var db = mock(JdbcTemplate.class);
        when(db.queryForObject("SELECT 1", Integer.class))
                .thenThrow(new CannotGetJdbcConnectionException("SQL starting"));
        var warmup = new PoiApplication().warmPoiDatabase(db);
        assertDoesNotThrow(warmup::afterSingletonsInstantiated);
        verify(db).queryForObject("SELECT 1", Integer.class);
    }
}
