package org.flowengine.common.monitor.slow;

import org.flowengine.common.monitor.AlertNotification;
import org.flowengine.common.monitor.AlertNotifier;
import org.flowengine.common.monitor.SlowQueryAspect.AlertLevel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261219-chenweihua：验证 SlowLogWriter 慢接口告警接通——
 * 阈值/级别判定、同 uri 限频去重、无 AlertNotifier Bean 容错、落库路径联动。
 */
@Tag("dev")
class SlowLogWriterAlertTest {

    private SlowLogWriter writer;

    @AfterEach
    void tearDown() {
        if (writer != null) {
            writer.shutdown();
        }
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<AlertNotifier> providerOf(AlertNotifier notifier) {
        ObjectProvider<AlertNotifier> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(notifier);
        return provider;
    }

    private static SlowLogProperties alertProperties() {
        SlowLogProperties properties = new SlowLogProperties();
        properties.setAlertEnabled(true);
        properties.setAlertThresholdMs(5000L);
        properties.setAlertDedupeWindowMs(60_000L);
        return properties;
    }

    private SlowLogWriter newWriter(SlowLogProperties properties, ObjectProvider<AlertNotifier> provider) {
        return newWriter(mock(JdbcTemplate.class), properties, provider);
    }

    private SlowLogWriter newWriter(JdbcTemplate jdbcTemplate, SlowLogProperties properties,
                                    ObjectProvider<AlertNotifier> provider) {
        SlowLogWriter w = new SlowLogWriter(jdbcTemplate, properties);
        w.setAlertNotifierProvider(provider);
        this.writer = w;
        return w;
    }

    private static SlowLogRecord requestRecord(String uri, String handler, long totalMs) {
        return new SlowLogRecord()
                .setLogType(SlowLogRecord.TYPE_REQUEST)
                .setUri(uri)
                .setHandler(handler)
                .setTotalMs(totalMs)
                .setRootCause("总耗时 " + totalMs + "ms，SQL 0ms，其他 " + totalMs + "ms：请求内没有任何 SQL")
                .setCreateTime(LocalDateTime.of(2026, 12, 19, 10, 0, 0));
    }

    @Test
    void belowThresholdShouldNotAlert() {
        AlertNotifier notifier = mock(AlertNotifier.class);
        SlowLogWriter w = newWriter(alertProperties(), providerOf(notifier));

        w.alertIfNeeded(requestRecord("/a", "AController.a", 4999L));

        verifyNoInteractions(notifier);
    }

    @Test
    void atThresholdShouldAlertCriticalWithSplitHandler() {
        AlertNotifier notifier = mock(AlertNotifier.class);
        SlowLogWriter w = newWriter(alertProperties(), providerOf(notifier));

        w.alertIfNeeded(requestRecord("/order/list", "OrderController.list", 5000L));

        ArgumentCaptor<AlertNotification> captor = ArgumentCaptor.forClass(AlertNotification.class);
        verify(notifier).sendAlert(captor.capture());
        AlertNotification n = captor.getValue();
        assertEquals(AlertLevel.CRITICAL, n.getLevel());
        assertEquals(5000L, n.getExecutionTimeMs());
        assertEquals(5000L, n.getThresholdMs());
        assertEquals("OrderController", n.getClassName());
        assertEquals("list", n.getMethodName());
        assertEquals("总耗时 5000ms，SQL 0ms，其他 5000ms：请求内没有任何 SQL", n.getDescription());
    }

    @Test
    void threeTimesThresholdShouldEscalateToExtreme() {
        AlertNotifier notifier = mock(AlertNotifier.class);
        SlowLogWriter w = newWriter(alertProperties(), providerOf(notifier));

        w.alertIfNeeded(requestRecord("/order/3x", "OrderController.three", 15000L));
        w.alertIfNeeded(requestRecord("/order/just-under-3x", "OrderController.under", 14999L));

        ArgumentCaptor<AlertNotification> captor = ArgumentCaptor.forClass(AlertNotification.class);
        verify(notifier, times(2)).sendAlert(captor.capture());
        List<AlertNotification> sent = captor.getAllValues();
        assertEquals(AlertLevel.EXTREME, sent.get(0).getLevel());
        assertEquals(AlertLevel.CRITICAL, sent.get(1).getLevel());
    }

    @Test
    void disabledByDefaultShouldNotAlert() {
        SlowLogProperties defaults = new SlowLogProperties();
        assertFalse(defaults.isAlertEnabled(), "alertEnabled 默认必须为 false");
        assertEquals(5000L, defaults.getAlertThresholdMs());
        assertEquals(60_000L, defaults.getAlertDedupeWindowMs());

        AlertNotifier notifier = mock(AlertNotifier.class);
        SlowLogWriter w = newWriter(defaults, providerOf(notifier));

        w.alertIfNeeded(requestRecord("/a", "AController.a", 60_000L));

        verifyNoInteractions(notifier);
    }

    @Test
    void sameUriWithinWindowShouldOnlyAlertOnce() {
        AlertNotifier notifier = mock(AlertNotifier.class);
        SlowLogWriter w = newWriter(alertProperties(), providerOf(notifier));

        w.alertIfNeeded(requestRecord("/a", "AController.a", 6000L));
        w.alertIfNeeded(requestRecord("/a", "AController.a", 7000L));
        w.alertIfNeeded(requestRecord("/b", "BController.b", 8000L));

        ArgumentCaptor<AlertNotification> captor = ArgumentCaptor.forClass(AlertNotification.class);
        verify(notifier, times(2)).sendAlert(captor.capture());
        assertEquals(6000L, captor.getAllValues().get(0).getExecutionTimeMs());
        assertEquals(8000L, captor.getAllValues().get(1).getExecutionTimeMs());
    }

    @Test
    void zeroDedupeWindowShouldNotSuppress() {
        SlowLogProperties properties = alertProperties();
        properties.setAlertDedupeWindowMs(0L);
        AlertNotifier notifier = mock(AlertNotifier.class);
        SlowLogWriter w = newWriter(properties, providerOf(notifier));

        w.alertIfNeeded(requestRecord("/a", "AController.a", 6000L));
        w.alertIfNeeded(requestRecord("/a", "AController.a", 7000L));

        verify(notifier, times(2)).sendAlert(any());
    }

    @Test
    void nonRequestRecordShouldNotAlert() {
        AlertNotifier notifier = mock(AlertNotifier.class);
        SlowLogWriter w = newWriter(alertProperties(), providerOf(notifier));

        SlowLogRecord sql = new SlowLogRecord()
                .setLogType(SlowLogRecord.TYPE_SQL)
                .setTotalMs(30_000L)
                .setRootCause("慢 SQL");
        SlowLogRecord timeout = requestRecord("/a", "REQUEST:TIMEOUT", 30_000L)
                .setLogType(SlowLogRecord.TYPE_CLIENT_TIMEOUT);
        w.alertIfNeeded(sql);
        w.alertIfNeeded(timeout);

        verifyNoInteractions(notifier);
    }

    @Test
    void missingAlertNotifierBeanShouldNotThrow() {
        SlowLogWriter withNullBean = newWriter(alertProperties(), providerOf(null));
        assertDoesNotThrow(() -> withNullBean.alertIfNeeded(requestRecord("/a", "AController.a", 20_000L)));

        // 连 provider 都没注入（2 参构造的生产形态在未走 setter 时）也不能炸
        SlowLogWriter withoutProvider = newWriter(alertProperties(), null);
        assertDoesNotThrow(() -> withoutProvider.alertIfNeeded(requestRecord("/a", "AController.a", 20_000L)));
    }

    @Test
    void notifierFailureShouldNotPropagate() {
        AlertNotifier notifier = mock(AlertNotifier.class);
        doThrow(new RuntimeException("webhook down")).when(notifier).sendAlert(any());
        SlowLogWriter w = newWriter(alertProperties(), providerOf(notifier));

        assertDoesNotThrow(() -> w.alertIfNeeded(requestRecord("/a", "AController.a", 6000L)));
    }

    @Test
    void persistPathShouldTriggerAlertAfterSuccessfulInsert() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        AlertNotifier notifier = mock(AlertNotifier.class);
        SlowLogWriter w = newWriter(jdbcTemplate, alertProperties(), providerOf(notifier));

        w.enqueue(requestRecord("/persist/hit", "PController.hit", 6000L));

        verify(notifier, timeout(3000)).sendAlert(any(AlertNotification.class));
    }

    @Test
    void persistFailureShouldNotTriggerAlert() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenThrow(new RuntimeException("db down"));
        AlertNotifier notifier = mock(AlertNotifier.class);
        SlowLogWriter w = newWriter(jdbcTemplate, alertProperties(), providerOf(notifier));

        w.enqueue(requestRecord("/persist/fail", "PController.fail", 6000L));
        // shutdown 会等待队列中的任务执行完毕，避免断言与消费线程竞态
        w.shutdown();
        this.writer = null;

        verifyNoInteractions(notifier);
    }
}
