package org.flowengine.workflow.application.workflow.service;

import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.LedgerDataQueryDTO;
import org.flowengine.workflow.application.workflow.dto.LedgerDataResponseDTO;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowLedgerConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowLedgerConfigPO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.ExcelFormulaGuard;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Ledger export service - corresponds to flowsvc FlowLedgerExportService
 */
@Service
@RequiredArgsConstructor
public class FlowLedgerExportService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FlowLedgerExportService.class);

    private final FlowLedgerConfigMapper configMapper;
    private final FlowLedgerDataService ledgerDataService;

    /**
     * Export ledger data to Excel
     * Corresponds to flowsvc /api/flow/ledger/data/export
     */
    public void exportToExcel(LedgerDataQueryDTO query, HttpServletResponse response) {
        log.info("Export ledger data: ledgerUrl={}, exportAll={}", query.getLedgerUrl(), query.getExportAll());

        try {
            // 1. Query data
            LedgerDataResponseDTO ledgerResponse = ledgerDataService.queryLedgerData(query);
            List<Map<String, Object>> dataList = ledgerResponse.getList();

            if (dataList == null || dataList.isEmpty()) {
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"success\":false,\"message\":\"No data to export\"}");
                return;
            }

            // 2. Create ExcelWriter
            ExcelWriter writer = ExcelUtil.getWriter(true);

            // 3. Set response headers
            String fileName = URLEncoder.encode("LedgerDataExport", StandardCharsets.UTF_8)
                    .replaceAll("\\+", "%20");
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            response.setHeader("Content-Disposition", "attachment;filename=" + fileName + ".xlsx");

            // 4. Write data —— 公式注入防护：用户可控台账字段统一转义危险前缀
            for (Map<String, Object> row : dataList) {
                if (row == null) {
                    continue;
                }
                for (Map.Entry<String, Object> cell : row.entrySet()) {
                    cell.setValue(ExcelFormulaGuard.safeIfString(cell.getValue()));
                }
            }
            writer.write(dataList, true);

            // 5. Flush output stream
            writer.flush(response.getOutputStream());
            writer.close();

            log.info("Ledger data exported successfully: total {} records", dataList.size());

        } catch (Exception e) {
            log.error("Export ledger data failed: {}", e.getMessage(), e);
            throw new WorkflowBusinessException("Export ledger data failed: " + e.getMessage());
        }
    }

    /**
     * Export ledger data to CSV
     */
    public void exportToCsv(LedgerDataQueryDTO query, HttpServletResponse response) {
        log.info("Export ledger data (CSV): ledgerUrl={}", query.getLedgerUrl());

        try {
            // 1. Query data
            LedgerDataResponseDTO ledgerResponse = ledgerDataService.queryLedgerData(query);
            List<Map<String, Object>> dataList = ledgerResponse.getList();

            if (dataList == null || dataList.isEmpty()) {
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"success\":false,\"message\":\"No data to export\"}");
                return;
            }

            // 2. Set response headers
            String fileName = URLEncoder.encode("LedgerDataExport", StandardCharsets.UTF_8)
                    .replaceAll("\\+", "%20");
            response.setContentType("text/csv;charset=UTF-8");
            response.setCharacterEncoding("utf-8");
            response.setHeader("Content-Disposition", "attachment;filename=" + fileName + ".csv");

            // 3. Write CSV
            StringBuilder sb = new StringBuilder();
            sb.append("\uFEFF"); // BOM for UTF-8

            // Write header
            if (!dataList.isEmpty()) {
                Map<String, Object> firstRow = dataList.get(0);
                sb.append(String.join(",", firstRow.keySet()));
                sb.append("\n");

                // Write data
                for (Map<String, Object> row : dataList) {
                    sb.append(String.join(",", row.values().stream().map(v -> v != null ? v.toString() : "").toList()));
                    sb.append("\n");
                }
            }

            response.getWriter().write(sb.toString());

            log.info("Ledger data exported to CSV successfully: total {} records", dataList.size());

        } catch (Exception e) {
            log.error("Export ledger data (CSV) failed: {}", e.getMessage(), e);
            throw new WorkflowBusinessException("Export ledger data failed: " + e.getMessage());
        }
    }
}
