package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessBackDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessCCDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessUrgeDTO;
import org.flowengine.workflow.application.workflow.service.ProcessOperationService;
import org.flowengine.workflow.config.ResilienceLimit;
import org.flowengine.workflow.application.workflow.vo.InstBackVO;
import org.flowengine.workflow.application.workflow.vo.InstCCVO;
import org.flowengine.workflow.application.workflow.vo.InstUrgeVO;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程实例操作控制器 - 退回、催办、抄送
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/operation")
@Tag(name = "流程实例操作", description = "流程退回、催办、抄送接口")
@SaCheckLogin
public class ProcessOperationController {

    private final ProcessOperationService processOperationService;

    /**
     * 退回
     * 限流配置:100?/S + 熔断
     */
    @PostMapping("/back")
    @Operation(summary = "退回流程", description = "将流程退回至上一步")
    @ResilienceLimit(name = "flowSubmitRateLimiter", circuitBreaker = true)
    public R<String> backProcess(@Validated @RequestBody ProcessBackDTO dto) {
        log.info("退回流程请求: instId={}", dto.getInstId());
        processOperationService.backProcess(dto);
        return new R<>(R.SUCCESS_CODE, "退回成功", "退回成功");
    }

    @GetMapping("/back/history")
    @Operation(summary = "获取退回记录", description = "获取流程的退回历史")
    @ResilienceLimit(name = "queryListRateLimiter", circuitBreaker = false)
    public R<List<InstBackVO>> getBackHistory(
            @Parameter(description = "实例ID") @RequestParam String instId) {
        return R.ok(processOperationService.getBackHistory(instId));
    }

    /**
     * 催办
     * 限流配置:100?/S + 熔断
     */
    @PostMapping("/urge")
    @Operation(summary = "催办流程", description = "催办待处理人处理流程")
    @ResilienceLimit(name = "flowSubmitRateLimiter", circuitBreaker = true)
    public R<String> urgeProcess(@Validated @RequestBody ProcessUrgeDTO dto) {
        log.info("催办流程请求: instId={}", dto.getInstId());
        processOperationService.urgeProcess(dto);
        return new R<>(R.SUCCESS_CODE, "催办成功", "催办成功");
    }

    @GetMapping("/urge/history")
    @Operation(summary = "获取催办记录", description = "获取流程的催办历史")
    @ResilienceLimit(name = "queryListRateLimiter", circuitBreaker = false)
    public R<List<InstUrgeVO>> getUrgeHistory(
            @Parameter(description = "实例ID") @RequestParam String instId) {
        return R.ok(processOperationService.getUrgeHistory(instId));
    }

    @GetMapping("/urge/my")
    @Operation(summary = "获取我的催办", description = "获取当前用户的催办记录")
    @ResilienceLimit(name = "queryListRateLimiter", circuitBreaker = false)
    public R<List<InstUrgeVO>> getMyUrge() {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("获取我的催办: userId={}", userId);
        return R.ok(processOperationService.getMyUrge(String.valueOf(userId)));
    }

    /**
     * 抄送
     * 限流配置:100?/S + 熔断
     */
    @PostMapping("/cc")
    @Operation(summary = "抄送流程", description = "将流程抄送给其他人")
    @ResilienceLimit(name = "flowSubmitRateLimiter", circuitBreaker = true)
    public R<String> ccProcess(@Validated @RequestBody ProcessCCDTO dto) {
        log.info("抄送流程请求: instId={}", dto.getInstId());
        processOperationService.ccProcess(dto);
        return new R<>(R.SUCCESS_CODE, "抄送成功", "抄送成功");
    }

    @GetMapping("/cc/my")
    @Operation(summary = "获取我的抄送", description = "获取当前用户的抄送列表")
    @ResilienceLimit(name = "queryListRateLimiter", circuitBreaker = false)
    public R<List<InstCCVO>> getMyCC() {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("获取我的抄送: userId={}", userId);
        return R.ok(processOperationService.getMyCC(String.valueOf(userId)));
    }
}
