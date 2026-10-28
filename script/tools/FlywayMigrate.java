import org.flywaydb.core.Flyway;

/**
 * 一次性迁移工具：直接调 Flyway API 执行 migrate（不必启动整个 Spring 应用）。
 *
 * 用途：Flyway 自动迁移修好后，绝大多数场景由应用启动自动触发。
 * 但「只想补跑一条增量脚本」时，启动整个应用代价大（近 100 秒 + 占端口），
 * 用这个工具更轻。
 *
 * 依赖 classpath：fat jar 解出的 BOOT-INF/lib/*（含 flyway-core 12.4.0、
 * flyway-database-postgresql、jackson 3、postgresql driver）
 */
public class FlywayMigrate {

    public static void main(String[] args) {
        Flyway flyway = Flyway.configure()
                .dataSource(
                        "jdbc:postgresql://localhost:5432/postgres?sslmode=disable",
                        "postgres",
                        "1258zaq")
                // 与 application.yml 保持一致
                .locations("filesystem:script/ddl/postgresql/migrations")
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .outOfOrder(true)
                .placeholderReplacement(false)
                .ignoreMigrationPatterns("*:missing")
                .load();

        var result = flyway.migrate();
        System.out.println("=== migrate 结果 ===");
        System.out.println("  migrationsExecuted = " + result.migrationsExecuted);
        System.out.println("  targetVersion      = " + (result.targetSchemaVersion == null ? "-" : result.targetSchemaVersion));
        System.out.println("  schemaName         = " + result.schemaName);
        System.out.println("  database           = " + result.database);
    }
}
