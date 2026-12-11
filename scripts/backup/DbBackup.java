import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyManager;

/**
 * 重构前数据库备份：DDL + 每表 CSV。
 * 用 COPY TO STDOUT 而不是逐行拼 INSERT——快，且还原时 COPY FROM 直接可用。
 * 只读，不改库。
 */
public class DbBackup {
    public static void main(String[] a) throws Exception {
        Path out = Path.of(a[0]);
        Files.createDirectories(out.resolve("data"));
        String url = "jdbc:postgresql://127.0.0.1:5432/postgres?sslmode=disable";
        try (Connection c = DriverManager.getConnection(url, "postgres", System.getenv("PGPW"))) {
            CopyManager cm = c.unwrap(PGConnection.class).getCopyAPI();

            List<String> tables = new ArrayList<>();
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
                    "SELECT tablename FROM pg_tables WHERE schemaname='public' ORDER BY tablename")) {
                while (r.next()) tables.add(r.getString(1));
            }
            System.out.println("表数 = " + tables.size());

            // 序列必须先于表导出：列默认值大量引用 nextval('xxx_seq')，
            // 漏了序列会让 438/1235 条建表语句在还原时报 relation does not exist。
            StringBuilder seq = new StringBuilder("-- 序列定义\n");
            StringBuilder setvals = new StringBuilder("-- 序列当前值：必须在建表之后执行，identity 序列随表创建\n");
            int seqCount = 0;
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
                    "SELECT sequence_name, data_type, start_value, minimum_value, maximum_value, increment " +
                    "FROM information_schema.sequences WHERE sequence_schema='public' ORDER BY sequence_name")) {
                while (r.next()) {
                    String name = r.getString(1);
                    seq.append("CREATE SEQUENCE IF NOT EXISTS \"").append(name).append("\" AS ")
                       .append(r.getString(2)).append(" START ").append(r.getString(3))
                       .append(" MINVALUE ").append(r.getString(4)).append(" MAXVALUE ").append(r.getString(5))
                       .append(" INCREMENT ").append(r.getString(6)).append(";\n");
                    seqCount++;
                }
            }
            // 当前值单独用 setval 写，避免 START 与 last_value 混淆
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
                    "SELECT sequencename, last_value FROM pg_sequences WHERE schemaname='public' ORDER BY sequencename")) {
                while (r.next()) {
                    String lv = r.getString(2);
                    setvals.append("SELECT setval('\"").append(r.getString(1)).append("\"', ")
                       .append(lv == null ? "1" : lv).append(lv == null ? ", false" : "").append(");\n");
                }
            }
            Files.writeString(out.resolve("sequences.sql"), seq.toString());
            Files.writeString(out.resolve("sequence_values.sql"), setvals.toString());
            System.out.println("序列数 = " + seqCount);

            // DDL：列定义 + 默认值 + 非空
            StringBuilder ddl = new StringBuilder("-- 重构前 DDL 备份（public schema）\n");
            for (String t : tables) {
                ddl.append("\nCREATE TABLE IF NOT EXISTS \"").append(t).append("\" (\n");
                List<String> cols = new ArrayList<>();
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT column_name, data_type, character_maximum_length, numeric_precision, numeric_scale, " +
                        "is_nullable, column_default FROM information_schema.columns " +
                        "WHERE table_schema='public' AND table_name=? ORDER BY ordinal_position")) {
                    ps.setString(1, t);
                    try (ResultSet r = ps.executeQuery()) {
                        while (r.next()) {
                            String col = r.getString(1), type = r.getString(2);
                            Integer len = (Integer) r.getObject(3);
                            Integer prec = (Integer) r.getObject(4);
                            Integer scale = (Integer) r.getObject(5);
                            // 直接用 pg_catalog.format_type 取准确类型：
                            // information_schema 对数组只报 "ARRAY"、对域类型报 USER-DEFINED，
                            // 手工映射必然漏。format_type 给出的就是可直接写进 DDL 的形式。
                            String sqlType = null;
                            try (PreparedStatement p2 = c.prepareStatement(
                                    "SELECT format_type(a.atttypid, a.atttypmod) FROM pg_attribute a " +
                                    "JOIN pg_class t ON t.oid=a.attrelid JOIN pg_namespace n ON n.oid=t.relnamespace " +
                                    "WHERE n.nspname='public' AND t.relname=? AND a.attname=?")) {
                                p2.setString(1, t); p2.setString(2, col);
                                try (ResultSet r2 = p2.executeQuery()) { if (r2.next()) sqlType = r2.getString(1); }
                            }
                            if (sqlType == null) sqlType = type;
                            StringBuilder cd = new StringBuilder("  \"").append(col).append("\" ").append(sqlType);
                            String def = r.getString(7);
                            if (def != null) cd.append(" DEFAULT ").append(def);
                            if ("NO".equals(r.getString(6))) cd.append(" NOT NULL");
                            cols.add(cd.toString());
                        }
                    }
                }
                ddl.append(String.join(",\n", cols)).append("\n);\n");
            }
            Files.writeString(out.resolve("schema.sql"), ddl.toString());

            // 主键与索引
            StringBuilder idx = new StringBuilder("-- 索引与约束\n");
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
                    "SELECT indexdef FROM pg_indexes WHERE schemaname='public' ORDER BY tablename, indexname")) {
                while (r.next()) idx.append(r.getString(1)).append(";\n");
            }
            Files.writeString(out.resolve("indexes.sql"), idx.toString());

            // 数据：每表 CSV（空表跳过，留清单）
            int withData = 0, rows = 0;
            StringBuilder manifest = new StringBuilder("table,rows\n");
            for (String t : tables) {
                long n;
                try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
                        "SELECT count(*) FROM \"" + t + "\"")) { r.next(); n = r.getLong(1); }
                manifest.append(t).append(',').append(n).append('\n');
                if (n == 0) continue;
                Path f = out.resolve("data").resolve(t + ".csv");
                try (OutputStream os = new BufferedOutputStream(Files.newOutputStream(f))) {
                    long copied = cm.copyOut("COPY \"" + t + "\" TO STDOUT WITH (FORMAT csv, HEADER true)", os);
                    rows += copied; withData++;
                }
            }
            Files.writeString(out.resolve("manifest.csv"), manifest.toString());
            System.out.println("有数据的表 = " + withData + "，导出总行数 = " + rows);

            // flyway 历史单独留一份，还原后迁移状态才对得上
            try (OutputStream os = Files.newOutputStream(out.resolve("flyway_schema_history.csv"))) {
                cm.copyOut("COPY flyway_schema_history TO STDOUT WITH (FORMAT csv, HEADER true)", os);
            } catch (SQLException e) {
                System.out.println("flyway 历史导出跳过: " + e.getMessage().split("\n")[0]);
            }
        }
        System.out.println("备份完成 -> " + out);
    }
}
