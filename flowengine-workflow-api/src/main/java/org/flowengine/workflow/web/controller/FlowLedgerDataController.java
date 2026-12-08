package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.LedgerDataQueryDTO;
import org.flowengine.workflow.application.workflow.dto.LedgerDataResponseDTO;
import org.flowengine.workflow.application.workflow.service.FlowLedgerDataService;
import org.flowengine.workflow.application.workflow.service.FlowLedgerExportService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 台账数据控制器 - 对应 flowsvc 的 FlowLedgerDataController
 * 提供台账数据查询和导出接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/ledger/data")
@Tag(name = "台账数据管理", description = "台账数据查询导出接口")
@SaCheckLogin
public class FlowLedgerDataController {

    private final FlowLedgerDataService ledgerDataService;
    private final FlowLedgerExportService ledgerExportService;

    /**
     * 查询台账数据
     * 对应 flowsvc 的 POST /api/flow/ledger/data/list
     */
    @PostMapping("/list")
    @Operation(summary = "查询台账数据", description = "根据台账URL查询台账数据")
    public R<LedgerDataResponseDTO> queryLedgerData(
            @RequestBody LedgerDataQueryDTO query) {
        log.info("查询台账数据: ledgerUrl={}", query.getLedgerUrl());
        return R.ok(ledgerDataService.queryLedgerData(query));
    }

    /**
     * 检查用户权限
     * 对应 flowsvc 的 GET /api/flow/ledger/data/checkPermission
     */
    @GetMapping("/checkPermission")
    @Operation(summary = "检查用户权限", description = "检查用户对台账的访问权限")
    public R<Map<String, Boolean>> checkPermission(
            @Parameter(description = "台账URL") @RequestParam String ledgerUrl,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("检查台账权限: ledgerUrl={}, userId={}", ledgerUrl, userId);
        return R.ok(ledgerDataService.checkPermission(ledgerUrl, userId));
    }

    /**
     * 导出台账数据(Excel)
     * 对应 flowsvc 的 GET /api/flow/ledger/data/export
     */
    @GetMapping("/export")
    @Operation(summary = "导出台账数据", description = "导出台账数据为Excel")
    public void exportLedgerData(
            @Parameter(description = "台账URL") @RequestParam String ledgerUrl,
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "是否导出全部") @RequestParam(defaultValue = "false") boolean exportAll,
            HttpServletResponse response) {

        log.info("导出台账数据: ledgerUrl={}, userId={}, exportAll={}", ledgerUrl, userId, exportAll);

        LedgerDataQueryDTO query = new LedgerDataQueryDTO();
        query.setLedgerUrl(ledgerUrl);
        query.setUserId(userId);
        query.setExportAll(exportAll);

        ledgerExportService.exportToExcel(query, response);
    }

    /**
     * 导出台账数据(CSV)
     */
    @GetMapping("/exportCsv")
    @Operation(summary = "导出台账数据(CSV)", description = "导出台账数据为CSV格式")
    public void exportLedgerDataCsv(
            @Parameter(description = "台账URL") @RequestParam String ledgerUrl,
            @Parameter(description = "用户ID") @RequestParam String userId,
            HttpServletResponse response) {

        log.info("导出台账数据(CSV): ledgerUrl={}, userId={}", ledgerUrl, userId);

        LedgerDataQueryDTO query = new LedgerDataQueryDTO();
        query.setLedgerUrl(ledgerUrl);
        query.setUserId(userId);
        query.setExportAll(false);

        ledgerExportService.exportToCsv(query, response);
    }
}
