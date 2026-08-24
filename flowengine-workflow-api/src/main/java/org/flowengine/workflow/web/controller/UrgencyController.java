package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.UrgencyChangeRequest;
import org.flowengine.workflow.application.workflow.service.UrgencyApplicationService;
import org.flowengine.workflow.application.workflow.vo.UrgencyChangeLogVO;
import org.flowengine.common.result.R;
import org.flowengine.workflow.domain.enums.WorkflowUrgencyLevelEnum;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/urgency")
@Tag(name = "紧急程度管理", description = "紧急程度相关接口")
public class UrgencyController {

    private final UrgencyApplicationService urgencyApplicationService;

    @PutMapping("/change")
    @Operation(summary = "修改紧急程度", description = "修改流程实例的紧急程度")
    public R<Void> changeUrgency(
            @Validated @RequestBody UrgencyChangeRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Name", required = false) String userName) {

        String changeUserId = getCurrentUserId(userId);
        String changeUserName = getCurrentUserName(userName);

        log.info("修改紧急程度请求: instId={}, urgency={}, userId={}",
                request.getInstId(), request.getNewUrgency(), changeUserId);

        var changeRequest = new UrgencyChangeRequest(request.getInstId(), request.getNewUrgency(), null);
        urgencyApplicationService.changeUrgency(changeRequest, changeUserId, changeUserName);
        return R.ok();
    }

    @GetMapping("/{instId}")
    @Operation(summary = "获取紧急程度", description = "获取流程实例的紧急程度")
    public R<String> getUrgency(
            @Parameter(description = "流程实例ID") @PathVariable String instId) {
        log.info("获取紧急程度: instId={}", instId);
        String urgency = urgencyApplicationService.getUrgency(instId);
        return new R<>(R.SUCCESS_CODE, "success", urgency);
    }

    @GetMapping("/{instId}/name")
    @Operation(summary = "获取紧急程度名称", description = "获取流程实例的紧急程度中文名称")
    public R<String> getUrgencyName(
            @Parameter(description = "流程实例ID") @PathVariable String instId) {
        log.info("获取紧急程度名称: instId={}", instId);
        String urgencyName = urgencyApplicationService.getUrgencyName(instId);
        return new R<>(R.SUCCESS_CODE, "success", urgencyName);
    }

    @GetMapping("/{instId}/history")
    @Operation(summary = "获取变更记录", description = "获取流程实例的紧急程度变更记录")
    public R<List<UrgencyChangeLogVO>> getUrgencyHistory(
            @Parameter(description = "流程实例ID") @PathVariable String instId) {
        log.info("获取紧急程度变更记录: instId={}", instId);
        List<UrgencyChangeLogVO> history = urgencyApplicationService.getUrgencyChangeHistory(instId);
        return R.ok(history);
    }

    @GetMapping("/options")
    @Operation(summary = "获取紧急程度选项", description = "获取所有可用的紧急程度选项")
    public R<List<UrgencyOption>> getUrgencyOptions() {
        List<UrgencyOption> options = List.of(
                new UrgencyOption(WorkflowUrgencyLevelEnum.GENERAL.getCode(),
                        WorkflowUrgencyLevelEnum.GENERAL.getDescription(),
                        WorkflowUrgencyLevelEnum.GENERAL.getPriority()),
                new UrgencyOption(WorkflowUrgencyLevelEnum.URGENT.getCode(),
                        WorkflowUrgencyLevelEnum.URGENT.getDescription(),
                        WorkflowUrgencyLevelEnum.URGENT.getPriority()),
                new UrgencyOption(WorkflowUrgencyLevelEnum.VERY_URGENT.getCode(),
                        WorkflowUrgencyLevelEnum.VERY_URGENT.getDescription(),
                        WorkflowUrgencyLevelEnum.VERY_URGENT.getPriority())
        );
        return R.ok(options);
    }

    public record UrgencyOption(String code, String name, Integer priority) {}

    private String getCurrentUserId(String userId) {
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "admin";
        }
    }

    private String getCurrentUserName(String userName) {
        if (userName != null && !userName.isBlank()) {
            return userName;
        }
        return getCurrentUserId(null);
    }
}
