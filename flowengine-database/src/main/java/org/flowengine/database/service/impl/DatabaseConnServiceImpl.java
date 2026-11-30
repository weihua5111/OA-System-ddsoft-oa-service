package org.flowengine.database.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.database.domain.bo.ConnectionQueryBo;
import org.flowengine.database.domain.bo.TestConnectionBo;
import org.flowengine.database.domain.entity.DatabaseConnection;
import org.flowengine.database.domain.vo.DatabaseConnectionVo;
import org.flowengine.database.domain.vo.DatabaseInfoVo;
import org.flowengine.database.domain.vo.TestConnectionResultVo;
import org.flowengine.database.config.DynamicDataSourceRegistry;
import org.flowengine.database.mapper.DatabaseConnMapper;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.flowengine.database.service.IDatabaseConnService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.net.InetAddress;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据库连接服务实现
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DatabaseConnServiceImpl extends ServiceImpl<DatabaseConnMapper, DatabaseConnection>
        implements IDatabaseConnService {

    private final DatabasePasswordEncryptor passwordEncryptor;

    private final DynamicDataSourceRegistry dataSourceRegistry;

    /**
     * 测试新建连接会按请求给出的目标发起 JDBC 连接，默认只允许公网主机，
     * 避免该端点沦为内网探测入口。
     */
    @Value("${database.conn.allow-internal-host:false}")
    private boolean allowInternalHost;

    /** 不需要动态接库的部署可关闭测试端点；不影响已保存连接的测试与使用。 */
    @Value("${database.conn.test-enabled:true}")
    private boolean testEnabled;

    private static final Pattern JDBC_HOST = Pattern.compile(
            "^jdbc:[a-zA-Z0-9]+:(?:thin:@)?(?://)?([^/:;?]+)", Pattern.CASE_INSENSITIVE);

    // ==================== 查询操作 ====================

    @Override
    public List<DatabaseConnection> listConnections() {
        return lambdaQuery()
                .eq(DatabaseConnection::getDelFlag, 0)
                .orderByDesc(DatabaseConnection::getIsDefault)
                .orderByDesc(DatabaseConnection::getCreateTime)
                .list();
    }

    @Override
    public Map<String, Object> pageConnections(ConnectionQueryBo queryBo) {
        int pageNum = queryBo.getPageNum() != null ? queryBo.getPageNum() : 1;
        int pageSize = queryBo.getPageSize() != null ? queryBo.getPageSize() : 10;
        int offset = (pageNum - 1) * pageSize;

        String keyword = queryBo.getKeyword();
        String type = queryBo.getType();

        // 查询列表
        List<DatabaseConnectionVo> list = baseMapper.selectPage(keyword, type, offset, pageSize);
        
        // 查询总数
        long total = baseMapper.selectCount(keyword, type);

        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("pageNum", pageNum);
        result.put("pageSize", pageSize);
        
        return result;
    }

    @Override
    public DatabaseConnection getConnectionById(Long id) {
        return lambdaQuery()
                .eq(DatabaseConnection::getId, id)
                .eq(DatabaseConnection::getDelFlag, 0)
                .one();
    }

    @Override
    public DatabaseConnection getDefaultConnection() {
        return baseMapper.selectDefault();
    }

    @Override
    public List<DatabaseConnection> listEnabledConnections() {
        return baseMapper.selectEnabledList();
    }

    // ==================== CRUD操作 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveConnection(DatabaseConnection connection, String operator) {
        // 加密密码
        if (StrUtil.isNotBlank(connection.getPassword()) && !passwordEncryptor.isEncrypted(connection.getPassword())) {
            connection.setPassword(passwordEncryptor.encrypt(connection.getPassword()));
        }

        // 构建JDBC URL
        if (StrUtil.isBlank(connection.getJdbcUrl())) {
            buildJdbcUrl(connection);
        }

        // 设置默认值
        if (connection.getMaxPoolSize() == null) {
            connection.setMaxPoolSize(10);
        }
        if (connection.getConnectionTimeout() == null) {
            connection.setConnectionTimeout(30000);
        }
        if (connection.getQueryTimeout() == null) {
            connection.setQueryTimeout(30000);
        }
        if (connection.getStatus() == null) {
            connection.setStatus(1);
        }

        // 如果设置为默认，先清除其他默认
        if (Integer.valueOf(1).equals(connection.getIsDefault())) {
            baseMapper.clearAllDefaultStatus();
        }

        return save(connection);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateConnection(DatabaseConnection connection, String operator) {
        DatabaseConnection existing = getConnectionById(connection.getId());
        if (existing == null) {
            return false;
        }

        // 如果密码有变化且未加密，则加密
        if (StrUtil.isNotBlank(connection.getPassword()) &&
            !connection.getPassword().equals(existing.getPassword()) &&
            !passwordEncryptor.isEncrypted(connection.getPassword())) {
            connection.setPassword(passwordEncryptor.encrypt(connection.getPassword()));
        }

        // 更新JDBC URL
        if (StrUtil.isBlank(connection.getJdbcUrl())) {
            buildJdbcUrl(connection);
        }

        // 如果设置为默认，先清除其他默认
        if (Integer.valueOf(1).equals(connection.getIsDefault())) {
            baseMapper.clearAllDefaultStatus();
        }

        boolean updated = updateById(connection);
        // 连接信息变了（URL / 账号 / 密码），缓存里的旧连接池必须一并作废，
        // 否则下次查询仍走旧池 ⇒ 「改了连接信息不生效」。
        if (updated && connection.getId() != null) {
            evictDataSourceAfterCommit(List.of(connection.getId()));
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteConnection(Long id) {
        boolean removed = removeById(id);
        if (removed) {
            evictDataSourceAfterCommit(List.of(id));
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchDeleteConnections(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        List<Long> removedIds = new ArrayList<>();
        for (Long id : ids) {
            if (removeById(id)) {
                removedIds.add(id);
            }
        }
        // 只摘除真正删掉的那些：没删成功的连接还得继续用它的池。
        if (!removedIds.isEmpty()) {
            evictDataSourceAfterCommit(removedIds);
        }
        return removedIds.size();
    }

    /**
     * 事务提交后再摘除数据源缓存（FE5.4）。
     *
     * <p>为什么不在事务内直接关：{@link com.zaxxer.hikari.HikariDataSource#close()} 会真正断开到
     * 目标库的 TCP 连接，是阻塞 I/O —— 放在事务里会拉长事务持有连接的时长（《规范》§3.1）。
     * 更关键的是顺序：若在事务内关池、随后回滚，会出现「池已关、行还在」的错配窗口；
     * 虽然下次访问会按需重建（自愈），但提交后再关根本不会出现这个窗口。</p>
     *
     * <p>没有活跃事务时（补偿路径 / 单测）直接执行，保证语义一致。</p>
     *
     * @param connectionIds 已确认删除或变更的连接 ID
     */
    private void evictDataSourceAfterCommit(Collection<Long> connectionIds) {
        if (connectionIds == null || connectionIds.isEmpty()) {
            return;
        }
        List<Long> ids = List.copyOf(connectionIds);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            evictDataSource(ids);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                evictDataSource(ids);
            }
        });
    }

    private void evictDataSource(Collection<Long> connectionIds) {
        for (Long id : connectionIds) {
            if (id == null) {
                continue;
            }
            dataSourceRegistry.removeDataSource(DynamicDataSourceRegistry.keyOf(id));
        }
    }

    // ==================== 连接测试 ====================

    @Override
    public boolean testConnection(Long id) {
        DatabaseConnection connection = getConnectionById(id);
        if (connection == null) {
            return false;
        }
        return testConnection(connection);
    }

    @Override
    public boolean testConnection(DatabaseConnection connection) {
        String decryptedPassword = passwordEncryptor.decrypt(connection.getPassword());
        String jdbcUrl = StrUtil.isNotBlank(connection.getJdbcUrl())
                ? connection.getJdbcUrl()
                : buildJdbcUrlFromParams(connection);

        try (Connection conn = createDataSource(connection.getConnectionType(), jdbcUrl,
                connection.getUsername(), decryptedPassword).getConnection()) {
            return conn.isValid(5);
        } catch (SQLException e) {
            log.error("连接测试失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public TestConnectionResultVo testNewConnection(TestConnectionBo testBo) {
        long startTime = System.currentTimeMillis();

        if (!testEnabled) {
            return TestConnectionResultVo.failure("测试新建连接已被禁用", 0L);
        }

        try {
            String jdbcUrl = buildJdbcUrlFromTestBo(testBo);
            validateTestTarget(jdbcUrl);

            try (Connection conn = createDataSource(testBo.getType(), jdbcUrl,
                    testBo.getUsername(), testBo.getPassword()).getConnection()) {

                long responseTime = System.currentTimeMillis() - startTime;

                if (conn.isValid(5)) {
                    String version = conn.getMetaData().getDatabaseProductVersion();
                    return TestConnectionResultVo.success("连接成功", responseTime, version);
                } else {
                    return TestConnectionResultVo.failure("连接无效", responseTime);
                }
            }
        } catch (IllegalArgumentException e) {
            // 目标被拒绝时给出原因，但不回显连接串
            return TestConnectionResultVo.failure(e.getMessage(),
                    System.currentTimeMillis() - startTime);
        } catch (SQLException e) {
            long responseTime = System.currentTimeMillis() - startTime;
            // 异常消息可能带 host / user / 连接串片段，只入审计日志，不回显前端
            log.error("测试新建连接失败: {}", e.getMessage());
            return TestConnectionResultVo.failure("连接失败（细节已记录日志）", responseTime);
        }
    }

    /**
     * 拒绝匿名端点式的内网探测：只放行显式配置的公网目标。
     */
    private void validateTestTarget(String jdbcUrl) {
        Matcher matcher = JDBC_HOST.matcher(jdbcUrl == null ? "" : jdbcUrl.trim());
        if (!matcher.find()) {
            throw new IllegalArgumentException("连接地址格式不合法");
        }
        String host = matcher.group(1).trim();
        if (host.isEmpty() || host.contains(",")) {
            throw new IllegalArgumentException("连接地址格式不合法");
        }
        boolean internal = "localhost".equalsIgnoreCase(host);
        if (!internal) {
            try {
                InetAddress address = InetAddress.getByName(host);
                internal = address.isLoopbackAddress() || address.isSiteLocalAddress()
                        || address.isLinkLocalAddress() || address.isAnyLocalAddress();
            } catch (Exception e) {
                throw new IllegalArgumentException("无法解析连接目标主机");
            }
        }
        if (internal && !allowInternalHost) {
            throw new IllegalArgumentException("禁止测试环回、内网或链路本地目标；如需放行请配置 database.conn.allow-internal-host=true");
        }
    }

    // ==================== 状态管理 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setDefaultConnection(Long id) {
        DatabaseConnection connection = getConnectionById(id);
        if (connection == null) {
            return false;
        }
        // 先清除所有默认
        baseMapper.clearAllDefaultStatus();
        // 设置新的默认
        return baseMapper.updateDefaultStatus(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(Long id, Integer status) {
        return baseMapper.updateStatus(id, status) > 0;
    }

    // ==================== 数据库信息 ====================

    @Override
    public DatabaseInfoVo getDatabaseInfo(Long id) {
        DatabaseConnection connection = getConnectionById(id);
        if (connection == null) {
            return null;
        }

        DatabaseInfoVo vo = new DatabaseInfoVo();
        vo.setId(connection.getId())
          .setConnectionName(connection.getConnectionName())
          .setConnectionType(connection.getConnectionType())
          .setHost(connection.getHost())
          .setPort(connection.getPort())
          .setDatabaseName(connection.getDatabaseName())
          .setSchema(connection.getSchema())
          .setUsername(connection.getUsername())
          .setJdbcUrl(connection.getJdbcUrl())
          .setMaxPoolSize(connection.getMaxPoolSize())
          .setStatus(connection.getStatus())
          .setDescription(connection.getDescription())
          .setCreateTime(connection.getCreateTime())
          .setUpdateTime(connection.getUpdateTime());

        // 测试连接并获取数据库版本
        try {
            String decryptedPassword = passwordEncryptor.decrypt(connection.getPassword());
            String jdbcUrl = StrUtil.isNotBlank(connection.getJdbcUrl())
                    ? connection.getJdbcUrl()
                    : buildJdbcUrlFromParams(connection);

            try (Connection conn = createDataSource(connection.getConnectionType(), jdbcUrl,
                    connection.getUsername(), decryptedPassword).getConnection()) {
                DatabaseMetaData metaData = conn.getMetaData();
                vo.setTestResult(true)
                  .setDatabaseVersion(metaData.getDatabaseProductVersion());
            }
        } catch (SQLException e) {
            vo.setTestResult(false);
            log.error("获取数据库信息失败: {}", e.getMessage());
        }

        return vo;
    }

    // ==================== 私有方法 ====================

    /**
     * 构建JDBC URL
     */
    private void buildJdbcUrl(DatabaseConnection connection) {
        DatabaseConnection.ConnectionType type =
                DatabaseConnection.ConnectionType.getByCode(connection.getConnectionType());

        if (type != null) {
            String url = DatabaseConnection.buildJdbcUrl(
                    type,
                    connection.getHost(),
                    connection.getPort(),
                    connection.getDatabaseName(),
                    connection.getSchema()
            );
            connection.setJdbcUrl(url);
        }
    }

    /**
     * 根据参数构建JDBC URL
     */
    private String buildJdbcUrlFromParams(DatabaseConnection connection) {
        DatabaseConnection.ConnectionType type =
                DatabaseConnection.ConnectionType.getByCode(connection.getConnectionType());

        if (type != null) {
            return DatabaseConnection.buildJdbcUrl(
                    type,
                    connection.getHost(),
                    connection.getPort(),
                    connection.getDatabaseName(),
                    connection.getSchema()
            );
        }
        return connection.getJdbcUrl();
    }

    /**
     * 根据测试BO构建JDBC URL
     */
    private String buildJdbcUrlFromTestBo(TestConnectionBo testBo) {
        if (StrUtil.isNotBlank(testBo.getUrl())) {
            return testBo.getUrl();
        }
        
        String type = testBo.getType();
        int port = testBo.getPort() != null ? testBo.getPort() : getDefaultPort(type);
        String database = testBo.getDatabase();
        
        if (type == null) {
            type = "mysql";
        }
        
        return switch (type.toLowerCase()) {
            case "mysql", "mariadb" -> String.format(
                    "jdbc:mysql://%s:%d/%s?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai",
                    testBo.getHost(), port, database);
            case "postgresql" -> String.format(
                    "jdbc:postgresql://%s:%d/%s",
                    testBo.getHost(), port, database);
            case "oracle" -> String.format(
                    "jdbc:oracle:thin:@%s:%d:%s",
                    testBo.getHost(), port, database);
            case "sqlserver" -> String.format(
                    "jdbc:sqlserver://%s:%d;DatabaseName=%s",
                    testBo.getHost(), port, database);
            default -> String.format(
                    "jdbc:mysql://%s:%d/%s",
                    testBo.getHost(), port, database);
        };
    }

    /**
     * 获取默认端口
     */
    private int getDefaultPort(String type) {
        if (type == null) return 3306;
        return switch (type.toLowerCase()) {
            case "mysql", "mariadb" -> 3306;
            case "postgresql" -> 5432;
            case "oracle" -> 1521;
            case "sqlserver" -> 1433;
            default -> 3306;
        };
    }

    /**
     * 创建临时数据源（用于测试连接）
     */
    private DataSource createDataSource(String type, String jdbcUrl, String username, String password) {
        return new com.zaxxer.hikari.HikariDataSource(new com.zaxxer.hikari.HikariConfig() {{
            setJdbcUrl(jdbcUrl);
            setUsername(username);
            setPassword(password);
            setDriverClassName(getDriverClass(type));
            setConnectionTimeout(5000);
            setValidationTimeout(3000);
            setMaximumPoolSize(1);
            setMinimumIdle(0);
        }});
    }

    /**
     * 获取驱动类名
     */
    private String getDriverClass(String type) {
        if (type == null) {
            return "org.postgresql.Driver";
        }
        return switch (type.toLowerCase()) {
            case "mysql", "mariadb" -> "com.mysql.cj.jdbc.Driver";
            case "postgresql" -> "org.postgresql.Driver";
            case "oracle" -> "oracle.jdbc.OracleDriver";
            case "sqlserver" -> "com.microsoft.sqlserver.jdbc.SQLServerDriver";
            default -> "org.postgresql.Driver";
        };
    }
}
