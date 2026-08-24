package org.flowengine.database.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.database.domain.bo.ExportDataBo;
import org.flowengine.database.domain.entity.DatabaseConnection;
import org.flowengine.database.service.IDatabaseConnService;
import org.flowengine.database.service.ISqlEditorService;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.springframework.web.bind.annotation.*;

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

    /**
     * 导出查询结果为 Excel
     */
    @SaCheckPermission("database:export:excel")
    @PostMapping("/excel")
    public void exportExcel(@RequestBody ExportDataBo bo, HttpServletResponse response) {
        try {
            // 执行查询获取数据
            var result = sqlEditorService.executeQuery(
                    bo.getConnectionId(),
                    bo.getSql(),
                    10000, // 限制最大导出行数
                    0L,
                    "export",
                    "127.0.0.1"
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
     * 导出查询结果为 CSV
     */
    @SaCheckPermission("database:export:csv")
    @PostMapping("/csv")
    public void exportCsv(@RequestBody ExportDataBo bo, HttpServletResponse response) {
        try {
            // 执行查询获取数据
            var result = sqlEditorService.executeQuery(
                    bo.getConnectionId(),
                    bo.getSql(),
                    10000, // 限制最大导出行数
                    0L,
                    "export",
                    "127.0.0.1"
            );

            if (result.getRows() == null || result.getRows().isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("查询结果为空");
                return;
            }

            // 设置响应头
            String fileName = bo.getFileName() != null ? bo.getFileName() : "export.csv";
            if (!fileName.endsWith(".csv")) {
                fileName += ".csv";
            }
            
            response.setContentType("text/csv;charset=UTF-8");
            response.setHeader("Content-Disposition", 
                    "attachment;filename=" + URLEncoder.encode(fileName, StandardCharsets.UTF_8));
            response.setCharacterEncoding("UTF-8");

            // 导出为 CSV
            exportToCsvStream(response, result.getColumns(), result.getRows());

        } catch (Exception e) {
            log.error("导出 CSV 失败", e);
            try {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.getWriter().write("导出失败: " + e.getMessage());
            } catch (IOException ex) {
                log.error("写入响应失败", ex);
            }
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
