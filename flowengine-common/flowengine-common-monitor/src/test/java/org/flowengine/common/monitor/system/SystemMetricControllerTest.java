package org.flowengine.common.monitor.system;

import org.flowengine.common.core.domain.R;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 20261219-chenweihua：验证 /monitor/system/summary 在无数据源/JdbcTemplate 时分区降级不抛错，
 * 以及 2s 快照缓存能把并发轮询折叠成一次采集。
 */
@Tag("dev")
class SystemMetricControllerTest {

    @SuppressWarnings("unchecked")
    private static <T> ObjectProvider<T> emptyProvider() {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        return provider;
    }

    @Test
    void summaryShouldDegradeWhenProvidersMissing() {
        ObjectProvider<DataSource> dataSourceProvider = emptyProvider();
        ObjectProvider<JdbcTemplate> jdbcTemplateProvider = emptyProvider();
        SystemMetricController controller = new SystemMetricController(dataSourceProvider, jdbcTemplateProvider);

        R<Map<String, Object>> response = controller.summary();
        Map<String, Object> body = response.getData();

        assertNotNull(body);
        assertEquals("FlowEngine", body.get("app"));
        assertNotNull(body.get("timestamp"));
        assertEquals("unknown", ((Map<?, ?>) body.get("pool")).get("type"));
        assertEquals(Boolean.FALSE, ((Map<?, ?>) body.get("db")).get("available"));
        Map<?, ?> jvm = (Map<?, ?>) body.get("jvm");
        assertTrue(jvm.containsKey("heapUsedMb"));
        Map<?, ?> threads = (Map<?, ?>) body.get("threads");
        assertTrue(((Integer) threads.get("deadlocked")) >= -1);
        assertTrue(((Map<?, ?>) body.get("gc")).containsKey("names"));
        assertTrue(((Map<?, ?>) body.get("os")).containsKey("processors"));
    }

    @Test
    void summaryShouldReuseSnapshotWithinTtl() {
        ObjectProvider<DataSource> dataSourceProvider = emptyProvider();
        ObjectProvider<JdbcTemplate> jdbcTemplateProvider = emptyProvider();
        SystemMetricController controller = new SystemMetricController(dataSourceProvider, jdbcTemplateProvider);

        Map<String, Object> first = controller.summary().getData();
        Map<String, Object> second = controller.summary().getData();

        assertSame(first, second);
    }
}