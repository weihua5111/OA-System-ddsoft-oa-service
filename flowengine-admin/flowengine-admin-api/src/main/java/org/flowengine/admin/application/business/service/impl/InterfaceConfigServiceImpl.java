package org.flowengine.admin.application.business.service.impl;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariDataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.InterfaceConfigService;
import org.flowengine.admin.domain.model.business.entity.InterfaceConfig;
import org.flowengine.admin.infrastructure.business.mapper.InterfaceConfigMapper;
import org.flowengine.common.core.utils.HttpBodyUtils;
import org.flowengine.common.core.utils.SsrfGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.Duration;
import java.util.List;

/**
 * 接口/SQL配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InterfaceConfigServiceImpl implements InterfaceConfigService {
    private final InterfaceConfigMapper interfaceConfigMapper;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    private static final int DEFAULT_TIMEOUT_SECONDS = 30;

    /**
     * 出站响应体的读取上限。
     *
     * <p>20261018-chenweihua：这里只需要截前 100 字符做回显，
     * 用 {@code BodyHandlers.ofString()} 会先把整个响应体读进堆，
     * 管理员把地址指向一个返回超大 body 的站点即可打满堆。</p>
     */
    private static final int MAX_RESPONSE_PREVIEW_BYTES = 8192;

    @Override
    public List<InterfaceConfig> list() {
        return interfaceConfigMapper.selectList(null);
    }

    @Override
    public List<InterfaceConfig> listByConfigType(String configType) {
        return interfaceConfigMapper.selectByConfigType(configType);
    }

    @Override
    public List<InterfaceConfig> listEnabled() {
        return interfaceConfigMapper.selectEnabled();
    }

    @Override
    public InterfaceConfig getById(Long id) {
        return interfaceConfigMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(InterfaceConfig entity) {
        if (entity.getId() != null) {
            log.info("更新接口配置, id={}, configType={}", entity.getId(), entity.getConfigType());
            return interfaceConfigMapper.updateById(entity) > 0;
        } else {
            log.info("新增接口配置, configType={}, name={}", entity.getConfigType(), entity.getConfigName());
            return interfaceConfigMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        log.info("删除接口配置, id={}", id);
        return interfaceConfigMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        InterfaceConfig entity = interfaceConfigMapper.selectById(id);
        if (entity == null) return false;
        entity.setIsEnabled(InterfaceConfig.ENABLED);
        log.info("启用接口配置, id={}", id);
        return interfaceConfigMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        InterfaceConfig entity = interfaceConfigMapper.selectById(id);
        if (entity == null) return false;
        entity.setIsEnabled(InterfaceConfig.DISABLED);
        log.info("禁用接口配置, id={}", id);
        return interfaceConfigMapper.updateById(entity) > 0;
    }

    @Override
    public boolean testConnection(Long id) {
        InterfaceConfig entity = interfaceConfigMapper.selectById(id);
        if (entity == null) {
            log.warn("测试接口配置失败: 配置不存在, id={}", id);
            return false;
        }

        log.info("开始测试接口配置, id={}, configType={}", id, entity.getConfigType());

        String result;
        long startTime = System.currentTimeMillis();

        try {
            result = switch (entity.getConfigType().toLowerCase()) {
                case InterfaceConfig.CONFIG_TYPE_API -> testApiConnection(entity);
                case InterfaceConfig.CONFIG_TYPE_SQL -> testSqlConnection(entity);
                case InterfaceConfig.CONFIG_TYPE_HTTP -> testHttpConnection(entity);
                default -> "不支持的配置类型: " + entity.getConfigType();
            };
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - startTime;
            result = "测试失败: " + e.getMessage();
            log.error("接口配置测试异常, id={}, elapsed={}ms", id, elapsed, e);
        }

        long elapsed = System.currentTimeMillis() - startTime;
        log.info("接口配置测试完成, id={}, elapsed={}ms, result={}", id, elapsed, result);

        return interfaceConfigMapper.updateTestResult(id, result) > 0;
    }

    /**
     * 测试API接口连接
     */
    private String testApiConnection(InterfaceConfig entity) throws Exception {
        String url = entity.getApiUrl();
        if (StrUtil.isBlank(url)) {
            return "API地址不能为空";
        }
        // 20261018-chenweihua：apiUrl 由管理员在界面填写、服务端照着发请求，
        // 不校验就等于把内网探测与云元数据读取的口子直接交给配置界面。
        SsrfGuard.assertUrlAllowed(url);

        String method = StrUtil.blankToDefault(entity.getApiMethod(), "GET").toUpperCase();
        int timeout = entity.getHttpTimeout() != null ? entity.getHttpTimeout() : DEFAULT_TIMEOUT_SECONDS;

        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(timeout));

        applyAuth(entity, requestBuilder);

        if (StrUtil.isNotBlank(entity.getApiHeaders())) {
            applyHeaders(requestBuilder, entity.getApiHeaders());
        }

        String testParams = entity.getTestParams();
        if (StrUtil.isNotBlank(testParams)) {
            if ("GET".equals(method)) {
                String queryString = buildQueryString(testParams);
                if (StrUtil.isNotBlank(queryString)) {
                    requestBuilder.uri(URI.create(url + (url.contains("?") ? "&" : "?") + queryString));
                }
            } else if (StrUtil.isNotBlank(entity.getApiBody())) {
                requestBuilder.header("Content-Type", "application/json");
                requestBuilder.method(method, HttpRequest.BodyPublishers.ofString(entity.getApiBody()));
            }
        } else if (StrUtil.isNotBlank(entity.getApiBody()) && !"GET".equals(method)) {
            requestBuilder.header("Content-Type", "application/json");
            requestBuilder.method(method, HttpRequest.BodyPublishers.ofString(entity.getApiBody()));
        } else {
            requestBuilder.method(method, HttpRequest.BodyPublishers.noBody());
        }

        HttpResponse<InputStream> response = httpClient.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofInputStream());
        String preview = HttpBodyUtils.readLimited(response.body(), MAX_RESPONSE_PREVIEW_BYTES, StandardCharsets.UTF_8);

        if (response.statusCode() >= 200 && response.statusCode() < 300) {
            return String.format("API调用成功 [%d] - %s", response.statusCode(), truncate(preview, 100));
        } else {
            return String.format("API调用失败 [%d] - %s", response.statusCode(), truncate(preview, 100));
        }
    }

    /**
     * 测试SQL连接
     */
    private String testSqlConnection(InterfaceConfig entity) {
        String dbConnection = entity.getDbConnection();
        if (StrUtil.isBlank(dbConnection)) {
            return "数据库连接标识不能为空";
        }

        DataSource dataSource = getDataSourceByConnectionName(dbConnection);
        if (dataSource == null) {
            return "数据库连接不存在: " + dbConnection;
        }

        String sql = StrUtil.isNotBlank(entity.getSqlContent()) ? entity.getSqlContent() : "SELECT 1";
        int timeout = entity.getSqlTimeout() != null ? entity.getSqlTimeout() : DEFAULT_TIMEOUT_SECONDS;

        try (Connection conn = dataSource.getConnection();
             java.sql.Statement stmt = conn.createStatement()) {

            stmt.setQueryTimeout(timeout);

            if (sql.trim().toUpperCase().startsWith("SELECT")) {
                try (java.sql.ResultSet rs = stmt.executeQuery(sql)) {
                    int rowCount = 0;
                    while (rs.next() && rowCount < 5) {
                        rowCount++;
                    }
                    return String.format("SQL查询成功, 返回约 %d 行数据", rowCount);
                }
            } else {
                int affected = stmt.executeUpdate(sql);
                return String.format("SQL执行成功, 影响行数: %d", affected);
            }
        } catch (Exception e) {
            return "SQL执行失败: " + e.getMessage();
        }
    }

    /**
     * 测试HTTP连接
     */
    private String testHttpConnection(InterfaceConfig entity) throws Exception {
        String url = entity.getHttpUrl();
        if (StrUtil.isBlank(url)) {
            return "HTTP地址不能为空";
        }
        // 20261018-chenweihua：同 testApiConnection，地址来自配置而非代码，必须过统一守卫
        SsrfGuard.assertUrlAllowed(url);

        String method = StrUtil.blankToDefault(entity.getHttpMethod(), "GET").toUpperCase();
        int timeout = entity.getHttpTimeout() != null ? entity.getHttpTimeout() : DEFAULT_TIMEOUT_SECONDS;

        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(timeout));

        applyAuth(entity, requestBuilder);

        if (StrUtil.isNotBlank(entity.getHttpHeaders())) {
            applyHeaders(requestBuilder, entity.getHttpHeaders());
        }

        if (StrUtil.isNotBlank(entity.getHttpBody()) && !"GET".equals(method) && !"HEAD".equals(method)) {
            requestBuilder.header("Content-Type", "application/json");
            requestBuilder.method(method, HttpRequest.BodyPublishers.ofString(entity.getHttpBody()));
        } else {
            requestBuilder.method(method, HttpRequest.BodyPublishers.noBody());
        }

        HttpResponse<InputStream> response = httpClient.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofInputStream());
        String preview = HttpBodyUtils.readLimited(response.body(), MAX_RESPONSE_PREVIEW_BYTES, StandardCharsets.UTF_8);

        if (response.statusCode() >= 200 && response.statusCode() < 300) {
            return String.format("HTTP请求成功 [%d] - %s", response.statusCode(), truncate(preview, 100));
        } else {
            return String.format("HTTP请求失败 [%d] - %s", response.statusCode(), truncate(preview, 100));
        }
    }

    /**
     * 根据连接名称获取数据源
     */
    private DataSource getDataSourceByConnectionName(String connectionName) {
        String jdbcUrl = getJdbcUrlFromConnectionName(connectionName);
        if (jdbcUrl == null) {
            return null;
        }

        String username = getUsernameFromConnectionName(connectionName);
        String password = getPasswordFromConnectionName(connectionName);
        String driverClassName = getDriverClassNameFromJdbcUrl(jdbcUrl);

        return createSimpleDataSource(connectionName, jdbcUrl, username, password, driverClassName);
    }

    /**
     * 根据连接名称获取JDBC URL（子类可覆盖此方法）
     */
    protected String getJdbcUrlFromConnectionName(String connectionName) {
        return null;
    }

    /**
     * 根据连接名称获取用户名（子类可覆盖此方法）
     */
    protected String getUsernameFromConnectionName(String connectionName) {
        return null;
    }

    /**
     * 根据连接名称获取密码（子类可覆盖此方法）
     */
    protected String getPasswordFromConnectionName(String connectionName) {
        return null;
    }

    /**
     * 根据JDBC URL推断驱动类名
     */
    private String getDriverClassNameFromJdbcUrl(String jdbcUrl) {
        if (jdbcUrl == null) return null;
        if (jdbcUrl.contains("postgresql") || jdbcUrl.contains("postgres")) {
            return "org.postgresql.Driver";
        } else if (jdbcUrl.contains("mysql")) {
            return "com.mysql.cj.jdbc.Driver";
        } else if (jdbcUrl.contains("oracle")) {
            return "oracle.jdbc.OracleDriver";
        } else if (jdbcUrl.contains("sqlserver") || jdbcUrl.contains("jtds")) {
            return "com.microsoft.sqlserver.jdbc.SQLServerDriver";
        } else if (jdbcUrl.contains("h2")) {
            return "org.h2.Driver";
        }
        return null;
    }

    /**
     * 创建简单的HikariCP数据源
     */
    private DataSource createSimpleDataSource(String key, String jdbcUrl, String username, String password, String driverClassName) {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(jdbcUrl);
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        if (StrUtil.isNotBlank(driverClassName)) {
            dataSource.setDriverClassName(driverClassName);
        }
        dataSource.setMaximumPoolSize(1);
        dataSource.setMinimumIdle(0);
        dataSource.setConnectionTimeout(5000);
        dataSource.setIdleTimeout(600000);
        dataSource.setMaxLifetime(1800000);
        dataSource.setConnectionTestQuery("SELECT 1");
        return dataSource;
    }

    /**
     * 应用认证信息到请求
     */
    private void applyAuth(InterfaceConfig entity, HttpRequest.Builder requestBuilder) {
        if (entity.getAuthType() == null || InterfaceConfig.AUTH_TYPE_NONE.equals(entity.getAuthType())) {
            return;
        }

        switch (entity.getAuthType().toLowerCase()) {
            case InterfaceConfig.AUTH_TYPE_BASIC -> {
                if (StrUtil.isNotBlank(entity.getAuthUsername())) {
                    String auth = entity.getAuthUsername() + ":" +
                            (entity.getAuthPassword() != null ? entity.getAuthPassword() : "");
                    String encoded = java.util.Base64.getEncoder().encodeToString(auth.getBytes());
                    requestBuilder.header("Authorization", "Basic " + encoded);
                }
            }
            case InterfaceConfig.AUTH_TYPE_BEARER -> {
                if (StrUtil.isNotBlank(entity.getAuthToken())) {
                    requestBuilder.header("Authorization", "Bearer " + entity.getAuthToken());
                }
            }
            case InterfaceConfig.AUTH_TYPE_API_KEY -> {
                if (StrUtil.isNotBlank(entity.getAuthApiKey())) {
                    String headerName = StrUtil.blankToDefault(entity.getAuthUsername(), "X-API-Key");
                    requestBuilder.header(headerName, entity.getAuthApiKey());
                }
            }
        }
    }

    /**
     * 应用请求头
     */
    private void applyHeaders(HttpRequest.Builder requestBuilder, String headersJson) {
        try {
            JsonNode headersNode = objectMapper.readTree(headersJson);
            if (headersNode.isObject()) {
                headersNode.fields().forEachRemaining(entry ->
                        requestBuilder.header(entry.getKey(), entry.getValue().asText()));
            }
        } catch (Exception e) {
            log.warn("解析请求头失败: {}", e.getMessage());
        }
    }

    /**
     * 构建查询参数字符串
     */
    private String buildQueryString(String paramsJson) {
        try {
            JsonNode paramsNode = objectMapper.readTree(paramsJson);
            if (paramsNode.isObject()) {
                StringBuilder sb = new StringBuilder();
                paramsNode.fields().forEachRemaining(entry -> {
                    if (sb.length() > 0) sb.append("&");
                    sb.append(entry.getKey()).append("=").append(entry.getValue().asText());
                });
                return sb.toString();
            }
        } catch (Exception e) {
            log.warn("解析查询参数失败: {}", e.getMessage());
        }
        return paramsJson;
    }

    /**
     * 截断字符串
     */
    private String truncate(String str, int maxLength) {
        if (str == null) return "";
        return str.length() <= maxLength ? str : str.substring(0, maxLength) + "...";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean incrementUsage(Long id) {
        return interfaceConfigMapper.incrementUsageCount(id) > 0;
    }
}
