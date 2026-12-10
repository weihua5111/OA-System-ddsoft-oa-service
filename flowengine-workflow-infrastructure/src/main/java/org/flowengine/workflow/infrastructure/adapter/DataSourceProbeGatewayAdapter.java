package org.flowengine.workflow.infrastructure.adapter;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.gateway.DataSourceProbeGateway;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * {@link DataSourceProbeGateway} 的 infrastructure 实现。
 *
 * <p><b>搬迁来源</b>：{@code DataSourceParamService#testConnection / buildJdbcUrl / getDriverClass}
 * （。原实现直接在 application 层用 {@code DriverManager} 建连，
 * 属架构审计 P1-5 点名的「应用层持有 JDBC 连接细节」违规，本轮整体下移。
 *
 * <p><b>为什么必须用 DriverManager 而不是注入 DataSource</b>：本功能的语义是
 * 「用用户刚填的这套参数去连一次」，不能复用应用主数据源，否则按钮就失去意义了。
 * 这里保留直连，只是把位置放对。
 *
 * <p><b>安全性</b>：{@code dbType} 只用于在<b>白名单 switch</b> 里选 URL 模板与驱动类，
 * 不参与字符串拼接，因此不支持的类型会被显式拒绝而非拼出一个奇怪 URL；
 * host / databaseName 直接拼进 URL —— 这与 JDBC URL 本身的语法约束相同，
 * 属于该功能的固有形态，且本功能仅开给流程设计者（受权限管控）。
 *
 */
@Slf4j
@Component
public class DataSourceProbeGatewayAdapter implements DataSourceProbeGateway {

    private static final int CONNECTION_TIMEOUT_SECONDS = 10;

    /** 结果 map 的键名，与端口 javadoc 约定一致 */
    private static final String KEY_SUCCESS = "success";
    private static final String KEY_ELAPSED_MS = "elapsedMs";
    private static final String KEY_VERSION = "databaseVersion";
    private static final String KEY_ERROR = "errorMessage";

    @Override
    public Map<String, Object> probe(String dbType, String host, int port, String databaseName,
                                     String username, String password) {
        long startTime = System.currentTimeMillis();
        try {
            // 先解析模板：不支持的类型会在这里抛出业务异常
            String jdbcUrl = buildJdbcUrl(dbType, host, port, databaseName);
            String driverClass = getDriverClass(dbType);
            Class.forName(driverClass);

            Properties props = new Properties();
            props.setProperty("user", username == null ? "" : username);
            props.setProperty("password", password == null ? "" : password);
            props.setProperty("loginTimeout", String.valueOf(CONNECTION_TIMEOUT_SECONDS));
            props.setProperty("connectTimeout", String.valueOf(CONNECTION_TIMEOUT_SECONDS * 1000));

            try (Connection conn = DriverManager.getConnection(jdbcUrl, props)) {
                DatabaseMetaData metaData = conn.getMetaData();
                String databaseVersion = metaData.getDatabaseProductName() + " " + metaData.getDatabaseMajorVersion()
                        + "." + metaData.getDatabaseMinorVersion();
                return result(true, System.currentTimeMillis() - startTime, databaseVersion, null);
            }
        } catch (WorkflowBusinessException e) {
            // 契约失败原先不被本 catch 命中，落到末尾的 catch (Exception) 兜底，
            // 类型合并后必须显式回到那个口径，否则提示文案会从「数据源测试异常」变成裸 message。
            if (e.isContractFailure()) {
                return result(false, System.currentTimeMillis() - startTime, null,
                        "数据源测试异常: " + e.getMessage());
            }
            // 不支持的类型：原实现由调用方在 catch(Exception) 里统一转成失败结果，此处保持一致
            return result(false, System.currentTimeMillis() - startTime, null, e.getMessage());
        } catch (ClassNotFoundException e) {
            return result(false, System.currentTimeMillis() - startTime, null,
                    "数据库驱动未找到: " + dbType);
        } catch (SQLException e) {
            return result(false, System.currentTimeMillis() - startTime, null,
                    "数据库连接失败: " + e.getMessage());
        } catch (Exception e) {
            return result(false, System.currentTimeMillis() - startTime, null,
                    "数据源测试异常: " + e.getMessage());
        }
    }

    /**
     * 组装探测结果。
     */
    private static Map<String, Object> result(boolean success, long elapsedMs, String version, String error) {
        Map<String, Object> map = new HashMap<>(6);
        map.put(KEY_SUCCESS, success);
        map.put(KEY_ELAPSED_MS, elapsedMs);
        if (version != null) {
            map.put(KEY_VERSION, version);
        }
        if (error != null) {
            map.put(KEY_ERROR, error);
        }
        return map;
    }

    /**
     * 构建 JDBC URL。仅支持白名单内的数据库类型。
     */
    private String buildJdbcUrl(String dbType, String host, int port, String databaseName) {
        String type = normalizeDbType(dbType);
        return switch (type) {
            case "mysql" -> String.format(
                    "jdbc:mysql://%s:%d/%s?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false",
                    host, port, databaseName);
            case "postgresql" -> String.format(
                    "jdbc:postgresql://%s:%d/%s",
                    host, port, databaseName);
            case "oracle" -> String.format(
                    "jdbc:oracle:thin:@%s:%d:%s",
                    host, port, databaseName);
            case "sqlserver" -> String.format(
                    "jdbc:sqlserver://%s:%d;databaseName=%s;encrypt=false;trustServerCertificate=true",
                    host, port, databaseName);
            default -> throw new WorkflowBusinessException("不支持的数据库类型: " + dbType);
        };
    }

    /**
     * 获取数据库驱动类名。仅支持白名单内的数据库类型。
     */
    private String getDriverClass(String dbType) {
        String type = normalizeDbType(dbType);
        return switch (type) {
            case "mysql" -> "com.mysql.cj.jdbc.Driver";
            case "postgresql" -> "org.postgresql.Driver";
            case "oracle" -> "oracle.jdbc.OracleDriver";
            case "sqlserver" -> "com.microsoft.sqlserver.jdbc.SQLServerDriver";
            default -> throw new WorkflowBusinessException("不支持的数据库类型: " + dbType);
        };
    }

    /**
     * 归一化数据库类型别名，与原实现的 {@code toLowerCase()} + 双别名 switch 等价。
     */
    private static String normalizeDbType(String dbType) {
        if (dbType == null) {
            return "";
        }
        return switch (dbType.toLowerCase()) {
            case "postgres", "postgresql" -> "postgresql";
            case "mssql", "sqlserver" -> "sqlserver";
            default -> dbType.toLowerCase();
        };
    }
}
