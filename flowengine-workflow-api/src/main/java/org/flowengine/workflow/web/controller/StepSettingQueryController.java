package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.dto.StepSettingBatchGetRequest;
import org.flowengine.workflow.application.workflow.dto.StepSettingBatchGetResponse;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepSettingQueryApplicationService;
import org.flowengine.workflow.application.workflow.vo.StepSettingVO;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 步骤配置查询控制器 —— PR #1（只读端点，零风险）。
 *
 * <p>路径统一前缀：{@code /workflow/step/setting}，对齐前端
 * {@code service/api/workflow/index.ts} 已有的 URL。
 *
 * <p>端点清单：
 * <ul>
 *   <li>{@code GET  /get}            —— 单 step 配置（缺失 → 空 VO）</li>
 *   <li>{@code POST /batch-get}      —— 批量加载（缺失 → 列入 emptyStepIds）</li>
 *   <li>{@code GET  /last-updated}   —— 轮询变更检测（毫秒时间戳）</li>
 *   <li>{@code GET  /active-step-ids} —— 列出已配置的 stepId（前端 diff 用）</li>
 * </ul>
 *
 * <p>写入端点（save / diff）见 PR #2。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/step/setting")
@Tag(name = "步骤配置查询（前端）", description = "GET / batch-get / last-updated / active-step-ids；写入见 save 控制器")
public class StepSettingQueryController {

    private final StepSettingQueryApplicationService queryService;

    /**
     * 单 step 配置查询。
     *
     * <p>URL 与前端 {@code fetchGetStepSetting} 完全一致：
     * <pre>GET /workflow/step/setting/get?modelId=42&stepId=Activity_0abc&procVersion=8&tab=basic</pre>
     *
     * <p>20260805-P0-fix：必须传 procVersion，按 (modelId, procVersion, stepId) 三元组精确读取。
     * 历史代码缺 procVersion 走 findLatest(modelId, stepId) 会跨版本"读错"——同一 stepId 在不同版本
     * 配置不一样时（如 v3 还没配置、v4 已配置），前端打开 v3 看到的是 v4 的数据，误覆盖丢失。
     *
     * <p>20261105-chenweihua：未命中返回 200 + 空 VO，与 batch-get 的 emptyStepIds 同口径；
     * 「配置行不存在」是编辑器的正常初始态，不能让懒加载 Tab 因 404 中断。
     */
    @GetMapping("/get")
    @Operation(summary = "获取单个 step 配置",
               description = "按 (modelId, procVersion, stepId) 三元组查询；未配置返回空 VO（HTTP 200）。")
    public R<StepSettingVO> getOne(
            @Parameter(description = "流程模型 ID", required = true)
            @RequestParam String modelId,
            @Parameter(description = "业务版本号", required = true)
            @RequestParam Integer procVersion,
            @Parameter(description = "BPMN 节点 ID", required = true)
            @RequestParam String stepId,
            @Parameter(description = "Tab 名称（懒加载：basic/button/user/form/attach/...；空=全量）")
            @RequestParam(required = false) String tab) {
        requireParam(modelId, "modelId");
        requireParam(stepId, "stepId");
        if (procVersion == null || procVersion < 1) {
            throw WorkflowBusinessException.bpmnStepNotFound("参数 procVersion 不能为空且必须 >= 1");
        }
        log.info("[StepSetting/get] modelId={}, procVersion={}, stepId={}, tab={}",
                modelId, procVersion, stepId, tab);
        return R.ok(queryService.getOne(modelId, procVersion, stepId, tab));
    }

    /**
     * 批量加载 step 配置。
     *
     * <p>URL 与前端 {@code fetchBatchGetStepSettings} 完全一致：
     * <pre>POST /workflow/step/setting/batch-get</pre>
     *
     * <p>请求体：{@code { "modelId": "42", "stepIds": [...], "procVersion": 8 }}
     * <p>响应：
     * <ul>
     *   <li>{@code items}：已配置的 step 配置列表</li>
     *   <li>{@code emptyStepIds}：BPMN 节点存在但未配置的 stepId（前端按需提示）</li>
     *   <li>{@code latestUpdatedAt}：本批数据中最大 updateTime（毫秒）</li>
     * </ul>
     *
     * <p>HTTP 永远 200；"未配置"语义由 {@code emptyStepIds} 表达，不是错误。
     */
    @PostMapping("/batch-get")
    @Operation(summary = "批量加载 step 配置",
               description = "modelId 必填；stepIds 空 = 加载该 model 全部。procVersion 指定版本号获取配置。")
    public R<StepSettingBatchGetResponse> batchGet(@Valid @RequestBody StepSettingBatchGetRequest request) {
        log.info("[StepSetting/batch-get] modelId={}, stepIdCount={}, procVersion={}",
                request.getModelId(),
                request.getStepIds() == null ? 0 : request.getStepIds().size(),
                request.getProcVersion());
        return R.ok(queryService.getBatch(request.getModelId(), request.getStepIds(), request.getProcVersion()));
    }

    /**
     * 轮询接口：返回 model 维度最近更新时间（毫秒）。
     *
     * <p>URL 与前端 {@code fetchStepSettingLastUpdated} 完全一致：
     * <pre>GET /workflow/step/setting/last-updated?modelId=42&amp;procVersion=8</pre>
     *
     * <p>前端用此值做缓存失效检测：发现变化 → 重新拉 batch-get。
     * 替代旧的 long-polling 方案（详见 docs/step-setting-remediation.md §3.4）。
     *
     * <p>2026-10-05-chenweihua（审计 §9.3 C3）：新增可选 {@code procVersion}。
     * 传入时按"该版本"精确聚合，避免跨版本编辑误触发其他版本页面的刷新；
     * 不传时保持原跨版本行为（向后兼容，老前端不受影响）。
     */
    @GetMapping("/last-updated")
    @Operation(summary = "最近更新时间（毫秒时间戳）",
               description = "跨 step 取 MAX(update_time)。传 procVersion 则按版本精确聚合，不传则跨版本。modelId 空/无数据 → 返回 0。")
    public R<Map<String, Object>> lastUpdated(
            @Parameter(description = "流程模型 ID")
            @RequestParam(required = false) String modelId,
            @Parameter(description = "业务版本号（可选；建议传，做到按版本精确检测）")
            @RequestParam(required = false) Integer procVersion) {
        long ts = queryService.lastUpdated(modelId, procVersion);
        Map<String, Object> data = new HashMap<>(2);
        data.put("modelId", modelId == null ? "" : modelId);
        data.put("lastUpdated", ts);
        return R.ok(data);
    }

    /**
     * 列出 model 下所有已配置的 stepId（去重，按 stepId 升序）。
     *
     * <p>用途：前端把 BPMN 节点 ID 集合与本接口结果做 diff，得到"已配置 / 未配置"分类，
     * 用于编辑器左侧树渲染。{@code GET /workflow/step/setting/active-step-ids?modelId=42}</p>
     *
     * <p>20261016-chenweihua：补 {@code procVersion}。
     * 原实现 SQL 里硬编码 {@code MAX(proc_version)}，返回的是「该 model 任意版本里配过的 stepId 并集」。
     * 但 fe_wf_step_setting_legacy 的唯一键是 (model_id, proc_version, step_id)——
     * 不同版本可以有不同 step 集合。编辑器打开 V1 时拿到 V8 的 stepId 并集，
     * 就会把 V1 根本没配的步骤标成"已配置"，改图时按这个结果生成保存载荷，
     * 直接把别的版本的配置写过来——正是产品第 5 条禁止的跨版本串配置。</p>
     */
    @GetMapping("/active-step-ids")
    @Operation(summary = "列出已配置的 stepId（用于前端 diff）",
               description = "modelId 必填；建议同时传 procVersion，否则返回该 model 全部版本的 stepId 并集。")
    public R<List<String>> activeStepIds(
            @Parameter(description = "流程模型 ID", required = true)
            @RequestParam String modelId,
            @Parameter(description = "业务版本号（可选；强烈建议传，否则会跨版本聚合）")
            @RequestParam(required = false) Integer procVersion) {
        requireParam(modelId, "modelId");
        return R.ok(queryService.listActiveStepIds(modelId, procVersion));
    }

    // ================ 参数校验辅助 ================

    private static void requireParam(String value, String name) {
        if (!StringUtils.hasText(value)) {
            throw WorkflowBusinessException.bpmnStepNotFound("参数 " + name + " 不能为空");
        }
    }
}