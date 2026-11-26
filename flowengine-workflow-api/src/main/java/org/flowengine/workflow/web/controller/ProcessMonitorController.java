package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessMonitorQueryDTO;
import org.flowengine.workflow.application.workflow.dto.HistogramDataVO;
import org.flowengine.workflow.application.workflow.dto.PieChartDataVO;
import org.flowengine.workflow.application.workflow.dto.MonthlyWorkDataVO;
import org.flowengine.workflow.application.workflow.dto.UrgeProcessDTO;
import org.flowengine.workflow.application.workflow.dto.UrgeResultVO;
import org.flowengine.workflow.application.workflow.service.ProcessMonitorApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.flowengine.workflow.application.workflow.service.WorkflowUrgeApplicationService;
import org.flowengine.workflow.application.workflow.vo.MonitorStatVO;
import org.flowengine.workflow.application.workflow.vo.InstTimingSubmitVO;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.web.support.CurrentUser;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 流程监控控制器 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/monitor", "/workflow/workflow/monitor"})
@Tag(name = "流程监控管理", description = "流程监控统计相关接口")
public class ProcessMonitorController {

    private final ProcessMonitorApplicationService processMonitorApplicationService;
    private final ProcessInstanceApplicationService processInstanceApplicationService;
    private final WorkflowUrgeApplicationService workflowUrgeApplicationService;
    // 20261126-chenweihua：监控转交走任务门面（事务边界统一收口，见 TaskApplicationService 类注释）
    private final TaskApplicationService taskApplicationService;

    @GetMapping("/page")
    @Operation(summary = "分页查询流程实例监控列表", description = "兼容旧接口 /process/getAllInstList")
    public R<Map<String, Object>> queryPage(
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String cateId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String sn,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String fromdate,
            @RequestParam(required = false) String todate,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size,
            @RequestParam(required = false) String pageNo,
            @RequestParam(required = false) String pageSize) {

        Integer p = page;
        Integer s = size;
        try {
            if (pageNo != null && !pageNo.isBlank()) {
                p = Integer.parseInt(pageNo);
            }
            if (pageSize != null && !pageSize.isBlank()) {
                s = Integer.parseInt(pageSize);
            }
        } catch (NumberFormatException e) {
            return R.fail("分页参数格式错误");
        }
        if (p == null || p < 1 || s == null || s < 1) {
            return R.fail("分页参数必须大于0");
        }
        if (fromdate != null && !fromdate.isBlank() && todate != null && !todate.isBlank() && fromdate.compareTo(todate) > 0) {
            return R.fail("开始日期不能大于结束日期");
        }

        try {
            Map<String, Object> paged = processInstanceApplicationService.queryMonitorPage(
                    cateId != null && !cateId.isBlank() ? cateId : categoryId,
                    name,
                    sn,
                    status,
                    fromdate,
                    todate,
                    p,
                    s
            );
            return R.ok(paged);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("查询流程实例监控列表失败", e);
            return R.fail("查询流程实例监控列表失败");
        }
    }

    @GetMapping("/date/{statDate}")
    @Operation(summary = "根据日期查询", description = "根据统计日期查询监控数据")
    public R<List<MonitorStatVO>> getByDate(
            @Parameter(description = "统计日期") @PathVariable String statDate) {
        return R.ok(processMonitorApplicationService.getByDate(statDate));
    }

    @GetMapping("/procDef/{procDefKey}")
    @Operation(summary = "根据流程查询", description = "根据流程定义Key查询监控数据")
    public R<List<MonitorStatVO>> getByProcDefKey(
            @Parameter(description = "流程定义Key") @PathVariable String procDefKey) {
        return R.ok(processMonitorApplicationService.getByProcDefKey(procDefKey));
    }

    @GetMapping("/range")
    @Operation(summary = "日期范围查询", description = "根据日期范围查询监控数据")
    public R<List<MonitorStatVO>> getByDateRange(
            @Parameter(description = "开始日期") @RequestParam String startDate,
            @Parameter(description = "结束日期") @RequestParam String endDate) {
        return R.ok(processMonitorApplicationService.getByDateRange(startDate, endDate));
    }

    // ========== 旧接口兼容端点（迁移后路由到 /workflow/* 命名空间）=========

    @GetMapping("/statistics/counts")
    @Operation(summary = "获取待办已办数量", description = "获取当前用户的待办和已办数量（兼容旧接口 /process/countDoAndDealInstNum）")
    public R<Map<String, Object>> getCounts(
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String me,
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId) {
        log.info("获取待办已办数量: me={}, procId={}", me, procId);
        // 20261017-chenweihua-安全加固(N-05)：身份一律取登录态，忽略客户端传入的 me
        me = CurrentUser.id(me);
        return R.ok(processMonitorApplicationService.normalizeCountDoAndDeal(processMonitorApplicationService.countDoAndDeal(me, procId)));
    }

    @GetMapping("/countDoAndDealInstNum")
    @Operation(summary = "获取待办已办数量(旧接口兼容)", description = "兼容旧接口 /process/countDoAndDealInstNum")
    public R<Map<String, Object>> countDoAndDealInstNumCompat(
            @RequestParam(required = false) String me,
            @RequestParam(required = false) String procId) {
        // 20261018-QA(09)：cateId 声明后方法体从未引用，删除该形参
        me = CurrentUser.id(me);
        return R.ok(processMonitorApplicationService.normalizeCountDoAndDeal(processMonitorApplicationService.countDoAndDeal(me, procId)));
    }

    @PostMapping("/statistics/instCounts")
    @Operation(summary = "获取实例列表统计", description = "获取流程实例列表的统计信息（兼容旧接口 /process/getInstListCounts）")
    public R<Map<String, Object>> getInstCounts(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId,
            @RequestBody Map<String, Object> data) {
        log.info("获取实例列表统计: data={}", data);
        // 20261017-chenweihua-安全加固(N-05)：统计口径的归属人一律取登录态，
        // 否则传 userId=<他人ID> 即可统计出别人的实例数据
        String currentUserId = CurrentUser.id(userId);
        return R.ok(processMonitorApplicationService.getInstListCounts(data, currentUserId));
    }

    @PostMapping("/getInstListCounts")
    @Operation(summary = "获取实例列表统计(旧接口兼容)", description = "兼容旧接口 /process/getInstListCounts")
    public R<Map<String, Object>> getInstListCountsCompat(
            @RequestParam(required = false) String userId,
            @RequestBody(required = false) Map<String, Object> data) {
        // 20261018-QA(09)：userAccessToken 声明后方法体从未引用，删除该请求头形参
        String resolvedUser = CurrentUser.id(userId);
        return R.ok(processMonitorApplicationService.getInstListCounts(data == null ? Map.of() : data, resolvedUser));
    }

    @GetMapping("/statistics/startProcess")
    @Operation(summary = "监控启动流程", description = "统计流程启动情况，返回启动数量、趋势等（兼容旧接口 /process/monitorStartProcess）")
    public R<Map<String, Object>> monitorStartProcess(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId,
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("监控启动流程: procId={}, startDate={}, endDate={}", procId, startDate, endDate);
        return R.ok(processMonitorApplicationService.monitorStartProcess(procId, startDate, endDate, me));
    }

    @GetMapping("/monitorStartProcess")
    @Operation(summary = "监控启动流程(旧接口兼容)", description = "兼容旧接口 /process/monitorStartProcess")
    public R<Map<String, Object>> monitorStartProcessCompat(
            @RequestParam(required = false) String procId,
            @RequestParam(required = false) String startFlowId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String me) {
        // 20261018-QA(09)：instId 声明后方法体从未引用，删除该形参
        String resolvedProcId = procId != null && !procId.isBlank() ? procId : startFlowId;
        return R.ok(processMonitorApplicationService.monitorStartProcess(resolvedProcId, startDate, endDate, me));
    }

    @GetMapping("/statistics/oneselfPercentage")
    @Operation(summary = "统计个人实例百分比", description = "统计个人实例占比（兼容旧接口 /process/countOneselfInstPercentage）")
    public R<Map<String, Object>> countOneselfInstPercentage(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("统计个人实例百分比: me={}", me);
        me = CurrentUser.id(me);
        return R.ok(processMonitorApplicationService.countOneselfInstPercentage(me));
    }

    @GetMapping("/countOneselfInstPercentage")
    @Operation(summary = "统计个人实例百分比(旧接口兼容)", description = "兼容旧接口 /process/countOneselfInstPercentage")
    public R<Map<String, Object>> countOneselfInstPercentageCompat(@RequestParam(required = false) String me) {
        me = CurrentUser.id(me);
        return R.ok(processMonitorApplicationService.countOneselfInstPercentage(me));
    }

    @GetMapping("/statistics/applicationDoNum")
    @Operation(summary = "统计申请办理数量", description = "统计申请和已办理的数量（兼容旧接口 /process/countApplicationDoInstNum）")
    public R<Map<String, Object>> countApplicationDoInstNum(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me,
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId) {
        log.info("统计申请办理数量: me={}, procId={}", me, procId);
        me = CurrentUser.id(me);
        // 20261018-QA(10)：service 层 procId 被丢弃未用，调用同步去掉该实参（保留请求形参兼容旧前端）
        return R.ok(processMonitorApplicationService.countApplicationDoInstNum(me));
    }

    @GetMapping("/countApplicationDoInstNum")
    @Operation(summary = "统计申请办理数量(旧接口兼容)", description = "兼容旧接口 /process/countApplicationDoInstNum")
    public R<Map<String, Object>> countApplicationDoInstNumCompat(
            @RequestParam(required = false) String me,
            @RequestParam(required = false) String procId) {
        // 20261018-QA(09)：stepId 声明后方法体从未引用，删除该形参
        // 20261018-QA(10)：service 层 countApplicationDoInstNum 已丢弃 procId，调用同步去掉该实参
        me = CurrentUser.id(me);
        return R.ok(processMonitorApplicationService.countApplicationDoInstNum(me));
    }

    @GetMapping("/statistics/stepDealNum")
    @Operation(summary = "统计步骤办理数量", description = "统计各步骤办理数量（兼容旧接口 /process/countInstStepDealNum）")
    public R<Map<String, Object>> countInstStepDealNum(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId,
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("统计步骤办理数量: procId={}, startDate={}, endDate={}, me={}", procId, startDate, endDate, me);
        return R.ok(processMonitorApplicationService.countInstStepDealNum(procId, startDate, endDate, me));
    }

    @GetMapping("/countInstStepDealNum")
    @Operation(summary = "统计步骤办理数量(旧接口兼容)", description = "兼容旧接口 /process/countInstStepDealNum")
    public R<Map<String, Object>> countInstStepDealNumCompat(
            @RequestParam(required = false) String procId,
            @RequestParam(required = false) String stepId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String me) {
        return R.ok(processMonitorApplicationService.countInstStepDealNum(procId, startDate, endDate, me));
    }

    @GetMapping("/statistics/typeDealList")
    @Operation(summary = "获取类型办理列表", description = "按流程类型统计办理情况（兼容旧接口 /process/getInstTypeDealList）")
    public R<List<Map<String, Object>>> getInstTypeDealList(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId,
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        // 20261018-QA(08)：me 仅在日志打印、未参与查询，删除形参与日志占位，与 compat 版本对齐
        log.info("获取类型办理列表: procId={}, startDate={}, endDate={}", procId, startDate, endDate);
        return R.ok(processMonitorApplicationService.getInstTypeDealList(procId, startDate, endDate));
    }

    @GetMapping("/getInstTypeDealList")
    @Operation(summary = "获取类型办理列表(旧接口兼容)", description = "兼容旧接口 /process/getInstTypeDealList")
    public R<List<Map<String, Object>>> getInstTypeDealListCompat(
            @RequestParam(required = false) String procId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return R.ok(processMonitorApplicationService.getInstTypeDealList(procId, startDate, endDate));
    }

    @GetMapping("/statistics/stepDealInfo")
    @Operation(summary = "获取步骤办理信息", description = "获取指定步骤的办理统计信息（兼容旧接口 /process/getInstStepDealInfo）")
    public R<Map<String, Object>> getInstStepDealInfo(
            @Parameter(description = "流程定义ID") @RequestParam String procId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        log.info("获取步骤办理信息: procId={}, stepId={}, startDate={}, endDate={}", procId, stepId, startDate, endDate);
        return R.ok(processMonitorApplicationService.getInstStepDealInfo(procId, stepId, startDate, endDate));
    }

    @GetMapping("/getInstStepDealInfo")
    @Operation(summary = "获取步骤办理信息(旧接口兼容)", description = "兼容旧接口 /process/getInstStepDealInfo")
    public R<Map<String, Object>> getInstStepDealInfoCompat(
            @RequestParam String procId,
            @RequestParam(required = false) String stepId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return R.ok(processMonitorApplicationService.getInstStepDealInfo(procId, stepId, startDate, endDate));
    }

    @GetMapping("/statistics/histogram")
    @Operation(summary = "获取柱状图数据", description = "获取流程统计柱状图数据（兼容旧接口 /procate/HistogramNum）")
    public R<List<Map<String, Object>>> getHistogram(
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        log.info("获取柱状图数据: startDate={}, endDate={}", startDate, endDate);
        return R.ok(processMonitorApplicationService.getHistogramData(startDate, endDate, null));
    }

    @GetMapping("/statistics/pie")
    @Operation(summary = "获取饼图数据", description = "获取流程统计饼图数据（兼容旧接口 /procate/pieChartNum）")
    public R<List<Map<String, Object>>> getPieChart(
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        log.info("获取饼图数据: startDate={}, endDate={}", startDate, endDate);
        return R.ok(processMonitorApplicationService.getPieChartData(startDate, endDate, null));
    }

    @GetMapping("/statistics/monthly")
    @Operation(summary = "获取月度工作数据", description = "获取月度工作统计数据（兼容旧接口 /procate/monthlyWorkData）")
    public R<List<MonthlyWorkDataVO>> getMonthlyWorkData(
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        log.info("获取月度工作数据: startDate={}, endDate={}", startDate, endDate);
        return R.ok(processMonitorApplicationService.getMonthlyWorkData(startDate, endDate));
    }

    // ==================== 定时提交管理端点 ====================

    /**
     * 删除定时提交
     * 兼容旧接口：POST /process/deleteInstTimingSubmit
     */
    @DeleteMapping("/timingSubmit/{instId}")
    @Operation(summary = "删除定时提交", description = "删除指定流程实例的定时提交任务（兼容旧接口 /process/deleteInstTimingSubmit）")
    @SaCheckPermission("flow:timing:delete")
    public R<Void> deleteInstTimingSubmit(
            @Parameter(description = "流程实例ID") @PathVariable String instId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("删除定时提交: instId={}, me={}", instId, me);
        me = CurrentUser.id(me);
        boolean success = processMonitorApplicationService.deleteInstTimingSubmit(instId, me);
        if (success) {
            return R.ok();
        } else {
            return R.fail("删除失败");
        }
    }

    @PostMapping("/deleteInstTimingSubmit")
    @Operation(summary = "删除定时提交(旧接口兼容)", description = "兼容旧接口 POST /process/deleteInstTimingSubmit")
    @SaCheckPermission("flow:timing:delete")
    public R<Void> deleteInstTimingSubmitCompat(
            @RequestParam(required = false) String instId,
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String me) {
        String resolvedInstId = instId != null && !instId.isBlank() ? instId : id;
        if (resolvedInstId == null || resolvedInstId.isBlank()) {
            return R.fail("流程实例ID为空");
        }
        me = CurrentUser.id(me);
        boolean success = processMonitorApplicationService.deleteInstTimingSubmit(resolvedInstId, me);
        return success ? R.ok() : R.fail("删除失败");
    }

    /**
     * 查询定时提交记录
     * 兼容旧接口：
     */
    @GetMapping("/timingSubmit/{instId}")
    @Operation(summary = "查询定时提交记录", description = "查询指定流程实例的定时提交记录")
    @SaCheckPermission("flow:timing:query")
    public R<List<InstTimingSubmitVO>> getTimingSubmitByInstId(
            @Parameter(description = "流程实例ID") @PathVariable String instId) {
        log.info("查询定时提交记录: instId={}", instId);
        return R.ok(processMonitorApplicationService.getTimingSubmitByInstId(instId));
    }

    /**
     * 获取待执行的定时提交列表
     * 用于定时任务扫描执行
     */
    @GetMapping("/timingSubmit/pending")
    @Operation(summary = "获取待执行的定时提交列表", description = "获取所有待执行的定时提交任务（用于定时任务扫描）")
    @SaCheckPermission("flow:timing:query")
    public R<List<InstTimingSubmitVO>> getPendingTimingSubmitList() {
        log.info("获取待执行的定时提交列表");
        return R.ok(processMonitorApplicationService.getPendingTimingSubmitList());
    }

    // ==================== 表单设计统计图表端点 ====================

    /**
     * 获取表单设计统计图表
     * 兼容旧接口：GET /procate/formFormdesignChart
     */
    @GetMapping("/formDesign/chart")
    @Operation(summary = "获取表单设计统计图表", description = "获取表单设计统计数据和图表数据（兼容旧接口 /procate/formFormdesignChart）")
    @SaCheckPermission("flow:form:statistics")
    public R<Map<String, Object>> getFormDesignChart(
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        log.info("获取表单设计统计图表: startDate={}, endDate={}", startDate, endDate);
        return R.ok(processMonitorApplicationService.getFormDesignChart(startDate, endDate));
    }

    /**
     * 获取表单使用统计
     */
    @GetMapping("/formDesign/usage")
    @Operation(summary = "获取表单使用统计", description = "统计表单在各流程中的使用情况")
    @SaCheckPermission("flow:form:statistics")
    public R<Map<String, Object>> getFormUsageStats(
            @Parameter(description = "表单ID") @RequestParam(required = false) String formId) {
        log.info("获取表单使用统计: formId={}", formId);
        return R.ok(processMonitorApplicationService.getFormUsageStats(formId));
    }

    // ==================== 新前端 /workflow/monitor/* 兼容端点 ====================

    @GetMapping("/statistics")
    @Operation(summary = "监控统计摘要(兼容)")
    public R<Map<String, Object>> statistics(
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String me) {
        return R.ok(processMonitorApplicationService.monitorStartProcess(definitionId, startDate, endDate, me));
    }

    @GetMapping("/status/pie")
    @Operation(summary = "监控状态饼图(兼容)")
    public R<List<Map<String, Object>>> statusPie(
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return R.ok(processMonitorApplicationService.getPieChartData(startDate, endDate, null));
    }

    @GetMapping("/category/pie")
    @Operation(summary = "监控分类饼图(兼容)")
    public R<List<Map<String, Object>>> categoryPie(
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return R.ok(processMonitorApplicationService.getPieChartData(startDate, endDate, null));
    }

    @GetMapping("/daily/bar")
    @Operation(summary = "监控日柱状图(兼容)")
    public R<List<Map<String, Object>>> dailyBar(
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) Integer days,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return R.ok(processMonitorApplicationService.getHistogramData(startDate, endDate, null));
    }

    @GetMapping("/category/bar")
    @Operation(summary = "监控分类柱状图(兼容)")
    public R<List<Map<String, Object>>> categoryBar(
            @RequestParam(required = false) String definitionId,
            @RequestParam(required = false) Integer top,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return R.ok(processMonitorApplicationService.getHistogramData(startDate, endDate, null));
    }

    @GetMapping({"/log", "/getFlowLogList"})
    @Operation(summary = "流程监控操作日志列表(兼容)")
    public R<Map<String, Object>> getFlowLogList(
            @RequestParam(required = false) String instId,
            @RequestParam(required = false) String stepId,
            @RequestParam(required = false) String userName,
            @RequestParam(required = false) String content,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false, defaultValue = "1") Integer pageNo,
            @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        if (pageNo == null || pageNo < 1 || pageSize == null || pageSize < 1) {
            return R.fail("分页参数必须大于0");
        }
        if (startDate != null && !startDate.isBlank() && endDate != null && !endDate.isBlank() && startDate.compareTo(endDate) > 0) {
            return R.fail("开始日期不能大于结束日期");
        }
        try {
            Map<String, Object> result = processMonitorApplicationService.getFlowLogList(
                    instId, stepId, userName, content, startDate, endDate, pageNo, pageSize
            );
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("查询监控日志失败", e);
            return R.fail("查询监控日志失败");
        }
    }

    @PostMapping("/addOperateLog")
    @Operation(summary = "新增流程操作日志(旧接口兼容)")
    public R<Void> addOperateLog(@RequestBody Map<String, Object> data) {
        // 20261017-R2B(R2-044)：操作人只取登录态，忽略 body 中可伪造的 operatorId/userId
        String operatorId = CurrentUser.id(data.get("operatorId") != null ? data.get("operatorId").toString() : null);
        processMonitorApplicationService.addOperateLog(data, operatorId);
        return R.ok();
    }

    @PostMapping({"/stop", "/stopProcessInst"})
    @Operation(summary = "监控终止流程(兼容)", description = "监控页终止流程，转发到实例终止服务")
    public R<Void> stopFromMonitor(@RequestBody Map<String, Object> data) {
        // 20261017-R2B(R2-044)：监控终止属管理员动作，无已注册权限点，内联管理员守卫；操作人取登录态
        assertMonitorManageAdmin();
        String instId = data.get("instId") != null ? data.get("instId").toString() : null;
        String stepId = data.get("stepId") != null ? data.get("stepId").toString() : null;
        String reason = data.get("reason") != null ? data.get("reason").toString() : null;
        String operatorId = CurrentUser.id(data.get("operatorId") != null ? data.get("operatorId").toString() : null);
        if (instId == null || instId.isBlank()) {
            return R.fail("流程实例ID为空");
        }
        try {
            processInstanceApplicationService.stopProcessInst(instId, stepId, reason, operatorId);
            // 20260718-记录操作日志的异常不影响主流程终止结果，按内部容错处理
            try {
                processMonitorApplicationService.addOperateLog(Map.of(
                        "instId", instId,
                        "stepId", stepId == null ? "" : stepId,
                        "operateType", "STOP",
                        "content", reason == null ? "监控终止流程" : reason,
                        "result", "STOP"
                ), operatorId);
            } catch (Exception logEx) {
                log.warn("20260718-记录终止操作日志失败: instId={}, err={}", instId, logEx.getMessage());
            }
            return R.ok();
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("监控终止流程失败: instId={}", instId, e);
            return R.fail("终止流程失败");
        }
    }

    /**
     * 20260718-新增：监控页恢复已终止的流程实例
     * 仅针对 status=9（已终止）的实例，将状态改回 2（办理中）。
     */
    @PostMapping("/restart")
    @Operation(summary = "监控恢复已终止流程")
    public R<Void> restartFromMonitor(@RequestBody Map<String, Object> data) {
        // 20261017-R2B(R2-044)：监控恢复属管理员动作，内联管理员守卫；操作人取登录态
        assertMonitorManageAdmin();
        String instId = data.get("instId") != null ? data.get("instId").toString() : null;
        String operatorId = CurrentUser.id(data.get("operatorId") != null ? data.get("operatorId").toString() : null);
        if (instId == null || instId.isBlank()) {
            return R.fail("流程实例ID为空");
        }
        try {
            processInstanceApplicationService.restartProcessInst(instId);
            try {
                processMonitorApplicationService.addOperateLog(Map.of(
                        "instId", instId,
                        "operateType", "RESTART",
                        "content", "监控恢复已终止流程",
                        "result", "SUCCESS"
                ), operatorId);
            } catch (Exception logEx) {
                log.warn("20260718-记录恢复操作日志失败: instId={}, err={}", instId, logEx.getMessage());
            }
            return R.ok();
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("监控恢复已终止流程失败: instId={}", instId, e);
            return R.fail("恢复流程失败");
        }
    }

    @PostMapping({"/urge", "/workFlowInstUrge"})
    @Operation(summary = "监控催办全部待办人(兼容)")
    public R<UrgeResultVO> urgeFromMonitor(@RequestBody Map<String, Object> data) {
        String instId = data.get("instId") != null ? data.get("instId").toString() : null;
        String message = data.get("message") != null ? data.get("message").toString() : null;
        // 20261017-R2B(R2-044)：催办发起人只取登录态，忽略 body 可伪造的 operatorId
        String operatorId = CurrentUser.id(data.get("operatorId") != null ? data.get("operatorId").toString() : null);
        if (instId == null || instId.isBlank()) {
            return R.fail("流程实例ID为空");
        }
        try {
            UrgeProcessDTO dto = new UrgeProcessDTO(instId, null, message, "ALL");
            UrgeResultVO result = workflowUrgeApplicationService.workFlowInstUrge(dto, operatorId);
            processMonitorApplicationService.addOperateLog(Map.of(
                    "instId", instId,
                    "operateType", "URGE",
                    "content", message == null ? "监控催办" : message,
                    "result", result.isSuccess() ? "SUCCESS" : "FAIL"
            ), operatorId);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("监控催办失败: instId={}", instId, e);
            return R.fail("催办失败");
        }
    }

    @PostMapping({"/urge/user", "/workFlowInstSingleUserUrge"})
    @Operation(summary = "监控单人催办(兼容)")
    public R<UrgeResultVO> urgeUserFromMonitor(@RequestBody Map<String, Object> data) {
        String instId = data.get("instId") != null ? data.get("instId").toString() : null;
        String userId = data.get("userId") != null ? data.get("userId").toString() : null;
        String message = data.get("message") != null ? data.get("message").toString() : null;
        // 20261017-R2B(R2-044)：催办发起人只取登录态，忽略 body 可伪造的 operatorId
        String operatorId = CurrentUser.id(data.get("operatorId") != null ? data.get("operatorId").toString() : null);
        if (instId == null || instId.isBlank()) {
            return R.fail("流程实例ID为空");
        }
        if (userId == null || userId.isBlank()) {
            return R.fail("被催办人ID不能为空");
        }
        try {
            UrgeProcessDTO dto = new UrgeProcessDTO(instId, userId, message, "SINGLE");
            UrgeResultVO result = workflowUrgeApplicationService.workFlowSingleUserUrge(dto, operatorId);
            processMonitorApplicationService.addOperateLog(Map.of(
                    "instId", instId,
                    "operateType", "URGE_SINGLE",
                    "content", message == null ? "监控单人催办" : message,
                    "result", result.isSuccess() ? "SUCCESS" : "FAIL"
            ), operatorId);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("监控单人催办失败: instId={}, userId={}", instId, userId, e);
            return R.fail("催办失败");
        }
    }

    @GetMapping({"/timeline", "/getOperateLogList"})
    @Operation(summary = "监控流程轨迹(兼容)", description = "按实例ID获取流程轨迹/日志时间线")
    public R<List<Map<String, Object>>> getMonitorTimeline(
            @RequestParam(required = false) String instId,
            @RequestParam(required = false) String stepId) {
        if (instId == null || instId.isBlank()) {
            return R.fail("流程实例ID为空");
        }
        return R.ok(processMonitorApplicationService.getOperateLogList(instId, stepId));
    }

    /**
     * 20261126-chenweihua：监控转交——把实例当前步骤的全部待办办理人改派为指定的「主办+经办」。
     * 管理员动作，与 /stop /restart 相同守卫（try 外抛出 403）；操作人只取登录态。
     */
    @PostMapping("/transfer")
    @Operation(summary = "监控转交当前步骤办理人")
    public R<Void> transferFromMonitor(@RequestBody Map<String, Object> data) {
        assertMonitorManageAdmin();
        String instId = data.get("instId") != null ? data.get("instId").toString() : null;
        String stepId = data.get("stepId") != null ? data.get("stepId").toString() : null;
        String hostUserId = data.get("hostUserId") != null ? data.get("hostUserId").toString() : null;
        // handlerUserIds 为 JSON 数组，模式匹配转 String 列表并过滤空白项
        List<String> handlerUserIds = new ArrayList<>();
        if (data.get("handlerUserIds") instanceof List<?> rawList) {
            for (Object item : rawList) {
                if (item != null && !item.toString().isBlank()) {
                    handlerUserIds.add(item.toString());
                }
            }
        }
        String operatorId = CurrentUser.id();
        if (instId == null || instId.isBlank() || stepId == null || stepId.isBlank()) {
            return R.fail("流程实例ID或步骤ID为空");
        }
        if (hostUserId == null || hostUserId.isBlank()) {
            return R.fail("主办人不能为空");
        }
        try {
            String detail = taskApplicationService.transferInstStepUsers(instId, stepId, hostUserId, handlerUserIds);
            try {
                processMonitorApplicationService.addOperateLog(Map.of(
                        "instId", instId,
                        "stepId", stepId,
                        "operateType", "TRANSFER",
                        "content", "监控转交:" + detail,
                        "result", "SUCCESS"
                ), operatorId);
            } catch (Exception logEx) {
                log.warn("20261126-记录转交操作日志失败: instId={}, err={}", instId, logEx.getMessage());
            }
            return R.ok();
        } catch (WorkflowBusinessException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("监控转交失败: instId={}, stepId={}", instId, stepId, e);
            return R.fail("转交失败");
        }
    }

    /**
     * 20261017-R2B(R2-044)：监控页终止/恢复属管理员动作。模块内无已注册的
     * flow:monitor:manage 权限点（新增需数据库菜单配置，否则全员 403），
     * 按 fix-spec 权限点决策规则③内联管理员守卫；定时任务删除复用已注册的 flow:timing:delete。
     */
    private void assertMonitorManageAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new WorkflowBusinessException(403, "无权限执行监控管理操作，请联系管理员");
        }
    }
}

