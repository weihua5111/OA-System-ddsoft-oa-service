package org.flowengine.infrastructure.asset.mapper;

import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.testcontainers.containers.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.UUID;

/**
 * 并发出号集成测试的数据库夹具。20261219-chenweihua：必须用真实 PG 跑真实 SQL，
 * 内存 Map/AtomicLong 冒充无法触发唯一键冲突导致的事务中止，也就发现不了号段补插的回归。
 */
final class PgTestSupport implements AutoCloseable {

    // 20261219-chenweihua：从生产 DDL V20261219_01 复制，列与部分唯一索引必须一致，
    // 否则 mapper 的 ON CONFLICT (tenant_id, scope_key) WHERE del_flag='0' 找不到匹配索引而报错。
    private static final String CREATE_TABLE =
            "CREATE TABLE fe_asset_code_seq ("
            + "id bigint NOT NULL, scope_key varchar(128) NOT NULL, rule_id bigint NOT NULL, "
            + "category_id bigint, ym char(6), current bigint NOT NULL DEFAULT 0, "
            + "max_value bigint NOT NULL, tenant_id varchar(32) NOT NULL, "
            + "del_flag char(1) NOT NULL DEFAULT '0', revision int NOT NULL DEFAULT 0, "
            + "create_by bigint, create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP, "
            + "update_by bigint, update_time timestamp, PRIMARY KEY (id))";
    private static final String CREATE_INDEX =
            "CREATE UNIQUE INDEX uk_asset_code_seq_scope ON fe_asset_code_seq "
            + "(tenant_id, scope_key) WHERE del_flag = '0'";

    private PostgreSQLContainer<?> container;
    private String adminJdbcUrl;
    private String jdbcUrl;
    private String username;
    private String password;
    private String schema;
    private String mode;
    private SqlSessionFactory factory;

    static PgTestSupport start() throws SQLException {
        PgTestSupport s = new PgTestSupport();
        // 20261219-chenweihua：ASSET_IT_FORCE_LOCAL=true 可主动走降级路径，
        // 让无 Docker 的 CI 也能验证独立 schema 方案，而非只在容器失败时才偶然覆盖。
        boolean forceLocal = "true".equalsIgnoreCase(System.getenv("ASSET_IT_FORCE_LOCAL"));
        if (forceLocal) {
            s.fallbackToLocal();
        } else {
            try {
                PostgreSQLContainer<?> c = new PostgreSQLContainer<>("postgres:16-alpine")
                        .withStartupTimeout(Duration.ofSeconds(90));
                c.start();
                s.container = c;
                s.jdbcUrl = c.getJdbcUrl();
                s.username = c.getUsername();
                s.password = c.getPassword();
                s.schema = "public";
                s.mode = "testcontainers:postgres:16-alpine";
            } catch (Throwable t) {
                // 20261219-chenweihua：镜像缺失/网络受限时降级本地 PG；独立 schema 隔离，
                // 结束 DROP SCHEMA CASCADE，绝不触碰业务库现有 fe_asset_* 表。
                s.fallbackToLocal();
            }
        }
        try (Connection c = DriverManager.getConnection(s.jdbcUrl, s.username, s.password);
             Statement st = c.createStatement()) {
            st.execute(CREATE_TABLE);
            st.execute(CREATE_INDEX);
        }
        UnpooledDataSource ds = new UnpooledDataSource("org.postgresql.Driver", s.jdbcUrl, s.username, s.password);
        Environment env = new Environment("asset-seq-it", new JdbcTransactionFactory(), ds);
        Configuration cfg = new Configuration(env);
        cfg.addMapper(CodeSeqMapper.class);
        s.factory = new SqlSessionFactoryBuilder().build(cfg);
        return s;
    }

    private void fallbackToLocal() throws SQLException {
        String base = "jdbc:postgresql://127.0.0.1:5432/postgres";
        this.schema = "asset_it_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        this.username = "postgres";
        this.password = "1258zaq";
        this.adminJdbcUrl = base;
        this.jdbcUrl = base + "?currentSchema=" + schema;
        this.mode = "local-pg:" + schema;
        try (Connection c = DriverManager.getConnection(base, username, password);
             Statement st = c.createStatement()) {
            st.execute("CREATE SCHEMA " + schema);
        }
    }

    SqlSessionFactory factory() { return factory; }

    String jdbcUrl() { return jdbcUrl; }

    String username() { return username; }

    String password() { return password; }

    String mode() { return mode; }

    @Override
    public void close() {
        try {
            if (container != null) {
                container.stop();
                return;
            }
            if (schema != null && adminJdbcUrl != null) {
                try (Connection c = DriverManager.getConnection(adminJdbcUrl, username, password);
                     Statement st = c.createStatement()) {
                    st.execute("DROP SCHEMA " + schema + " CASCADE");
                }
            }
        } catch (SQLException e) {
            System.err.println("[CodeSeqConcurrentIT] 清理失败: " + e.getMessage());
        }
    }
}
