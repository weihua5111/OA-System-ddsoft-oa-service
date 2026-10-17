package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.dto.StepSettingDiffResponse;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveRequest;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveResponse;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepSettingCommandApplicationService;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepSettingDiffService;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

/**
 * 步骤配置写入控制器 —— PR #2（save + diff）。
 *
 * <p>路径前缀与 PR #1 保持一致：{@code /workflow/step/setting}。
 *
 * <p>端点：
 * <ul>
 *   <li>{@code POST /save}  —— 批量保存，必须带 {@code If-Match} 头</li>
 *   <li>{@code GET  /diff}  —— 字段级 diff（保存前冲突检测）</li>
 * </ul>
 *
 * <p>与 PR #1 的关系：
 * <ul>
 *   <li>写入与读取走同一张表（{@code fe_wf_step_setting}）</li>
 *   <li>写后 etag 由 PR #1 的 {@code buildEtag} 派生</li>
 *   <li>若发现 etag 冲突，前端走 {@code /diff} 合并后重新调 {@code /save}</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/step/setting")
@Tag(name = "步骤配置写入（前端）", description = "save / diff；读取见 query 控制器")
public class StepSettingCommandController {

    private final StepSettingCommandApplicationService commandService;
    private final StepSettingDiffService diffService;

    /**
     * 批量保存步骤配置。
     *
     * <p>请求头：
     * <ul>
     *   <li>{@code If-Match: "<modelEtag>"} —— 乐观锁；不匹配返回 412</li>
     *   <li>首次保存传 {@code If-Match: *}（无条件写入）</li>
     * </ul>
     *
     * <p>错误码：
     * <ul>
     *   <li>400 BPMN_STEP_NOT_FOUND —— stepId 不在 BPMN 中（前端校验失败）</li>
     *   <li>404 PROC_VERSION_NOT_FOUND —— model / procVersion 不存在</li>
     *   <li>409 PROC_VERSION_FROZEN —— 该版本已发布/归档，不可编辑</li>
     *   <li>412 ETAG_MISMATCH —— model etag 不一致，前端走 /diff</li>
     * </ul>
     */
    @PostMapping("/save")
    @Operation(summary = "批量保存步骤配置",
               description = "必须传 If-Match 头；etag 不匹配返回 412，前端走 /diff 合并")
    public R<StepSettingSaveResponse> save(
            @Parameter(description = "乐观锁 token；首保存传 *", required = true)
            @RequestHeader(value = "If-Match", required = false) String ifMatch,
            @Valid @RequestBody StepSettingSaveRequest request) {

        log.info("[StepSetting/save] >>> 接收到的原始请求: modelId={}, procVersion={}, procId={}, stepsCount={}, request={}",
                request.getModelId(), request.getProcVersion(), request.getProcId(),
                request.getSteps() == null ? 0 : request.getSteps().size(),
                request);

        if (!StringUtils.hasText(ifMatch)) {
            // 没传 If-Match → 拒绝（强制要求乐观锁）
            log.warn("[StepSetting/save] 缺 If-Match 头, modelId={}", request.getModelId());
            return R.fail(400, "必须传 If-Match 头（乐观锁），首次保存可传 *");
        }

        log.info("[StepSetting/save] modelId={}, procVersion={}, steps={}, If-Match={}",
                request.getModelId(), request.getProcVersion(),
                request.getSteps() == null ? 0 : request.getSteps().size(),
                ifMatch);

        return R.ok(commandService.save(request, ifMatch));
    }

    /**
     * 字段级 diff（保存前冲突检测）。
     *
     * <p>前端流程：
     * <ol>
     *   <li>save 收到 412 → 调 /diff 拿字段级 patches</li>
     *   <li>UI 展示"哪些字段你改了、服务端已变"，让用户三选一</li>
     *   <li>合并后用新 etag 调 /save</li>
     * </ol>
     *
     * <p>URL：{@code GET /workflow/step/setting/diff?modelId=42&stepId=Activity_0abc&clientEtag="..."&clientJson=...}
     */
    @GetMapping("/diff")
    @Operation(summary = "字段级 diff",
               description = "返回服务端当前与客户端已知状态的字段差异。前端据此做合并提示。")
    public R<StepSettingDiffResponse> diff(
            @Parameter(description = "流程模型 ID", required = true) @RequestParam String modelId,
            @Parameter(description = "BPMN 节点 ID", required = true) @RequestParam String stepId,
            // 20261016-chenweihua：补版本参数。不传时后端取「该 step 任意版本里最新的那条」，
            // 编辑器编辑 V1 却拿 V8 来比，合并结果会把 V8 的值写进 V1。
            @Parameter(description = "业务版本号（可选；强烈建议传，否则 diff 会跨版本比对）")
            @RequestParam(required = false) Integer procVersion,
            @Parameter(description = "客户端上次已知 etag（仅展示）") @RequestParam(required = false) String clientEtag,
            @Parameter(description = "客户端上次已知的服务端状态 JSON 字符串")
            @RequestParam(required = false) String clientJson) {
        log.info("[StepSetting/diff] modelId={}, procVersion={}, stepId={}, clientEtag={}",
                modelId, procVersion, stepId, clientEtag);
        return R.ok(diffService.diff(modelId, procVersion, stepId, clientEtag, clientJson));
    }
}