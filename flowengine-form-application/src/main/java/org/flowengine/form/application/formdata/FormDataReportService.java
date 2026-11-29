package org.flowengine.form.application.formdata;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.infrastructure.mapper.FrmDdlLogMapper;
import org.flowengine.form.infrastructure.mapper.FrmMigrationLogMapper;
import org.flowengine.form.infrastructure.mapper.FrmPhysicalTableMapper;
import org.flowengine.form.infrastructure.persistence.po.FrmDdlLogPO;
import org.flowengine.form.infrastructure.persistence.po.FrmMigrationLogPO;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260723-物理表报表服务
 *
 * 职责：
 *   - 统计物理表数据量（按表真实 SQL SELECT COUNT(*)）
 *   - 统计 DDL / 迁移日志汇总
 *   - CSV 导出物理表数据（流式输出，避免大表内存爆炸）
 *
 * 性能考虑：
 *   - 全部统计都在 SQL 端完成（PG 端 COUNT(*) 走 del_flag 索引）
 *   - 单独计数时并行分发：每张表的 COUNT 走独立连接（受池大小限制）
 *   - CSV 流式写出，不一次性加载全表到内存
 *
 * @author 陈伟华
 */
@Service
@RequiredArgsConstructor
public class FormDataReportService {

    private static final Logger log = LoggerFactory.getLogger(FormDataReportService.class);

    private final JdbcTemplate jdbcTemplate;
    private final FormTableManagerService tableManager;
    private final FrmPhysicalTableMapper physicalTableMapper;
    private final FrmDdlLogMapper ddlLogMapper;
    private final FrmMigrationLogMapper migrationLogMapper;

    /**
     * 总览报表（按表计数）
     *
     * 性能优化：
     *   - N 张表 ⇒ 2N 次 SQL，并行执行（parallelStream，最大并发 = N）
     *   - 用 MyBatis-Plus/JdbcTemplate 是线程安全的，Hikari 池会按需分配连接
     *   - 每张表的 COUNT 走 del_flag / 全表 count(*) 索引
     *
     * 异常隔离：
     *   - single COUNT 失败 → 该表记录 count=0（其他表继续）
     *   - 用 try-catch 包裹 parallelStream.map 里的全部逻辑
     *
     * 注：parallelStream 用 ForkJoinPool.commonPool()，并行度默认
     *   Runtime.getRuntime().availableProcessors() - 1，
     *   实际生产数据库有 100 张表时连接池会被撑爆（Hikari 默认 10）。
     *   此处依赖 DB 池配置 + connectionTimeout 来排队等待。
     */
    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();

        List<FrmPhysicalTablePO> tables = physicalTableMapper.selectList(null);
        long totalRecordsAll = 0L;
        long totalRecordsActive = 0L;
        int activated = 0;

        // ===== 并行：每张表的 COUNT + 表存在性 =====
        // 把汇总放在 Map 而非累加器，避免并发写错误
        java.util.concurrent.atomic.AtomicLong totalAll = new java.util.concurrent.atomic.AtomicLong();
        java.util.concurrent.atomic.AtomicLong totalActive = new java.util.concurrent.atomic.AtomicLong();
        java.util.concurrent.atomic.AtomicInteger totalActivated = new java.util.concurrent.atomic.AtomicInteger();

        List<Map<String, Object>> tableRecords = tables.parallelStream()
            .map(po -> {
                String tname = po.getTableName();
                long allCount = 0L;
                long activeCount = 0L;
                boolean exists = false;
                try {
                    exists = tableManager.checkTableExistsCached(tname);
                    if (exists) {
                        // 20261129 P0-4：动态数据表豁免 MP 租户拦截器，统计口径也必须限于当前租户。
                        String tenantId = TenantHelper.getTenantIdOrDefault();
                        Long a = jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM " + FormTableManagerService.quoteIdent(tname)
                                + " WHERE tenant_id = ?",
                            Long.class, tenantId
                        );
                        allCount = a == null ? 0L : a;
                        Long act = jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM " + FormTableManagerService.quoteIdent(tname)
                                + " WHERE del_flag = 0 AND tenant_id = ?",
                            Long.class, tenantId
                        );
                        activeCount = act == null ? 0L : act;
                    }
                } catch (Exception e) {
                    log.warn("[FormDataReport] COUNT 失败 table={}, err={}", tname, e.getMessage());
                }

                // 并发累加（Atomic）
                totalAll.addAndGet(allCount);
                totalActive.addAndGet(activeCount);
                if (Integer.valueOf(1).equals(po.getActivated())) {
                    totalActivated.incrementAndGet();
                }

                Map<String, Object> tr = new LinkedHashMap<>();
                tr.put("formKey", po.getFormKey());
                tr.put("formVersion", po.getFormVersion());
                tr.put("tableName", tname);
                tr.put("tableComment", po.getTableComment());
                tr.put("recordCount", allCount);
                tr.put("activeCount", activeCount);
                tr.put("activated", po.getActivated());
                tr.put("actuallyExists", exists);
                return tr;
            })
            .collect(Collectors.toList());

        totalRecordsAll = totalAll.get();
        totalRecordsActive = totalActive.get();
        activated = totalActivated.get();

        // 排序：记录数倒序
        tableRecords.sort((a, b) -> {
            Long va = (Long) a.get("recordCount");
            Long vb = (Long) b.get("recordCount");
            return Long.compare(vb == null ? 0L : vb, va == null ? 0L : va);
        });

        // 迁移统计 + DDL 统计（5 个查询并行，最大并行 5；并发度在 Hikari 容忍范围）
        java.util.concurrent.CompletableFuture<Long>[] futures = new java.util.concurrent.CompletableFuture[]{
            countAsync("SELECT COUNT(*) FROM fe_frm_migration_log WHERE source = 'DRAFT' AND success = 1"),
            countAsync("SELECT COUNT(*) FROM fe_frm_migration_log WHERE source = 'FLOWABLE_RU' AND success = 1"),
            countAsync("SELECT COUNT(*) FROM fe_frm_migration_log WHERE source = 'FLOWABLE_HI' AND success = 1"),
            countAsync("SELECT COUNT(*) FROM fe_frm_ddl_log WHERE success = 1"),
            countAsync("SELECT COUNT(*) FROM fe_frm_ddl_log WHERE success = 0")
        };
        try {
            java.util.concurrent.CompletableFuture.allOf(futures).get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException te) {
            log.warn("[FormDataReport] 总览统计超时，取消未完成任务");
            // 关键：取消未完成的 future，否则 join() 会阻塞
            for (java.util.concurrent.CompletableFuture<Long> f : futures) {
                f.cancel(true);
            }
        } catch (Exception e) {
            log.warn("[FormDataReport] 总览统计异常: {}", e.getMessage());
        }

        Map<String, Long> migBySource = new LinkedHashMap<>();
        migBySource.put("DRAFT", futures[0].isDone() && !futures[0].isCancelled() ? futures[0].join() : 0L);
        migBySource.put("FLOWABLE_RU", futures[1].isDone() && !futures[1].isCancelled() ? futures[1].join() : 0L);
        migBySource.put("FLOWABLE_HI", futures[2].isDone() && !futures[2].isCancelled() ? futures[2].join() : 0L);

        result.put("totalTables", tables.size());
        result.put("activatedTables", activated);
        result.put("totalRecordsAll", totalRecordsAll);
        result.put("totalRecordsActive", totalRecordsActive);
        result.put("migrationBySource", migBySource);
        result.put("ddlSuccessCount", futures[3].isDone() && !futures[3].isCancelled() ? futures[3].join() : 0L);
        result.put("ddlFailCount", futures[4].isDone() && !futures[4].isCancelled() ? futures[4].join() : 0L);
        result.put("tableRecords", tableRecords);
        return result;
    }

    /**
     * 报表专用线程池：
     *   - 5 容量（5 个并行 countAsync 查询）
     *   - daemon 线程（防止 Spring 关闭阻塞）
     *   - 不用 commonPool：因为 commonPool 是给 CPU-bound 任务用的，
     *     我们是 IO-bound（PG count），不应该占用 ForkJoinPool 工作线程
     */
    private static final java.util.concurrent.ExecutorService REPORT_EXECUTOR =
        java.util.concurrent.Executors.newFixedThreadPool(5, r -> {
            Thread t = new Thread(r, "form-data-report");
            t.setDaemon(true);
            return t;
        });

    private java.util.concurrent.CompletableFuture<Long> countAsync(String sql) {
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> safeCount(sql), REPORT_EXECUTOR);
    }

    private long safeCount(String sql) {
        try {
            Long c = jdbcTemplate.queryForObject(sql, Long.class);
            return c == null ? 0L : c;
        } catch (Exception e) {
            log.warn("[FormDataReport] safeCount 失败: {}, err={}", sql, e.getMessage());
            return 0L;
        }
    }

    /**
     * 流式导出物理表为 CSV
     *
     * 安全：
     *   - 表名用 quoteIdent 防注入
     *   - 字段值做 CSV 转义（双引号包裹含逗号/换行的值）
     *   - BOM 防 Excel 中文乱码
     *   - 头部行写完必须有 CRLF 换行（修复 20260723：之前漏了）
     */
    public void exportCsv(String formKey, int version, OutputStream out) throws Exception {
        String tableName = tableManager.getTableName(formKey, version);
        if (tableName == null) {
            out.write(("ERROR: 物理表不存在 formKey=" + formKey + " version=" + version).getBytes(StandardCharsets.UTF_8));
            return;
        }
        // BOM 防 Excel 打开中文乱码
        out.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        // 1. 写表头（用 information_schema 取列名）
        List<String> columns = jdbcTemplate.query(
            "SELECT column_name FROM information_schema.columns " +
                "WHERE table_schema = current_schema() AND table_name = ? " +
                "ORDER BY ordinal_position",
            (rs, rowNum) -> rs.getString(1),
            tableName
        );
        if (columns.isEmpty()) {
            out.write(("ERROR: 取不到表结构 " + tableName).getBytes(StandardCharsets.UTF_8));
            return;
        }
        // 头部 + CRLF 换行（修复 20260723）
        out.write((csvLine(columns) + "\r\n").getBytes(StandardCharsets.UTF_8));

        // 2. 流式读 + 写（RowCallbackHandler）
        // 20261129 P0-4：CSV 导出是行级读取，必须显式带租户谓词。
        String sql = "SELECT * FROM " + FormTableManagerService.quoteIdent(tableName)
            + " WHERE del_flag = 0 AND tenant_id = ? ORDER BY id";
        jdbcTemplate.query(sql, rs -> {
            try {
                List<String> vals = new ArrayList<>(columns.size());
                for (String c : columns) {
                    Object v = rs.getObject(c);
                    vals.add(escapeCsv(v));
                }
                out.write((csvLine(vals) + "\r\n").getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) {
                throw new RuntimeException("写入 CSV 行失败", e);
            }
        }, TenantHelper.getTenantIdOrDefault());
    }

    /** 把 list 转成 CSV 一行（不含换行符） */
    private String csvLine(List<String> values) {
        return values.stream().map(v -> v == null ? "" : v).collect(Collectors.joining(","));
    }

    /** CSV 字段转义 */
    private String escapeCsv(Object v) {
        if (v == null) return "";
        String s = v.toString();
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    /**
     * 增量更新 fe_frm_physical_table.record_count
     *
     * 与 overview() 的区别：
     *   - overview 是读（每次 COUNT）
     *   - 此方法是"懒写入"（把 COUNT(*) 写到 fe_frm_physical_table.record_count）
     *
     * 对超大库（>1000 张表 / 单表 >1 亿行）可定时调这个 API。
     */
    public void refreshAllRecordCounts() {
        log.info("[FormDataReport] 开始刷新 record_count 缓存...");
        List<FrmPhysicalTablePO> tables = physicalTableMapper.selectList(null);
        int updated = 0;
        for (FrmPhysicalTablePO po : tables) {
            String tname = po.getTableName();
            if (!tableManager.checkTableExistsCached(tname)) continue;
            try {
                Long c = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM " + FormTableManagerService.quoteIdent(tname),
                    Long.class
                );
                long allCount = c == null ? 0L : c;
                // 只在差 ≥ 1 时更新（减少写抖动）
                if (po.getRecordCount() == null || Math.abs(po.getRecordCount() - allCount) >= 1) {
                    po.setRecordCount(allCount);
                    physicalTableMapper.updateById(po);
                    updated++;
                }
            } catch (Exception e) {
                log.warn("[FormDataReport] refreshAllRecordCounts 失败: table={}, err={}", tname, e.getMessage());
            }
        }
        log.info("[FormDataReport] record_count 缓存刷新完成: 更新={}, 总={}", updated, tables.size());
    }
}
