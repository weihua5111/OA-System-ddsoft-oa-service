package org.flowengine.workflow.application.workflow.service;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.HttpBodyUtils;
import org.flowengine.common.core.utils.SsrfGuard;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.flowengine.database.service.IDatabaseConnService;
import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 步骤附加操作执行器：执行 SQL / HTTP 接口并写入流程操作日志。
 *
 * <p>依赖：{@link JdbcTemplate}（主库）、{@link ProcessOperateLogRepository}（流程日志表端口），
 * 由 SubmitPostProcessService 在附加操作分发时调用。
 *
 * <p>约束：20261130-chenweihua —— 配置由流程设计者录入，属于可执行内容，
 * 因此 SQL 只允许 DML、单条且有超时；HTTP 必须过 SSRF 守卫且有连接/读取超时与响应上限。
 *
 * <p>20261213-chenweihua：AD-002 第十一批端口化。日志写入由 ProcessOperateLogMapper.insertSafe
 * 直连换成 ProcessOperateLogRepository.insertSafe 既有端口（同一显式列集自定义 SQL，
 * operate_time 本就不在该列集内，落库行为逐字不变）；
 * 行为由 AppendFunExecutorServiceBehaviorLockTest 先行锁定。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppendFunExecutorService {

    private static final Set<String> ALLOWED_SQL_PREFIX = Set.of("INSERT", "UPDATE", "DELETE");
    private static final Set<String> ALLOWED_HTTP_METHOD = Set.of("GET", "POST", "PUT", "DELETE");
    private static final int SQL_TIMEOUT_SECONDS = 5;
    private static final int HTTP_CONNECT_TIMEOUT_SECONDS = 5;
    private static final int HTTP_REQUEST_TIMEOUT_SECONDS = 10;
    /** 日志只做摘要，响应体不进日志，避免把上游大响应写进数据库 */
    private static final int MAX_RESPONSE_BYTES = 64 * 1024;
    private static final int MAX_DETAIL_LENGTH = 500;
    /** fe_wf_operate_log.comment 是短文本列，摘要只写前 180 字 */
    private static final int MAX_COMMENT_LENGTH = 180;

    private final JdbcTemplate jdbcTemplate;
    private final ProcessOperateLogRepository processOperateLogRepository;
    /** 按 connectionId 取数据源配置；密码由该模块加密保管，流程配置里只存 ID */
    private final IDatabaseConnService databaseConnService;
    private final DatabasePasswordEncryptor databasePasswordEncryptor;

    /**
     * 执行单个附加操作；任何失败都转成一条失败日志，不中断流程提交。
     */
    public void execute(String event, Map<?, ?> config, String instId, String stepId,
                        String userId, String triggerType) {
        try {
            String detail;
            if ("executeSql".equals(event)) {
                detail = executeSql(config);
            } else if ("executeInterface".equals(event)) {
                detail = executeInterface(config);
            } else {
                return;
            }
            writeLog(instId, stepId, userId, triggerType, event, true, detail);
        } catch (Exception e) {
            log.warn("[附加操作] 执行失败: event={}, instId={}, stepId={}, err={}",
                    event, instId, stepId, e.getMessage());
            writeLog(instId, stepId, userId, triggerType, event, false, truncate(e.getMessage()));
        }
    }

    /**
     * 未上线的事件留一条失败日志，避免「配了却什么都不发生」的假可用。
     */
    public void recordUnsupported(String event, String instId, String stepId,
                                  String userId, String triggerType) {
        writeLog(instId, stepId, userId, triggerType, event, false, "该附加操作尚未上线");
    }

    /** 供其它附加操作（如启动业务）复用同一套流程日志格式。 */
    public void recordResult(String event, String instId, String stepId, String userId,
                             String triggerType, boolean success, String detail) {
        writeLog(instId, stepId, userId, triggerType, event, success, truncate(detail));
    }

    private String executeSql(Map<?, ?> config) {
        String sql = firstNonBlank(config.get("executeSql"), config.get("sql"));
        if (sql.isBlank()) {
            throw new IllegalArgumentException("未配置 SQL 内容");
        }
        // 结尾分号允许，中间分号意味着多条语句，逐条执行会造成不可控的连锁写入。
        sql = sql.strip();
        while (sql.endsWith(";")) {
            sql = sql.substring(0, sql.length() - 1).strip();
        }
        if (sql.isBlank() || sql.contains(";")) {
            throw new IllegalArgumentException("SQL 必须是一条 DML 语句");
        }
        String firstToken = sql.split("\\s+", 2)[0].toUpperCase(Locale.ROOT);
        if (!ALLOWED_SQL_PREFIX.contains(firstToken)) {
            throw new IllegalArgumentException("SQL 仅允许 INSERT / UPDATE / DELETE");
        }
        String finalSql = sql;
        JdbcTemplate target = resolveJdbcTemplate(config);
        int rows = target.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(finalSql);
            statement.setQueryTimeout(SQL_TIMEOUT_SECONDS);
            return statement;
        });
        return "SQL 执行成功，影响 " + rows + " 行";
    }

    /**
     * 附加操作配置只保存 connectionId，不保存 URL/账号/密码；
     * 未配置数据源时继续使用主库，兼容已经配好的存量流程。
     */
    private JdbcTemplate resolveJdbcTemplate(Map<?, ?> config) {
        String connectionId = firstNonBlank(config.get("sqlConnectionId"), config.get("connectionId"));
        if (connectionId.isBlank()) {
            return jdbcTemplate;
        }
        long id;
        try {
            id = Long.parseLong(connectionId);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("数据源ID格式错误: " + connectionId);
        }
        org.flowengine.database.domain.entity.DatabaseConnection connection =
                databaseConnService.getConnectionById(id);
        if (connection == null) {
            throw new IllegalArgumentException("数据源不存在: " + connectionId);
        }
        String url = connection.getJdbcUrl() != null && !connection.getJdbcUrl().isBlank()
                ? connection.getJdbcUrl()
                : buildJdbcUrl(connection);
        String password = databasePasswordEncryptor.decrypt(connection.getPassword());
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                url, connection.getUsername(), password);
        dataSource.setDriverClassName(driverClass(connection.getConnectionType()));
        return new JdbcTemplate(dataSource);
    }

    private static String buildJdbcUrl(org.flowengine.database.domain.entity.DatabaseConnection c) {
        String type = c.getConnectionType() == null
                ? "postgresql" : c.getConnectionType().toLowerCase(Locale.ROOT);
        int port = c.getPort() != null ? c.getPort() : defaultPort(type);
        String host = c.getHost();
        String database = c.getDatabaseName();
        return switch (type) {
            case "mysql", "mariadb" -> "jdbc:mysql://" + host + ":" + port + "/" + database
                    + "?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai";
            case "oracle" -> "jdbc:oracle:thin:@" + host + ":" + port + ":" + database;
            case "sqlserver" -> "jdbc:sqlserver://" + host + ":" + port + ";DatabaseName=" + database;
            default -> "jdbc:postgresql://" + host + ":" + port + "/" + database;
        };
    }

    private static String driverClass(String type) {
        if (type == null) {
            return "org.postgresql.Driver";
        }
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "mysql", "mariadb" -> "com.mysql.cj.jdbc.Driver";
            case "oracle" -> "oracle.jdbc.OracleDriver";
            case "sqlserver" -> "com.microsoft.sqlserver.jdbc.SQLServerDriver";
            default -> "org.postgresql.Driver";
        };
    }

    private static int defaultPort(String type) {
        return switch (type) {
            case "mysql", "mariadb" -> 3306;
            case "oracle" -> 1521;
            case "sqlserver" -> 1433;
            default -> 5432;
        };
    }

    private String executeInterface(Map<?, ?> config) {
        String url = firstNonBlank(config.get("executeInterface"), config.get("apiUrl"));
        if (url.isBlank()) {
            throw new IllegalArgumentException("未配置接口地址");
        }
        SsrfGuard.assertUrlAllowed(url);

        String method = firstNonBlank(config.get("apiMethod"), "POST").toUpperCase(Locale.ROOT);
        if (!ALLOWED_HTTP_METHOD.contains(method)) {
            throw new IllegalArgumentException("不支持的接口方法: " + method);
        }
        String body = firstNonBlank(config.get("apiBody"), "{}");

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(HTTP_CONNECT_TIMEOUT_SECONDS))
                .build();
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(HTTP_REQUEST_TIMEOUT_SECONDS));
        if ("GET".equals(method)) {
            builder.GET();
        } else {
            builder.header("Content-Type", "application/json;charset=UTF-8")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        try {
            HttpResponse<InputStream> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
            int status = response.statusCode();
            if (status < 200 || status >= 300) {
                HttpBodyUtils.readLimited(response.body(), MAX_RESPONSE_BYTES, StandardCharsets.UTF_8);
                throw new IllegalStateException("接口返回 HTTP " + status);
            }
            String result = HttpBodyUtils.readLimited(response.body(), MAX_RESPONSE_BYTES, StandardCharsets.UTF_8);
            return "接口调用成功，HTTP " + status + "，响应 " + result.length() + " 字符";
        } catch (Exception e) {
            throw new IllegalStateException("接口调用失败: " + e.getMessage(), e);
        }
    }

    private void writeLog(String instId, String stepId, String userId, String triggerType,
                          String event, boolean success, String detail) {
        if (instId == null || instId.isBlank()) {
            return;
        }
        try {
            ProcessOperateLog po = ProcessOperateLog.builder()
                    .id(IdWorker.getId())
                    .processInstanceId(instId)
                    .stepInstanceId(stepId != null ? stepId : "")
                    .operator(userId != null ? userId : "system")
                    .action("APPEND_" + event.toUpperCase(Locale.ROOT))
                    .comment(truncate((success ? "附加操作成功：" : "附加操作失败：") + detail, MAX_COMMENT_LENGTH))
                    .operateTime(LocalDateTime.now())
                    .build();
            Map<String, Object> extra = new LinkedHashMap<>();
            extra.put("appendFun", event);
            extra.put("trigger", triggerType);
            extra.put("success", success);
            extra.put("detail", truncate(detail));
            po.setExtraData(JSON.toJSONString(extra));
            processOperateLogRepository.insertSafe(po);
        } catch (Exception e) {
            log.error("[附加操作] 写操作日志失败: instId={}, event={}", instId, event, e);
        }
    }

    private static String firstNonBlank(Object... values) {
        for (Object value : values) {
            if (value != null && !value.toString().isBlank()) {
                return value.toString().strip();
            }
        }
        return "";
    }

    private static String truncate(String text) {
        return truncate(text, MAX_DETAIL_LENGTH);
    }

    private static String truncate(String text, int maxLength) {
        if (text == null || text.isBlank()) {
            return "";
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "…";
    }
}
