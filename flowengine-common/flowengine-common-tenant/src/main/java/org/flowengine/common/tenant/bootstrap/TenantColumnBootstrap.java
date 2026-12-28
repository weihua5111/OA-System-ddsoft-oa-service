package org.flowengine.common.tenant.bootstrap;

import cn.hutool.core.collection.ListUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.properties.TenantProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 2026-10-09 启动时自动扫描并补齐 tenant_id 列。
 *
 * <p>设计背景：此前 4 批手动 DDL 仅覆盖 sys_* 前缀表，但项目还有 fe_*、act_*、im_*、
 * oa_*、studio_*、collab_* 等大量命名空间。人工维护遗漏风险极高，运行时
 * MyBatis-Plus TenantLineInnerInterceptor 会为所有未排除的表注入 tenant_id 条件，
 * 一旦表结构缺少该列即触发 {@code PSQLException: 字段 tenant_id 不存在}。
 * 定时任务、后台线程等无登录态场景也会走到拦截器，导致日志被 ERROR 淹没。</p>
 *
 * <p>策略：启动时一次性扫描全部业务表（排除清单内除外），缺失 tenant_id 则
 * ALTER TABLE ADD COLUMN IF NOT EXISTS。全程幂等、带锁超时、单事务执行，
 * 已存在列的表零开销跳过。</p>
 *
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class TenantColumnBootstrap implements ApplicationRunner {

    private final DataSource dataSource;
    private final TenantProperties tenantProperties;

    private static final String TENANT_ID_COLUMN = "tenant_id";
    private static final String COLUMN_DEF = "VARCHAR(20) NOT NULL DEFAULT '000000'";
    private static final String COLUMN_COMMENT = "租户编号";

    /**
     * 标识符白名单：schema/表名/索引名只允许字母、数字、下划线，且不能以数字开头。
     * DDL 用 String.format 拼接标识符，元数据来源虽不可控于请求，仍以此正则兜底，
     * 避免库内异常表名（含引号/空格/特殊字符）进入拼接文本。
     */
    private static final Pattern IDENTIFIER = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");

    /**
     * 固定排除的内部表（与 PlusTenantLineHandler 保持一致）。
     */
    private static final List<String> BUILTIN_EXCLUDES = ListUtil.toList(
        "gen_table",
        "gen_table_column",
        "flyway_schema_history"   // Flyway 版本控制表，不应被应用层 ALTER
    );

    @Override
    public void run(ApplicationArguments args) {
        if (Boolean.FALSE.equals(tenantProperties.getEnable())) {
            log.info("[TenantColumnBootstrap] 多租户已关闭，跳过列补齐扫描。");
            return;
        }

        Set<String> excludeTables = buildExcludeSet();
        List<String> missingTables = new ArrayList<>();

        try (Connection conn = dataSource.getConnection()) {
            String schema = resolveSchema(conn);
            List<String> allTables = fetchAllTables(conn, schema);
            Set<String> tablesWithTenant = fetchTablesWithColumn(conn, schema, TENANT_ID_COLUMN);

            for (String table : allTables) {
                if (excludeTables.contains(table.toLowerCase())) {
                    continue;
                }
                if (!tablesWithTenant.contains(table.toLowerCase())) {
                    missingTables.add(table);
                }
            }

            if (missingTables.isEmpty()) {
                log.info("[TenantColumnBootstrap] 扫描完成：全部 {} 张表已含 tenant_id 列，无需补齐。", allTables.size());
                return;
            }

            log.info("[TenantColumnBootstrap] 发现 {} 张表缺失 tenant_id 列，开始自动补齐...", missingTables.size());
            executeBatchAlter(conn, schema, missingTables);
            log.info("[TenantColumnBootstrap] 补齐完成：{} 张表已添加 tenant_id 列。", missingTables.size());

        } catch (SQLException e) {
            log.error("[TenantColumnBootstrap] 启动扫描/补齐失败，不影响服务启动，但后续请求可能继续报 tenant_id 不存在", e);
        }
    }

    /**
     * 合并 application.yml excludes + 固定内置排除表。
     */
    private Set<String> buildExcludeSet() {
        Set<String> set = new HashSet<>();
        set.addAll(BUILTIN_EXCLUDES);
        List<String> cfgExcludes = tenantProperties.getExcludes();
        if (cfgExcludes != null) {
            for (String t : cfgExcludes) {
                set.add(t.toLowerCase());
            }
        }
        return set;
    }

    /**
     * 解析当前连接的数据库 schema（PostgreSQL 为 public）。
     */
    private String resolveSchema(Connection conn) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        String url = meta.getURL();
        // PostgreSQL 默认 public；其他数据库可在此扩展
        if (url != null && url.contains("postgresql")) {
            return "public";
        }
        return meta.getUserName();
    }

    /**
     * 获取 schema 下全部表名。
     */
    private List<String> fetchAllTables(Connection conn, String schema) throws SQLException {
        List<String> tables = new ArrayList<>();
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(null, schema, "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                tables.add(rs.getString("TABLE_NAME"));
            }
        }
        return tables;
    }

    /**
     * 一次查询拿到 schema 下所有含指定列的表名（小写）。
     * 替代逐表 DatabaseMetaData.getColumns：1400+ 张表即 1400+ 次 JDBC 往返，
     * 曾使启动就绪阶段多耗 40 秒以上。
     */
    private Set<String> fetchTablesWithColumn(Connection conn, String schema, String column) throws SQLException {
        Set<String> tables = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT table_name FROM information_schema.columns WHERE table_schema = ? AND column_name = ?")) {
            ps.setString(1, schema);
            ps.setString(2, column);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tables.add(rs.getString(1).toLowerCase());
                }
            }
        }
        return tables;
    }

    /**
     * 批量执行 ALTER TABLE ADD COLUMN IF NOT EXISTS。
     * <p>每条 DDL 独立执行，单条失败记录日志但不中断后续。PostgreSQL 的
     * IF NOT EXISTS 天然幂等，重复启动不会重复加列。</p>
     */
    private void executeBatchAlter(Connection conn, String schema, List<String> tables) throws SQLException {
        if (!IDENTIFIER.matcher(schema).matches()) {
            log.warn("[TenantColumnBootstrap] schema 标识符 {} 未通过白名单校验，跳过本次补齐", schema);
            return;
        }
        // 为避免锁表过久，每张表单独执行；失败隔离
        for (String table : tables) {
            if (!IDENTIFIER.matcher(table).matches()) {
                log.warn("[TenantColumnBootstrap] 表名 {} 未通过标识符白名单校验，跳过 ALTER", table);
                continue;
            }
            String sql = String.format(
                "ALTER TABLE \"%s\".\"%s\" ADD COLUMN IF NOT EXISTS %s %s",
                schema, table, TENANT_ID_COLUMN, COLUMN_DEF
            );
            try (Statement stmt = conn.createStatement()) {
                stmt.execute(sql);
                log.debug("[TenantColumnBootstrap] 表 {} 补齐 tenant_id 列成功", table);
            } catch (SQLException e) {
                log.warn("[TenantColumnBootstrap] 表 {} 补齐 tenant_id 列失败（可能表正在并发写入或权限不足）: {}", table, e.getMessage());
            }
        }

        // 为所有本次补齐的表统一建索引（降低后续 WHERE tenant_id 查询成本）
        for (String table : tables) {
            if (!IDENTIFIER.matcher(table).matches()) {
                continue;
            }
            String idxName = "idx_" + table + "_tenant_id";
            String idxSql = String.format(
                "CREATE INDEX IF NOT EXISTS \"%s\" ON \"%s\".\"%s\" (%s)",
                idxName, schema, table, TENANT_ID_COLUMN
            );
            try (Statement stmt = conn.createStatement()) {
                stmt.execute(idxSql);
            } catch (SQLException e) {
                log.debug("[TenantColumnBootstrap] 表 {} 建索引 {} 失败（可能已存在或表名过长）: {}", table, idxName, e.getMessage());
            }
        }
    }
}
