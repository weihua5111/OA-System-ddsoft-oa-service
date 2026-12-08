package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.infrastructure.workflow.engine.SignalEventService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Flowable 信号事件控制器。
 * <p>路径: /workflow/signal/**
 */
@Slf4j
@Tag(name = "信号事件管理", description = "Flowable 信号事件发送与订阅管理")
@RestController
@RequestMapping("/workflow/signal")
@RequiredArgsConstructor
@SaCheckLogin
public class SignalEventController {

    private final SignalEventService signalEventService;

    @Operation(summary = "发送信号事件（指定执行实例）")
    @PostMapping("/send")
    public R sendSignal(@RequestBody SignalSendDTO dto) {
        // 定向发信号属引擎管理动作，flow:signal:manage 未注册，内联管理员守卫
        assertSignalAdmin();
        try {
            Map<String, Object> result = signalEventService.sendSignal(
                    dto.getSignalName(),
                    dto.getExecutionId(),
                    dto.getVariables()
            );
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (RuntimeException e) {
            return R.fail("信号发送失败: " + e.getMessage());
        }
    }

    @Operation(summary = "全局广播信号事件")
    @PostMapping("/broadcast")
    public R broadcastSignal(@RequestBody SignalBroadcastDTO dto) {
        // 全局广播信号属引擎管理动作，内联管理员守卫
        assertSignalAdmin();
        try {
            Map<String, Object> result = signalEventService.sendSignalGlobal(
                    dto.getSignalName(),
                    dto.getVariables()
            );
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (RuntimeException e) {
            return R.fail("信号广播失败: " + e.getMessage());
        }
    }

    @Operation(summary = "查询所有信号订阅（按信号名模糊匹配，nameLike 可空）")
    @GetMapping("/subscriptions")
    public R listSubscriptions(@RequestParam(required = false) String nameLike) {
        return R.ok(signalEventService.listSignalSubscriptions(nameLike));
    }

    @Operation(summary = "按流程实例查询该实例的信号订阅")
    @GetMapping("/subscriptions/by-instance/{processInstanceId}")
    public R listByInstance(@PathVariable String processInstanceId) {
        try {
            List<Map<String, Object>> list = signalEventService.listSignalSubscriptionsByProcessInstance(processInstanceId);
            return R.ok(list);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @Operation(summary = "统计某信号订阅数")
    @GetMapping("/subscriptions/count/{signalName}")
    public R countSubscriptions(@PathVariable String signalName) {
        try {
            return R.ok(signalEventService.countSignalSubscriptions(signalName));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    private void assertSignalAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限发送引擎信号，请联系管理员");
        }
    }

    public static class SignalSendDTO {
        private String signalName;
        private String executionId;
        private Map<String, Object> variables;

        public String getSignalName() { return signalName; }
        public void setSignalName(String signalName) { this.signalName = signalName; }
        public String getExecutionId() { return executionId; }
        public void setExecutionId(String executionId) { this.executionId = executionId; }
        public Map<String, Object> getVariables() { return variables; }
        public void setVariables(Map<String, Object> variables) { this.variables = variables; }
    }

    public static class SignalBroadcastDTO {
        private String signalName;
        private Map<String, Object> variables;

        public String getSignalName() { return signalName; }
        public void setSignalName(String signalName) { this.signalName = signalName; }
        public Map<String, Object> getVariables() { return variables; }
        public void setVariables(Map<String, Object> variables) { this.variables = variables; }
    }
}
