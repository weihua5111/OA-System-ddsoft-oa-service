package org.flowengine.common.mybatis.slow;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261219-chenweihua：MyBatis 链与裸 JDBC 链的重复计数防护。
 *
 * <p>锁定的事实：开启裸 JDBC 采集后，同一条 SQL 不能被上报两次——
 * 处在 MyBatis Executor 调用内部时，JDBC 代理必须放行不采集。
 */
@Tag("dev")
class MyBatisExecutionMarkerTest {

    @AfterEach
    void clear() {
        SlowSqlRecorderHolder.unregister();
        while (MyBatisExecutionMarker.isInside()) {
            MyBatisExecutionMarker.exit();
        }
    }

    @Test
    @DisplayName("深度计数：嵌套 enter/exit 后才回到外部")
    void depthCounting() {
        assertFalse(MyBatisExecutionMarker.isInside());

        MyBatisExecutionMarker.enter();
        assertTrue(MyBatisExecutionMarker.isInside());

        MyBatisExecutionMarker.enter();
        MyBatisExecutionMarker.exit();
        // 嵌套一层退出后仍在区间内
        assertTrue(MyBatisExecutionMarker.isInside());

        MyBatisExecutionMarker.exit();
        assertFalse(MyBatisExecutionMarker.isInside());
    }

    @Test
    @DisplayName("多余的 exit 不会把计数变成负数")
    void extraExitIsSafe() {
        MyBatisExecutionMarker.exit();
        MyBatisExecutionMarker.exit();
        assertFalse(MyBatisExecutionMarker.isInside());

        MyBatisExecutionMarker.enter();
        assertTrue(MyBatisExecutionMarker.isInside());
        MyBatisExecutionMarker.exit();
        assertFalse(MyBatisExecutionMarker.isInside());
    }

    @Test
    @DisplayName("MyBatis 执行区间内的 JDBC 调用不被裸 JDBC 代理采集（防重复计数）")
    void jdbcProxySkipsInsideMyBatisExecution() throws Exception {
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

        // 模拟 MyBatis Executor 调用：进入区间 → 执行 JDBC → 退出
        MyBatisExecutionMarker.enter();
        try (Connection c = wrapped.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.executeQuery();
        } finally {
            MyBatisExecutionMarker.exit();
        }
        verify(recorder, never()).record(any(SqlTrace.class));

        // 退出区间后，同一条 SQL 照常被裸 JDBC 链采集
        try (Connection c = wrapped.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.executeQuery();
        }
        ArgumentCaptor<SqlTrace> captor = ArgumentCaptor.forClass(SqlTrace.class);
        verify(recorder).record(captor.capture());
        assertEquals("jdbc:SELECT", captor.getValue().mapperId());
    }
}
