import org.flywaydb.core.Flyway;

/**
 * 一次性修复工具：让 Flyway 自己重算并更新已应用迁移的 checksum。
 *
 * 背景（20261025）：flyway_schema_history 里的 V20260924 记录是手工插入的
 * （installed_by=chenweihua-manual, execution_time=0），checksum 是无效值，
 * 导致 validate 阶段报 "Migration checksum mismatch for migration version 20260924"。
 * 手算 CRC32 容易算错（编码/换行/BOM 处理），故直接调 Flyway 的 repair()。
 *
 * repair() 做三件事：
 *   1. 重新计算并更新已应用迁移的 checksum  ← 本次要解决的
 *   2. 删除失败（success=false）的迁移记录
 *   3. 标记「已应用但本地文件缺失」的迁移为已删除
 */
public class FlywayRepair {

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
                .load();

        System.out.println("=== Flyway info（repair 前）===");
        for (var i : flyway.info().all()) {
            System.out.printf("  %-12s %-12s %-55s %s%n",
                    i.getVersion(), i.getState(), i.getDescription(), i.getScript());
        }

        System.out.println("=== 执行 repair ===");
        flyway.repair();

        System.out.println("=== Flyway info（repair 后）===");
        for (var i : flyway.info().all()) {
            System.out.printf("  %-12s %-12s %-55s %s%n",
                    i.getVersion(), i.getState(), i.getDescription(), i.getScript());
        }
    }
}
