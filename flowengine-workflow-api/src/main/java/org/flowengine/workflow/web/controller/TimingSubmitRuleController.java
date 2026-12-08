package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.workflow.service.TimingSubmitRuleApplicationService;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitRuleRequest;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitRuleResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 定时提交规则配置控制器
 * 提供流程模型定时提交规则的CRUD接口
 *
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/timing-submit-rule")
@Tag(name = "定时提交规则配置", description = "流程模型定时提交规则配置接口")
@Slf4j
@SaCheckLogin
public class TimingSubmitRuleController {

    private final TimingSubmitRuleApplicationService timingSubmitRuleApplicationService;

    /**
     * 获取流程定义的定时提交规则配置
     *
     * @param definitionId 流程定义ID
     * @param procVersion 流程定义版本号(必填，缺失直接报错)
     * @return 定时提交规则配置
     */
    @GetMapping("/{definitionId}")
    @Operation(summary = "获取定时提交规则配置", description = "根据流程定义ID+版本号获取定时提交规则配置")
    public R<TimingSubmitRuleResponse> getTimingSubmitRule(
            @Parameter(description = "流程定义版本号，必填") @RequestParam Integer procVersion,
            @Parameter(description = "流程定义ID") @PathVariable String definitionId) {
        log.info("获取定时提交规则配置: definitionId={}, procVersion={}", definitionId, procVersion);
        TimingSubmitRuleResponse response = timingSubmitRuleApplicationService.getByDefinitionId(definitionId, procVersion);
        return R.ok(response);
    }

    /**
     * 保存定时提交规则配置
     * 如果该版本已存在则更新，不存在则新增
     *
     * @param request 定时提交规则配置请求
     * @return 保存结果
     */
    @PostMapping
    @Operation(summary = "保存定时提交规则配置", description = "按流程定义ID+版本号保存或更新定时提交规则配置")
    public R<Void> saveTimingSubmitRule(
            @Validated @RequestBody TimingSubmitRuleRequest request) {
        log.info("保存定时提交规则配置: definitionId={}, procVersion={}, enabled={}, rulesCount={}",
                request.getDefinitionId(), request.getProcVersion(), request.getEnabled(),
                request.getRules() != null ? request.getRules().size() : 0);
        timingSubmitRuleApplicationService.saveOrUpdate(request);
        return R.ok("success");
    }

    /**
     * 删除定时提交规则配置
     *
     * @param definitionId 流程定义ID
     * @param procVersion 流程定义版本号(必填，缺失直接报错)
     * @return 删除结果
     */
    @DeleteMapping("/{definitionId}")
    @Operation(summary = "删除定时提交规则配置", description = "根据流程定义ID+版本号删除定时提交规则配置")
    public R<Void> deleteTimingSubmitRule(
            @Parameter(description = "流程定义版本号，必填") @RequestParam Integer procVersion,
            @Parameter(description = "流程定义ID") @PathVariable String definitionId) {
        log.info("删除定时提交规则配置: definitionId={}, procVersion={}", definitionId, procVersion);
        timingSubmitRuleApplicationService.deleteByDefinitionId(definitionId, procVersion);
        return R.ok("success");
    }

    /**
     * 启用/禁用定时提交
     *
     * @param definitionId 流程定义ID
     * @param procVersion 流程定义版本号(必填，缺失直接报错)
     * @param enabled 是否启用
     * @return 操作结果
     */
    @PutMapping("/{definitionId}/toggle")
    @Operation(summary = "启用/禁用定时提交", description = "切换定时提交的启用状态")
    public R<Void> toggleTimingSubmit(
            @Parameter(description = "流程定义版本号，必填") @RequestParam Integer procVersion,
            @Parameter(description = "是否启用") @RequestParam Integer enabled,
            @Parameter(description = "流程定义ID") @PathVariable String definitionId) {
        log.info("切换定时提交状态: definitionId={}, procVersion={}, enabled={}", definitionId, procVersion, enabled);
        timingSubmitRuleApplicationService.toggleEnabled(definitionId, procVersion, enabled);
        return R.ok("success");
    }
}
