package org.flowengine.common.mybatis.slow;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261219-chenweihua 裸 JDBC 慢 SQL 采集代理测试。
 */
@Tag("dev")
class SlowSqlJdbcDataSourceProxyTest {

    @AfterEach
    void clearHolder() {
        SlowSqlRecorderHolder.unregister();
    }

    @Test
    @DisplayName("低于慢阈值也如实上报：阈值判定在 recorder 侧，代理只负责计时与上报")
    void recordsEvenWhenExecutionIsFast() throws Exception {
        SlowSqlRecorder recorder = mock(SlowSqlRecorder.class);
        when(recorder.enabled()).thenReturn(true);
        SlowSqlRecorderHolder.register(recorder);

        DataSource raw = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        String sql = "SELECT * FROM biz_order WHERE id = ?";
        when(raw.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(sql)).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(mock(ResultSet.class));

        DataSource wrapped = SlowSqlJdbcDataSourceProxy.wrap(raw);
        assertNotSame(raw, wrapped);
        try (Connection c = wrapped.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            assertNotNull(p.executeQuery());
        }

        ArgumentCaptor<SqlTrace> captor = ArgumentCaptor.forClass(SqlTrace.class);
        verify(recorder).record(captor.capture());
        SqlTrace trace = captor.getValue();
        assertEquals("jdbc:SELECT", trace.mapperId());
        assertEquals(sql, trace.resolveSql());
        assertEquals(-1L, trace.rows());
        assertNull(trace.error());
        // mock 语句几乎零耗时，远低于默认 500ms 阈值，代理仍必须上报
        assertTrue(trace.durationMs() >= 0L && trace.durationMs() < 500L);

        // 关闭/释放路径不被破坏
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    @DisplayName("slow-log-writer 线程上的 SQL 不采集（防自采集）")
    void slowLogWriterThreadIsNotRecorded() throws Exception {
        SlowSqlRecorder recorder = mock(SlowSqlRecorder.class);
        when(recorder.enabled()).thenReturn(true);
        SlowSqlRecorderHolder.register(recorder);

        DataSource raw = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        String sql = "SELECT * FROM sys_slow_log WHERE id = ?";
        when(raw.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(sql)).thenReturn(statement);
        when(statement.executeUpdate()).thenReturn(1);

        DataSource wrapped = SlowSqlJdbcDataSourceProxy.wrap(raw);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread writer = new Thread(() -> {
            try (Connection c = wrapped.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
                p.executeUpdate();
            } catch (Throwable t) {
                failure.set(t);
            }
        }, "slow-log-writer");
        writer.start();
        writer.join(5000L);

        assertNull(failure.get(), "采集线程上的执行不应抛异常");
        verify(statement).executeUpdate();
        verify(recorder, never()).record(any());
    }

    @Test
    @DisplayName("写入 sys_slow_log / sys_slow_page 不采集（大小写与前导空白不敏感）")
    void slowLogTableWritesAreNotRecorded() throws Exception {
        SlowSqlRecorder recorder = mock(SlowSqlRecorder.class);
        when(recorder.enabled()).thenReturn(true);
        SlowSqlRecorderHolder.register(recorder);

        DataSource raw = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        String insertLog = "\n  insert into SYS_SLOW_LOG\n(log_type) values (?)";
        String insertPage = "  INSERT   INTO sys_slow_page (page_path) VALUES (?)";
        when(raw.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(insertLog)).thenReturn(statement);
        when(connection.prepareStatement(insertPage)).thenReturn(statement);
        when(statement.executeUpdate()).thenReturn(1);

        DataSource wrapped = SlowSqlJdbcDataSourceProxy.wrap(raw);
        try (Connection c = wrapped.getConnection();
             PreparedStatement p1 = c.prepareStatement(insertLog);
             PreparedStatement p2 = c.prepareStatement(insertPage)) {
            assertEquals(1, p1.executeUpdate());
            assertEquals(1, p2.executeUpdate());
        }

        verify(recorder, never()).record(any());
    }

    @Test
    @DisplayName("采集实现未注册（holder 为 null）时不记录、不抛异常且结果原样返回")
    void nullHolderSkipsRecordingWithoutException() throws Exception {
        SlowSqlRecorderHolder.unregister();

        DataSource raw = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        String sql = "UPDATE biz_order SET status = ? WHERE id = ?";
        when(raw.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(sql)).thenReturn(statement);
        when(statement.executeUpdate()).thenReturn(4);

        DataSource wrapped = SlowSqlJdbcDataSourceProxy.wrap(raw);
        try (Connection c = wrapped.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            assertEquals(4, p.executeUpdate());
        }
        verify(statement).executeUpdate();
    }

    @Test
    @DisplayName("recorder.enabled()==false 时同样短路不记录")
    void disabledRecorderSkipsRecording() throws Exception {
        SlowSqlRecorder recorder = mock(SlowSqlRecorder.class);
        when(recorder.enabled()).thenReturn(false);
        SlowSqlRecorderHolder.register(recorder);

        DataSource raw = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        String sql = "DELETE FROM biz_order WHERE id = ?";
        when(raw.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(sql)).thenReturn(statement);
        when(statement.executeUpdate()).thenReturn(1);

        DataSource wrapped = SlowSqlJdbcDataSourceProxy.wrap(raw);
        try (Connection c = wrapped.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            assertEquals(1, p.executeUpdate());
        }
        verify(recorder, never()).record(any());
    }

    @Test
    @DisplayName("unwrap / isWrapperFor 原样委托：DataSource 可 unwrap 回 HikariDataSource")
    void unwrapDelegatesToTarget() throws Exception {
        HikariDataSource hikari = new HikariDataSource();
        DataSource wrapped = SlowSqlJdbcDataSourceProxy.wrap(hikari);
        assertTrue(wrapped instanceof DataSource);
        assertSame(hikari, wrapped.unwrap(HikariDataSource.class));

        DataSource raw = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(raw.getConnection()).thenReturn(connection);
        when(connection.unwrap(Connection.class)).thenReturn(connection);
        when(connection.isWrapperFor(Connection.class)).thenReturn(true);

        Connection wrappedConnection = SlowSqlJdbcDataSourceProxy.wrap(raw).getConnection();
        assertSame(connection, wrappedConnection.unwrap(Connection.class));
        assertTrue(wrappedConnection.isWrapperFor(Connection.class));
    }

    @Test
    @DisplayName("重入保护：record 回调中再发起的 JDBC 调用不被采集，避免递归")
    void reentrantJdbcCallDuringRecordIsIgnored() throws Exception {
        DataSource raw = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(raw.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(mock(ResultSet.class));

        DataSource wrapped = SlowSqlJdbcDataSourceProxy.wrap(raw);
        AtomicReference<DataSource> wrappedRef = new AtomicReference<>(wrapped);
        AtomicInteger recordCalls = new AtomicInteger();
        SlowSqlRecorderHolder.register(new SlowSqlRecorder() {
            @Override
            public boolean enabled() {
                return true;
            }

            @Override
            public void record(SqlTrace trace) {
                recordCalls.incrementAndGet();
                try (Connection c = wrappedRef.get().getConnection();
                     PreparedStatement p = c.prepareStatement("SELECT 2")) {
                    p.executeQuery();
                } catch (SQLException ignored) {
                    // 仅测试重入保护，不关心模拟连接异常
                }
            }
        });

        try (Connection c = wrapped.getConnection(); PreparedStatement p = c.prepareStatement("SELECT 1")) {
            p.executeQuery();
        }

        assertEquals(1, recordCalls.get(), "记录动作内部触发的 SQL 不得再次进入采集");
    }

    @Test
    @DisplayName("执行异常原样抛出，同时如实上报 error 与更新行数")
    void errorIsPropagatedAndRecorded() throws Exception {
        SlowSqlRecorder recorder = mock(SlowSqlRecorder.class);
        when(recorder.enabled()).thenReturn(true);
        SlowSqlRecorderHolder.register(recorder);

        DataSource raw = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        String sql = "UPDATE biz_order SET status = ? WHERE id = ?";
        SQLException failure = new SQLException("deadlock");
        when(raw.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(sql)).thenReturn(statement);
        when(statement.executeUpdate()).thenThrow(failure);

        DataSource wrapped = SlowSqlJdbcDataSourceProxy.wrap(raw);
        try (Connection c = wrapped.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            SQLException thrown = assertThrows(SQLException.class, p::executeUpdate);
            assertSame(failure, thrown);
        }

        ArgumentCaptor<SqlTrace> captor = ArgumentCaptor.forClass(SqlTrace.class);
        verify(recorder).record(captor.capture());
        SqlTrace trace = captor.getValue();
        assertEquals("jdbc:UPDATE", trace.mapperId());
        assertSame(failure, trace.error());
        assertEquals(sql, trace.resolveSql());
    }

    @Test
    @DisplayName("BeanPostProcessor 只包装 DataSource，重复处理不二次包装；非 DataSource 原样返回")
    void beanPostProcessorWrapsOnceAndIgnoresOthers() {
        SlowSqlJdbcBeanPostProcessor processor = new SlowSqlJdbcBeanPostProcessor();
        String plainBean = "not-a-datasource";
        assertSame(plainBean, processor.postProcessAfterInitialization(plainBean, "plainBean"));

        DataSource raw = mock(DataSource.class);
        Object first = processor.postProcessAfterInitialization(raw, "dataSource");
        assertTrue(first instanceof DataSource);
        assertNotSame(raw, first);
        assertTrue(SlowSqlJdbcDataSourceProxy.isWrapped((DataSource) first));

        Object second = processor.postProcessAfterInitialization(first, "dataSource");
        assertSame(first, second, "已包装的 DataSource 不得再套一层代理");
    }
}
