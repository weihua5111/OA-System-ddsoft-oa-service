package org.flowengine.database.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.database.domain.bo.ExportDataBo;
import org.flowengine.database.domain.entity.DatabaseConnection;
import org.flowengine.database.service.IDatabaseConnService;
import org.flowengine.database.service.ISqlEditorService;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据导出控制器
 *
 * <p>提供查询结果导出功能，支持 Excel 和 CSV 格式。
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequestMapping("/database/export")
@RequiredArgsConstructor
public class ExportController {

    private final IDatabaseConnService databaseConnService;
    private final ISqlEditorService sqlEditorService;
    private final DatabasePasswordEncryptor passwordEncryptor;

    // 安全整改：Excel 导出与孪生端点 /csv（StreamingExportService 内已校验）走同一条只读校验。
    // executeQuery → executeQueryPaged 内部不做校验（分页端点在 Controller 层自行卡），
    // 本端点此前直接把 bo.getSql() 送进去，持有 database:export:excel 权限者可借导出通道
    // 执行任意写 SQL。必须在进入执行前强制 validateReadOnly。
    private final org.flowengine.database.security.SqlValidator sqlValidator;

    // 20261013-chenweihua: 流式导出引擎（F7.1）。
    // 🔴 原实现走 executeQuery 全量加载，导出 10 万行直接 OOM；
    //    实测旧实现在 256MB 堆下OutOfMemoryError。
    private final org.flowengine.database.service.impl.StreamingExportService streamingExportService;

    // 20261013-chenweihua: CSV 流式导入（F7.2）
    private final org.flowengine.database.service.impl.CsvImportService csvImportService;

    // 20261013-chenweihua: 连接池健康指标（F7.4）
    private final org.flowengine.database.config.DynamicDataSourceRegistry dataSourceRegistry;

    /**
     * 导出查询结果为 Excel
     */
    @SaCheckPermission("database:export:excel")
    @PostMapping("/excel")
    public void exportExcel(@RequestBody ExportDataBo bo, HttpServletResponse response) {
        try {
            // 安全整改：导出通道只允许只读 SQL，与 /database/sql/query、/query/paged、/csv 口径一致
            var readOnlyCheck = sqlValidator.validateReadOnly(bo.getSql());
            if (!readOnlyCheck.passed()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write(readOnlyCheck.message());
                return;
            }

            // 执行查询获取数据
            // 安全整改：审计字段原先硬编码 userId=0L / userName="export" / ip="127.0.0.1"，
            // 执行日志里查不到真实操作人，等于导出行为不可追溯（不可否认性缺失）。
            // 改为取真实登录人与真实客户端 IP。
            var result = sqlEditorService.executeQuery(
                    bo.getConnectionId(),
                    bo.getSql(),
                    10000, // 限制最大导出行数
                    currentUserId(),
                    currentUser(),
                    currentClientIp()
            );

            if (result.getRows() == null || result.getRows().isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("查询结果为空");
                return;
            }

            // 设置响应头
            String fileName = bo.getFileName() != null ? bo.getFileName() : "export.xlsx";
            if (!fileName.endsWith(".xlsx")) {
                fileName += ".xlsx";
            }
            
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", 
                    "attachment;filename=" + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
            response.setCharacterEncoding("UTF-8");

            // 导出为 CSV（Excel 可以直接打开 CSV）
            exportToCsvStream(response, result.getColumns(), result.getRows());

        } catch (Exception e) {
            log.error("导出 Excel 失败", e);
            try {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.getWriter().write("导出失败: " + e.getMessage());
            } catch (IOException ex) {
                log.error("写入响应失败", ex);
            }
        }
    }

    /**
     * 导出 CSV（流式，F7.1）。
     *
     * <p>🔴 20261013-chenweihua：改用 {@code StreamingExportService}。
     * 原实现走 {@code executeQuery(...)}，它把结果集<b>先全量装进 List</b> 再写响应，
     * 实测 10 万行（TEXT 2000 字符 + JSONB）在 256MB 堆下直接
     * {@code OutOfMemoryError} —— 不是「慢」，是整个后端进程挂掉。</p>
     */
    @SaCheckPermission("database:export:csv")
    @PostMapping("/csv")
    public void exportCsv(@RequestBody ExportDataBo bo, HttpServletResponse response) {
        try {
            String fileName = bo.getFileName() != null ? bo.getFileName() : "export.csv";
            if (!fileName.endsWith(".csv")) {
                fileName += ".csv";
            }

            response.setContentType("text/csv;charset=UTF-8");
            response.setHeader("Content-Disposition",
                    "attachment;filename=" + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
            response.setCharacterEncoding("UTF-8");

            // 🔴 先写响应头再执行导出：导出失败时前端已经收到 200，
            //    但这优于「先跑完导出再写头」—— 后者会让大结果集在
            //    出错时全部白跑一遍。
            response.getOutputStream().flush();

            long rows = streamingExportService.exportCsv(
                    bo, currentUser(), response.getOutputStream());
            if (rows == 0) {
                log.warn("导出结果为空: connectionId={}", bo.getConnectionId());
            }
        } catch (org.flowengine.common.core.exception.ServiceException e) {
            writePlainError(response, e.getMessage());
        } catch (Exception e) {
            log.error("导出 CSV 失败", e);
            writePlainError(response, "导出失败: " + e.getMessage());
        }
    }

    /**
     * 20261013-chenweihua: 导出失败时把错误写成纯文本。
     *
     * <p>⚠️ 此时响应可能已经提交了 JSON 头，再写 JSON 会让客户端解析失败，
     * 所以统一写纯文本 —— 前端读 text 即可，不依赖 JSON。</p>
     */
    private void writePlainError(HttpServletResponse response, String message) {
        try {
            if (!response.isCommitted()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.setContentType("text/plain;charset=UTF-8");
            }
            response.getWriter().write(message);
            response.getWriter().flush();
        } catch (IOException ex) {
            log.error("写入错误响应失败", ex);
        }
    }

    private String currentUser() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }

    /**
     * 安全整改：取真实客户端 IP（审计用）。XFF 头客户端可伪造，仅第一段作参考值；
     * 拿不到请求上下文时回落 "unknown"，不再硬编码 127.0.0.1 污染审计。
     */
    private String currentClientIp() {
        try {
            var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
            if (attrs instanceof org.springframework.web.context.request.ServletRequestAttributes sra) {
                var ip = org.flowengine.common.core.utils.ServletUtils.getClientIP(sra.getRequest());
                if (ip != null && !ip.isBlank()) {
                    return ip;
                }
            }
        } catch (Exception ignored) {
            // 上下文不可用时按 unknown 记录，审计失真好过审计造假
        }
        return "unknown";
    }

    // ==================== CSV 导入（F7.2）====================

    /**
     * CSV 导入。
     *
     * <p>🔴 返回<b>成功数 + 失败数 + 失败行明细</b>，前端必须展示失败报告 ——
     * 只回一个「导入完成」会让用户以为全部成功，实际有行被跳过了。</p>
     */
    @SaCheckPermission("database:import:csv")
    @PostMapping("/import/csv")
    public R<org.flowengine.database.service.impl.CsvImportService.ImportResult> importCsv(
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            @RequestParam Long connectionId,
            @RequestParam String table,
            @RequestParam(required = false, defaultValue = "public") String schema) {
        try {
            var result = csvImportService.importCsv(
                    file, connectionId, schema, table, currentUserId(), currentUser());
            String msg = String.format("共 %d 行：成功 %d，失败 %d",
                    result.totalRows(), result.successRows(), result.failedRows());
            return R.ok(msg, result);
        } catch (org.flowengine.common.core.exception.ServiceException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("CSV 导入失败", e);
            return R.fail("导入失败: " + e.getMessage());
        }
    }

    // ==================== 连接池健康（F7.4）====================

    /**
     * 查询连接池健康指标。
     *
     * <p>🔴 与 {@code /database/conn/list} <b>分开</b>而不是合并：
     * MXBean 取的是运行时状态，放在列表接口里会让每次打开列表都去读
     * 连接池内部状态；分开后列表页可按需拉取，权限也能独立控制。</p>
     */
    @SaCheckPermission("database:pool:query")
    @GetMapping("/pool/metrics")
    public R<List<Map<String, Object>>> poolMetrics() {
        try {
            return R.ok("查询成功", dataSourceRegistry.getAllPoolMetrics());
        } catch (Exception e) {
            log.error("查询连接池指标失败", e);
            return R.fail("查询连接池指标失败: " + e.getMessage());
        }
    }

    /**
     * 查询单个连接池的健康指标。
     */
    @SaCheckPermission("database:pool:query")
    @GetMapping("/pool/metrics/{connectionId}")
    public R<Map<String, Object>> poolMetric(@PathVariable Long connectionId) {
        try {
            return R.ok("查询成功", dataSourceRegistry.getPoolMetrics("db_conn_" + connectionId));
        } catch (Exception e) {
            log.error("查询连接池指标失败", e);
            return R.fail("查询连接池指标失败: " + e.getMessage());
        }
    }

    private Long currentUserId() {
        try {
            Object loginId = cn.dev33.satoken.stp.StpUtil.getLoginId();
            if (loginId instanceof Number n) {
                return n.longValue();
            }
            return Long.parseLong(String.valueOf(loginId));
        } catch (Exception e) {
            // 安全整改（F-4）：取不到登录态时回落 0L 会让执行日志里出现「系统用户导出了数据」
            // 这种不存在的操作人，等于审计失真。0L 是既有契约（其它调用方已在用），
            // 这里保留兼容但必须留痕，让审计缺口可见而不是静默。
            log.warn("[数据库导出] 未取到登录态，审计人降级为 0L —— 请核查该请求为何绕过登录校验");
            return 0L;
        }
    }

    /**
     * 导出为 CSV 流
     */
    private void exportToCsvStream(HttpServletResponse response, 
                                   java.util.List<org.flowengine.database.domain.vo.SqlResultVo.ColumnInfo> columns,
                                   java.util.List<Map<String, Object>> rows) throws IOException {
        try (OutputStream out = response.getOutputStream();
             Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
            
            // 写入 BOM 以支持 Excel 正确识别 UTF-8
            out.write(0xEF);
            out.write(0xBB);
            out.write(0xBF);

            // 写入表头
            if (columns != null && !columns.isEmpty()) {
                StringBuilder header = new StringBuilder();
                for (int i = 0; i < columns.size(); i++) {
                    if (i > 0) {
                        header.append(",");
                    }
                    header.append("\"").append(escapeCsv(columns.get(i).getName())).append("\"");
                }
                writer.write(header.toString());
                writer.write("\n");
            }

            // 写入数据行
            for (Map<String, Object> row : rows) {
                StringBuilder line = new StringBuilder();
                int i = 0;
                for (var col : columns) {
                    if (i > 0) {
                        line.append(",");
                    }
                    Object value = row.get(col.getName());
                    line.append("\"").append(escapeCsv(value != null ? value.toString() : "")).append("\"");
                    i++;
                }
                writer.write(line.toString());
                writer.write("\n");
            }

            writer.flush();
        }
    }

    /**
     * 转义 CSV 特殊字符
     */
    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\"", "\"\"")
                   .replace("\n", " ")
                   .replace("\r", " ");
    }
}
