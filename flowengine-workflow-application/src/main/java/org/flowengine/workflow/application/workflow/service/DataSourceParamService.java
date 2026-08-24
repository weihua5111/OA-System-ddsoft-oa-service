package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.DataSourceParamTestRequest;
import org.flowengine.workflow.application.workflow.dto.DataSourceParamTestResult;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.TimeUnit;

/**
 * 数据源参数服务
 * 提供数据源连接测试功能
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class DataSourceParamService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DataSourceParamService.class);

    private static final int CONNECTION_TIMEOUT_SECONDS = 10;

    /**
     * 测试数据源连接
     *
     * @param request 数据源参数请求
     * @return 测试结果
     */
    public DataSourceParamTestResult testConnection(DataSourceParamTestRequest request) {
        log.info("测试数据源连接: procId={}, dbType={}, host={}, port={}, database={}",
                request.getProcId(), request.getDbType(), request.getHost(), request.getPort(), request.getDatabaseName());

        long startTime = System.currentTimeMillis();

        try {
            // 构建 JDBC URL
            String jdbcUrl = buildJdbcUrl(request);
            String driverClass = getDriverClass(request.getDbType());

            // 加载驱动
            Class.forName(driverClass);

            // 设置连接属性
            java.util.Properties props = new java.util.Properties();
            props.setProperty("user", request.getUsername());
            props.setProperty("password", request.getPassword());
            props.setProperty("loginTimeout", String.valueOf(CONNECTION_TIMEOUT_SECONDS));
            props.setProperty("connectTimeout", String.valueOf(CONNECTION_TIMEOUT_SECONDS * 1000));

            // 测试连接
            try (Connection conn = DriverManager.getConnection(jdbcUrl, props)) {
                DatabaseMetaData metaData = conn.getMetaData();
                String databaseVersion = metaData.getDatabaseProductName() + " " + metaData.getDatabaseMajorVersion()
                        + "." + metaData.getDatabaseMinorVersion();

                long elapsedMs = System.currentTimeMillis() - startTime;
                log.info("数据源连接测试成功: procId={}, elapsedMs={}, version={}",
                        request.getProcId(), elapsedMs, databaseVersion);

                return DataSourceParamTestResult.success(elapsedMs, databaseVersion);
            }

        } catch (ClassNotFoundException e) {
            long elapsedMs = System.currentTimeMillis() - startTime;
            String errorMessage = "数据库驱动未找到: " + request.getDbType();
            log.error("数据源连接测试失败: procId={}, error={}", request.getProcId(), errorMessage, e);
            return DataSourceParamTestResult.failure(elapsedMs, errorMessage);

        } catch (SQLException e) {
            long elapsedMs = System.currentTimeMillis() - startTime;
            String errorMessage = "数据库连接失败: " + e.getMessage();
            log.error("数据源连接测试失败: procId={}, error={}", request.getProcId(), errorMessage, e);
            return DataSourceParamTestResult.failure(elapsedMs, errorMessage);

        } catch (Exception e) {
            long elapsedMs = System.currentTimeMillis() - startTime;
            String errorMessage = "数据源测试异常: " + e.getMessage();
            log.error("数据源连接测试异常: procId={}, error={}", request.getProcId(), errorMessage, e);
            return DataSourceParamTestResult.failure(elapsedMs, errorMessage);
        }
    }

    /**
     * 构建 JDBC URL
     */
    private String buildJdbcUrl(DataSourceParamTestRequest request) {
        return switch (request.getDbType().toLowerCase()) {
            case "mysql" -> String.format(
                    "jdbc:mysql://%s:%d/%s?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false",
                    request.getHost(), request.getPort(), request.getDatabaseName());
            case "postgresql", "postgres" -> String.format(
                    "jdbc:postgresql://%s:%d/%s",
                    request.getHost(), request.getPort(), request.getDatabaseName());
            case "oracle" -> String.format(
                    "jdbc:oracle:thin:@%s:%d:%s",
                    request.getHost(), request.getPort(), request.getDatabaseName());
            case "sqlserver", "mssql" -> String.format(
                    "jdbc:sqlserver://%s:%d;databaseName=%s;encrypt=false;trustServerCertificate=true",
                    request.getHost(), request.getPort(), request.getDatabaseName());
            default -> throw new WorkflowBusinessException("不支持的数据库类型: " + request.getDbType());
        };
    }

    /**
     * 获取数据库驱动类
     */
    private String getDriverClass(String dbType) {
        return switch (dbType.toLowerCase()) {
            case "mysql" -> "com.mysql.cj.jdbc.Driver";
            case "postgresql", "postgres" -> "org.postgresql.Driver";
            case "oracle" -> "oracle.jdbc.OracleDriver";
            case "sqlserver", "mssql" -> "com.microsoft.sqlserver.jdbc.SQLServerDriver";
            default -> throw new WorkflowBusinessException("不支持的数据库类型: " + dbType);
        };
    }
}
