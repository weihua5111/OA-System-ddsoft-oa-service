package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.DataOperationApplicationService;
import org.flowengine.workflow.application.step.dto.DataOperationSaveRequest;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 数据操作 Controller
 * API前缀: /workflow/definition/data-operation
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/definition/data-operation", "/workflow/workflow/data-operation"})
@Tag(name = "数据操作管理", description = "流程数据操作配置相关接口")
public class DataOperationController {

    private final DataOperationApplicationService dataOperationApplicationService;

    /**
     * 获取数据操作列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取数据操作列表", description = "获取所有可用的数据操作列表")
    public R<Map<String, Object>> list(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String definitionId) {
        log.info("获取数据操作列表: definitionId={}", definitionId);
        var result = dataOperationApplicationService.getDataOperationList(definitionId);
        return R.ok(Map.of("list", result));
    }

    /**
     * 执行数据操作
     */
    @PostMapping("/execute")
    @Operation(summary = "执行数据操作", description = "执行指定的数据操作")
    public R<Void> execute(
            @Parameter(description = "流程定义ID") @RequestParam String definitionId,
            @Parameter(description = "触发时机") @RequestParam String triggerTiming) {
        // 20261017-R2B(R2-053)：执行/修复/重算/同步数据属管理动作，flow:dataop:manage 未注册，内联管理员守卫
        assertDataOpAdmin();
        log.info("执行数据操作: definitionId={}, triggerTiming={}", definitionId, triggerTiming);
        dataOperationApplicationService.executeDataOperation(definitionId, triggerTiming, Map.of());
        return R.ok();
    }

    @PostMapping("/save")
    @Operation(summary = "保存数据操作配置")
    public R<Void> save(@RequestBody DataOperationSaveRequest request,
                        @RequestParam(required = false) Long userId) {
        // 20261017-R2B(R2-053)：保存配置属管理动作，操作人取登录态，不采信请求参数 userId
        assertDataOpAdmin();
        Long operatorId = LoginHelper.getUserId();
        dataOperationApplicationService.saveDataOperation(request, operatorId == null ? 0L : operatorId);
        return R.ok();
    }

    @PostMapping({"/repair", "/fix"})
    @Operation(summary = "数据修复(兼容)")
    public R<Map<String, Object>> repair(@RequestBody Map<String, Object> data) {
        // 20261017-R2B(R2-053)：数据修复属管理动作，内联管理员守卫
        assertDataOpAdmin();
        if (!confirmed(data)) {
            return R.fail("请确认执行数据修复");
        }
        try {
            return R.ok(dataOperationApplicationService.repairData(data));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping({"/recalculate", "/recompute"})
    @Operation(summary = "数据重算(兼容)")
    public R<Map<String, Object>> recalculate(@RequestBody Map<String, Object> data) {
        // 20261017-R2B(R2-053)：数据重算属管理动作，内联管理员守卫
        assertDataOpAdmin();
        if (!confirmed(data)) {
            return R.fail("请确认执行数据重算");
        }
        try {
            return R.ok(dataOperationApplicationService.recalculateData(data));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/sync")
    @Operation(summary = "数据同步(兼容)")
    public R<Map<String, Object>> sync(@RequestBody Map<String, Object> data) {
        // 20261017-R2B(R2-053)：数据同步属管理动作，内联管理员守卫
        assertDataOpAdmin();
        if (!confirmed(data)) {
            return R.fail("请确认执行数据同步");
        }
        try {
            return R.ok(dataOperationApplicationService.syncData(data));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/audit")
    @Operation(summary = "数据操作审计(兼容)")
    public R<Map<String, Object>> audit(@RequestParam(required = false) String definitionId) {
        return R.ok(dataOperationApplicationService.auditDataOperation(definitionId));
    }

    private boolean confirmed(Map<String, Object> data) {
        if (data == null) {
            return false;
        }
        Object value = data.get("confirmed");
        if (value == null) {
            value = data.get("confirm");
        }
        return Boolean.TRUE.equals(value) || "true".equalsIgnoreCase(String.valueOf(value)) || "1".equals(String.valueOf(value));
    }

    /**
     * 20261017-R2B(R2-053)：数据操作管理，flow:dataop:manage 未注册，内联管理员守卫。
     */
    private void assertDataOpAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限执行数据操作管理，请联系管理员");
        }
    }
}
