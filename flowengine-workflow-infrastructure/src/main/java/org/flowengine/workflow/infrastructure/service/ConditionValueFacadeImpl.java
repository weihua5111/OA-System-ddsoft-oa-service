package org.flowengine.workflow.infrastructure.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.service.ConditionValueFacade;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.Map;

/**
 * 20261126-chenweihua 条件用户「SQL查询/接口获取」比较值取数实现。
 * 依赖：DataSource（主库兜底）、JDK HttpClient。被依赖：应用层条件用户解析。
 * 约束：只允许 SELECT（配置 SQL 来自流程设计器，防误配破坏性语句）；
 * 5 秒超时防慢查询/慢接口拖垮提交事务；失败返回 null 不打断提交。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConditionValueFacadeImpl implements ConditionValueFacade {

    /** 取数超时：提交事务内同步执行，超过即放弃，阈值取常规接口 P99 的宽松上限 */
    private static final int TIMEOUT_SECONDS = 5;

    private final DataSource dataSource;

    @Override
    public String fetchBySql(Map<String, Object> conn, String sql) {
        if (sql == null || sql.isBlank()) return null;
        String trimmed = sql.trim();
        if (!trimmed.toLowerCase().startsWith("select")) {
            log.error("[ConditionValue] 配置SQL非SELECT，拒绝执行: {}", trimmed);
            return null;
        }
        try (Connection c = openConnection(conn);
             Statement st = c.createStatement()) {
            st.setQueryTimeout(TIMEOUT_SECONDS);
            try (ResultSet rs = st.executeQuery(trimmed)) {
                if (rs.next()) {
                    Object v = rs.getObject(1);
                    return v == null ? null : String.valueOf(v);
                }
            }
        } catch (Exception e) {
            log.error("[ConditionValue] SQL取数失败: {}", e.getMessage());
        }
        return null;
    }

    @Override
    public String fetchByInterface(Map<String, Object> conn, String url) {
        if (url == null || url.isBlank()) return null;
        String target = url.trim();
        if (!target.startsWith("http://") && !target.startsWith("https://")) {
            log.error("[ConditionValue] 接口地址非http(s)，拒绝请求: {}", target);
            return null;
        }
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(TIMEOUT_SECONDS)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(target))
                    .timeout(Duration.ofSeconds(TIMEOUT_SECONDS)).GET().build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            return resp.body() == null ? null : resp.body().trim();
        } catch (Exception e) {
            log.error("[ConditionValue] 接口取数失败: {}", e.getMessage());
            return null;
        }
    }

    /** conn 带 host 时连配置库，否则用系统主数据源（与旧系统缺省行为一致） */
    private Connection openConnection(Map<String, Object> conn) throws Exception {
        if (conn != null && conn.get("host") != null && !String.valueOf(conn.get("host")).isBlank()) {
            String host = String.valueOf(conn.get("host"));
            String port = conn.get("port") == null ? "5432" : String.valueOf(conn.get("port"));
            String database = conn.get("database") == null ? "postgres" : String.valueOf(conn.get("database"));
            String username = conn.get("username") == null ? "" : String.valueOf(conn.get("username"));
            String password = conn.get("password") == null ? "" : String.valueOf(conn.get("password"));
            return DriverManager.getConnection("jdbc:postgresql://" + host + ":" + port + "/" + database, username, password);
        }
        return dataSource.getConnection();
    }
}