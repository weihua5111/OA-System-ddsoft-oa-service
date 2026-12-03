package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ExportFlowDataDTO;
import org.flowengine.workflow.application.workflow.dto.ReportValueRequestDTO;
import org.flowengine.workflow.application.workflow.service.ProcessApplicationService;
import org.flowengine.workflow.application.workflow.service.ReportValueService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程高级操作控制器
 * 兼容前端 /admin/workFlowInst/* 接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/workFlowInst")
@Tag(name = "流程高级操作(前端适配)", description = "URL与前端保持一致，支持报表和导出功能")
@SaCheckLogin
public class WorkFlowInstFrontendController {

    private final ProcessApplicationService processApplicationService;
    private final ReportValueService reportValueService;

    /**
     * 获取报表控件计算值
     * 前端调用: POST /admin/workFlowInst/getReportValue
     * 兼容oa-jees…系统: com.jeespring.modules.workFlowInst.web.WorkFlowInstController.getReportValue
     *
     * 功能: 根据SQL配置计算表单报表控件的值，支持多线程并发计算
     */
    @PostMapping("/getReportValue")
    @Operation(summary = "获取报表控件计算值", description = "根据SQL配置计算表单报表控件的值，支持公式计算")
    public R<String> getReportValue(
            @Validated @RequestBody ReportValueRequestDTO request) {
        // 不再接收客户端 me 参数，用户标识一律由服务端认证上下文解析。
        log.info("获取报表控件计算值: flowInstId={}", request.getFlowInstId());

        try {
            String result = reportValueService.calculateReportValue(request, null);
            return new R<>(R.SUCCESS_CODE, "success", result);
        } catch (Exception e) {
            log.error("获取报表控件计算值失败: {}", e.getMessage(), e);
            return R.<String>fail("计算失败: " + e.getMessage());
        }
    }

    /**
     * 导出流程数据
     * 前端调用: POST /admin/workFlowInst/exportFlowData
     * 兼容oa-jees…系统: com.jeespring.modules.workFlowInst.web.WorkFlowInstController.exportFlowData
     *
     * 功能: 导出流程实例数据为Excel文件
     */
    @PostMapping("/exportFlowData")
    @Operation(summary = "导出流程数据", description = "导出流程实例数据为Excel文件，支持时间范围和实例ID筛选")
    public R<?> exportFlowData(
            @Validated @RequestBody ExportFlowDataDTO request) {
        // 不再接收客户端 me 参数，导出人身份与数据范围
        // 一律由服务端认证上下文解析。
        log.info("导出流程数据: request={}", request);

        try {
            var result = processApplicationService.exportFlowData(request, null);
            return R.ok(result);
        } catch (Exception e) {
            log.error("导出流程数据失败: {}", e.getMessage(), e);
            return R.fail("导出失败: " + e.getMessage());
        }
    }
}
