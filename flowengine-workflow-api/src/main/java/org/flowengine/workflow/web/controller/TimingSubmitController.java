package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.TimingSubmitApiService;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitRequest;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitResponse;
import org.flowengine.workflow.application.workflow.dto.SaveDraftCallbackDTO;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.vo.TimingSubmitPageVO;
import org.flowengine.workflow.application.workflow.vo.TimingSubmitStatusVO;
import org.springframework.web.bind.annotation.*;

/**
 * 定时提交控制器
 *
 * <p>提供定时提交的 REST API 接口。
 *
 * <p>接口列表:
 * <ul>
 *   <li>POST /api/workflow/instance/{instanceId}/timing-submit - 设置定时提交</li>
 *   <li>DELETE /api/workflow/instance/{instanceId}/timing-submit - 取消定时提交</li>
 *   <li>DELETE /api/workflow/task/{taskId}/timing-submit - 取消定时提交（按任务ID）</li>
 *   <li>GET /api/workflow/instance/{instanceId}/timing-submit - 获取定时提交状态</li>
 *   <li>GET /api/workflow/task/{taskId}/timing-submit - 获取定时提交状态（按任务ID）</li>
 *   <li>GET /api/workflow/timing-submit/my - 获取当前用户的定时提交列表</li>
 * </ul>
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow")
@Tag(name = "定时提交管理", description = "流程定时提交相关接口")
public class TimingSubmitController {

    /** 20260723-共享 ObjectMapper：用于校验 draftData 合法性 */
    private static final ObjectMapper SHARED_OBJECT_MAPPER = new ObjectMapper();

    private final TimingSubmitApiService timingSubmitApiService;
    /** 20260723-简化：直接调 ProcessInstanceApplicationService（内部已含表单数据持久化），不再使用 ManagementService */
    private final ProcessInstanceApplicationService processInstanceApplicationService;

    // ============================================================
    // 20260721-新增：补全前端 detail.vue 调用的缺失接口
    // ============================================================

    /**
     * POST /workflow/saveDraftCallback
     * 【对齐】前端 detail.vue 的 savedraftSetTimeOut 每 10 秒调用一次
     * 【功能】把当前流程实例的草稿表单数据持久化到 Flowable 流程变量（draft_xxx）。
     *
     * 设计要点：
     * - 后端直接接 SaveDraftCallbackDTO，去掉 DraftSaveRequest → SaveDraftCallbackDTO 的冗余转换层。
     * - 异常不再吞掉，打印完整 stack，前端能看到真实错误。
     * - 后端必须确保 draftData 是合法 JSON（如果不是，要提示前端修复）。
     */
    @PostMapping("/saveDraftCallback")
    @Operation(summary = "草稿保存回调", description = "前端自动暂存/手动暂存回调，持久化草稿数据")
    public R<Void> saveDraftCallback(@RequestBody SaveDraftCallbackDTO dto) {
        log.info("草稿保存: instId={}, draftDataLen={}, autoSave={}",
                dto.getInstId(),
                dto.getDraftData() == null ? 0 : dto.getDraftData().length(),
                dto.getAutoSave());

        // draftData 后端要 JSON.parse，合法性必须在调用前保证（双重防护）
        if (dto.getDraftData() != null && !dto.getDraftData().isBlank()) {
            try {
                SHARED_OBJECT_MAPPER.readTree(dto.getDraftData());
            } catch (Exception parseErr) {
                log.warn("[saveDraftCallback] draftData 不是合法 JSON, instId={}, err={}",
                        dto.getInstId(), parseErr.getMessage());
                return R.fail("draftData 不是合法 JSON: " + parseErr.getMessage());
            }
        }

        var result = processInstanceApplicationService.saveDraftCallback(dto);
        if (result == null || !result.getSuccess()) {
            return R.fail(result != null ? result.getMessage() : "草稿保存失败");
        }
        return R.ok();
    }

    @PostMapping("/instance/{instanceId}/timing-submit")
    @Operation(summary = "设置定时提交", description = "为指定的流程实例设置定时提交")
    @SaCheckPermission("workflow:timing-submit:add")
    public R<TimingSubmitResponse> setTimingSubmit(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId,
            @Valid @RequestBody TimingSubmitRequest request) {
        var result = timingSubmitApiService.setTimingSubmit(instanceId, request);
        if (!result.success()) {
            return R.fail(result.message());
        }
        return R.ok(result);
    }

    @DeleteMapping("/instance/{instanceId}/timing-submit")
    @Operation(summary = "取消定时提交", description = "取消指定实例的定时提交")
    @SaCheckPermission("workflow:timing-submit:del")
    public R<TimingSubmitResponse> cancelTimingSubmit(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        var result = timingSubmitApiService.cancelTimingSubmit(instanceId, userId);
        return R.ok(result);
    }

    @DeleteMapping("/task/{taskId}/timing-submit")
    @Operation(summary = "取消定时提交", description = "取消指定任务的定时提交")
    @SaCheckPermission("workflow:timing-submit:del")
    public R<TimingSubmitResponse> cancelTimingSubmitByTask(
            @Parameter(description = "任务ID") @PathVariable String taskId,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        var result = timingSubmitApiService.cancelTimingSubmitByTaskId(taskId, userId);
        if (!result.success()) {
            return R.fail(result.message());
        }
        return R.ok(result);
    }

    @GetMapping("/instance/{instanceId}/timing-submit")
    @Operation(summary = "获取定时提交状态", description = "获取指定实例的定时提交状态")
    @SaCheckPermission("workflow:timing-submit:query")
    public R<TimingSubmitStatusVO> getTimingSubmitStatus(
            @Parameter(description = "流程实例ID") @PathVariable String instanceId) {
        var status = timingSubmitApiService.getTimingSubmitStatus(instanceId);
        return R.ok(status);
    }

    @GetMapping("/task/{taskId}/timing-submit")
    @Operation(summary = "获取定时提交状态", description = "获取指定任务的定时提交状态")
    @SaCheckPermission("workflow:timing-submit:query")
    public R<TimingSubmitStatusVO> getTimingSubmitStatusByTask(
            @Parameter(description = "任务ID") @PathVariable String taskId) {
        var status = timingSubmitApiService.getTimingSubmitStatusByTaskId(taskId);
        return R.ok(status);
    }

    @GetMapping("/timing-submit/my")
    @Operation(summary = "获取我的定时提交列表", description = "获取当前用户的定时提交列表")
    @SaCheckPermission("workflow:timing-submit:query")
    public R<TimingSubmitPageVO> getMyTimingSubmitList(
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "20") int pageSize) {
        var result = timingSubmitApiService.getMyTimingSubmitList(userId, pageNum, pageSize);
        return R.ok(result);
    }
}
