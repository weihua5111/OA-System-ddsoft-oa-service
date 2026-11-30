import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;

/**
 * 校验工具：不启动 Spring 应用，直接按 application.yml 的 Flyway 配置跑一次 validate。
 *
 * 用途：dev 的 application-dev.yml 把 validate-on-migrate 关成了 false，
 * 于是「已应用脚本被改过」在开发机永远不报警，直到生产（true）启动失败。
 * 改完历史迁移、执行 repair 之后，用本工具确认「validate 通过」再上生产。
 *
 * classpath：fat jar 解出的 BOOT-INF/lib/*（flyway-core、flyway-database-postgresql、
 * jackson、postgresql driver 等），用法见 docs/20261130-迁移脚本补齐记录.md §6。
 */
public class FlywayValidate {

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
                // 与 application.yml 一致：放过「库里有、仓库里没文件」的已删除迁移；
                // 另外放过 pending —— 本工具只校验「已应用脚本的 checksum」，
                // 未执行的新迁移应由应用启动时 migrate 处理，不该让 validate 报错。
                .ignoreMigrationPatterns("*:missing", "*:pending")
                .validateOnMigrate(true)
                .cleanDisabled(true)
                .load();

        flyway.validate();
        System.out.println("=== validate 通过：历史 checksum 与本地脚本一致 ===");

        var info = flyway.info();
        var pendingMigrations = info.pending();
        System.out.println("pending（待执行）迁移数 = " + pendingMigrations.length);
        for (var i : pendingMigrations) {
            System.out.printf("  %-12s %s%n", i.getVersion(), i.getScript());
        }
    }
}
