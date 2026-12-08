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
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.domain.enums.WorkflowUrgencyLevelEnum;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/urgency")
@Tag(name = "紧急程度管理", description = "紧急程度相关接口")
@SaCheckLogin
public class UrgencyController {

    private final UrgencyApplicationService urgencyApplicationService;

    @PutMapping("/change")
    @Operation(summary = "修改紧急程度", description = "修改流程实例的紧急程度")
    public R<Void> changeUrgency(
            @Validated @RequestBody UrgencyChangeRequest request,
            @RequestHeader(value = "X-User-Name", required = false) String userName) {

        String changeUserId = getCurrentUserId();
        String changeUserName = getCurrentUserName(userName);

        log.info("修改紧急程度请求: instId={}, urgency={}, userId={}",
                request.getInstId(), request.getNewUrgency(), changeUserId);

        var changeRequest = new UrgencyChangeRequest(request.getInstId(), request.getNewUrgency(), null);
        urgencyApplicationService.changeUrgency(changeRequest, changeUserId, changeUserName);
        return R.ok("success");
    }

    @GetMapping("/{instId}")
    @Operation(summary = "获取紧急程度", description = "获取流程实例的紧急程度")
    public R<String> getUrgency(
            @Parameter(description = "流程实例ID") @PathVariable String instId) {
        log.info("获取紧急程度: instId={}", instId);
        String urgency = urgencyApplicationService.getUrgency(instId);
        return new R<>(R.SUCCESS, "success", urgency);
    }

    @GetMapping("/{instId}/name")
    @Operation(summary = "获取紧急程度名称", description = "获取流程实例的紧急程度中文名称")
    public R<String> getUrgencyName(
            @Parameter(description = "流程实例ID") @PathVariable String instId) {
        log.info("获取紧急程度名称: instId={}", instId);
        String urgencyName = urgencyApplicationService.getUrgencyName(instId);
        return new R<>(R.SUCCESS, "success", urgencyName);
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

    /**
     * 获取当前用户ID
     *
     * <p>：身份只认认证上下文，不再接收 X-User-Id 形参。
     * 为什么：原实现让请求头优先于登录态，可冒用他人身份修改流程紧急程度，
     * 并让紧急程度变更日志的变更人字段失真。</p>
     *
     * <p>：去掉「未登录回退 admin」分支。紧急程度变更是有审计
     * 要求的写操作，匿名请求回退 admin 等于未认证流量能以超管名义改流程属性，
     * 变更日志的"变更人=admin"还伪装出合法操作痕迹。对齐 SubscriptionController
     * 口径：未登录直接抛错终止（全局异常映射 401），消除伪成功路径。</p>
     */
    private String getCurrentUserId() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            // 禁止匿名默认 admin 回退，避免未登录场景以超管名义伪成功写入业务数据。
            throw new IllegalStateException("未登录或会话已失效");
        }
    }

    private String getCurrentUserName(String userName) {
        if (userName != null && !userName.isBlank()) {
            return userName;
        }
        return getCurrentUserId();
    }
}
