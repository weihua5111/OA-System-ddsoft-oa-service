import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyManager;

/**
 * 还原验证：在隔离 schema 里用备份重建，比对行数，然后删除该 schema。
 * 不碰 public，不影响任何在用功能。
 */
public class VerifyRestore {
    static final String SCHEMA = "zz_restore_verify";

    public static void main(String[] a) throws Exception {
        Path bak = Path.of(a[0]);
        try (Connection c = DriverManager.getConnection(
                "jdbc:postgresql://127.0.0.1:5432/postgres?sslmode=disable", "postgres", System.getenv("PGPW"))) {
            c.setAutoCommit(true);
            CopyManager cm = c.unwrap(PGConnection.class).getCopyAPI();
            try (Statement s = c.createStatement()) {
                s.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
                s.execute("CREATE SCHEMA " + SCHEMA);
                s.execute("SET search_path TO " + SCHEMA);
            }
            // 序列必须先建：列默认值引用 nextval，漏了会大面积建表失败
            String seqSql = Files.readString(bak.resolve("sequences.sql"));
            int seqOk = 0, seqFail = 0;
            try (Statement s = c.createStatement()) {
                for (String stmt : seqSql.split(";")) {
                    String t = stmt.strip();
                    if (t.isEmpty() || t.startsWith("--")) continue;
                    try { s.execute(t); seqOk++; } catch (SQLException e) {
                        seqFail++;
                        if (seqFail <= 3) System.out.println("  SEQ FAIL: " + e.getMessage().split(System.lineSeparator())[0]);
                    }
                }
            }
            System.out.println("序列语句 OK=" + seqOk + " FAIL=" + seqFail);

            // 建表
            int ok = 0, fail = 0;
            String ddl = Files.readString(bak.resolve("schema.sql"));
            try (Statement s = c.createStatement()) {
                for (String stmt : ddl.split(";")) {
                    String t = stmt.strip();
                    if (t.isEmpty() || t.startsWith("--")) continue;
                    try { s.execute(t); ok++; } catch (SQLException e) {
                        fail++;
                        if (fail <= 6) System.out.println("  FAIL: " + e.getMessage().split(System.lineSeparator())[0]);
                    }
                }
            }
            System.out.println("建表语句 OK=" + ok + " FAIL=" + fail);

            // 序列当前值必须在建表之后设：identity 序列是随表创建的
            int svOk = 0, svFail = 0;
            try (Statement s = c.createStatement()) {
                for (String stmt : Files.readString(bak.resolve("sequence_values.sql")).split(";")) {
                    String t = stmt.strip();
                    if (t.isEmpty() || t.startsWith("--")) continue;
                    try { s.execute(t); svOk++; } catch (SQLException e) { svFail++; }
                }
            }
            System.out.println("序列赋值 OK=" + svOk + " FAIL=" + svFail);

            // 抽样导数据并比对行数（全量 472 张太慢，抽有代表性的 12 张）
            String[] sample = {"fe_frm_fd_1_v1", "attendance_checkin_record", "attendance_daily_summary",
                    "hr_punch_record", "hr_attendance_daily", "sys_role", "sys_menu", "sys_role_menu",
                    "form_design", "fe_oa_notice", "collab_task", "sys_user"};
            int matched = 0, mismatched = 0;
            for (String t : sample) {
                Path f = bak.resolve("data").resolve(t + ".csv");
                if (!Files.exists(f)) { System.out.println("  " + t + ": 备份中无此表数据，跳过"); continue; }
                try (Statement s = c.createStatement()) {
                    long src;
                    try (ResultSet r = s.executeQuery("SELECT count(*) FROM public.\"" + t + "\"")) { r.next(); src = r.getLong(1); }
                    try (InputStream is = new BufferedInputStream(Files.newInputStream(f))) {
                        cm.copyIn("COPY \"" + t + "\" FROM STDIN WITH (FORMAT csv, HEADER true)", is);
                    }
                    long dst;
                    try (ResultSet r = s.executeQuery("SELECT count(*) FROM \"" + t + "\"")) { r.next(); dst = r.getLong(1); }
                    if (src == dst) { matched++; System.out.println("  " + t + ": " + src + " 行，还原一致"); }
                    else { mismatched++; System.out.println("  " + t + ": 源 " + src + " / 还原 " + dst + " 不一致"); }
                } catch (SQLException e) {
                    mismatched++;
                    System.out.println("  " + t + ": 失败 " + e.getMessage().split("\n")[0]);
                }
            }
            System.out.println("抽样比对：一致 " + matched + " / 不一致 " + mismatched);
            // 分批删表再删 schema：一次 DROP SCHEMA CASCADE 涉及 1200+ 张表会超
            // max_locks_per_transaction，报 out of shared memory 并留下残留
            List<String> ts = new ArrayList<>();
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
                    "SELECT tablename FROM pg_tables WHERE schemaname='" + SCHEMA + "' ORDER BY tablename")) {
                while (r.next()) ts.add(r.getString(1));
            }
            for (int i = 0; i < ts.size(); i += 80) {
                List<String> b = ts.subList(i, Math.min(i + 80, ts.size()));
                StringBuilder sb = new StringBuilder("DROP TABLE IF EXISTS ");
                for (int j = 0; j < b.size(); j++) { if (j > 0) sb.append(", "); sb.append(SCHEMA).append(".\"").append(b.get(j)).append("\""); }
                sb.append(" CASCADE");
                try (Statement s = c.createStatement()) { s.execute(sb.toString()); }
            }
            try (Statement s = c.createStatement()) {
                s.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
            }
            System.out.println("隔离 schema 已删除");
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
                    "SELECT count(*) FROM information_schema.schemata WHERE schema_name='" + SCHEMA + "'")) {
                r.next();
                System.out.println("残留 schema 数 = " + r.getInt(1) + "（期望 0）");
            }
        }
    }
}
