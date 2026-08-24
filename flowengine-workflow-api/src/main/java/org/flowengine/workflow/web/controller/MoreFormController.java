package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.dto.MoreFormSaveRequest;
import org.flowengine.workflow.application.workflow.service.MoreFormApplicationService;
import org.flowengine.workflow.application.workflow.vo.MoreFormVO;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 关联表单（MoreForm）控制器。
 *
 * 对应旧oa-jees...系统 formdesign 模块的 WorkFlowInstController 中以下端点：
 * - POST /admin/workFlowInst/saveMoreFormData → saveMoreForm()
 * - GET  /admin/workFlowInst/getMoreFormData  → getMoreFormList()
 * - GET  /admin/workFlowInst/getMoreFormTabs → getMoreFormTabs()
 *
 * === 路径说明 ===
 * - 基路径改为 /workflow/more-form（避免与 InstStepFrontendController 的 /workflow/inststep 冲突）
 * - 兼容路径：/workflow/inststep/more-forms（通过前端 fetchSaveMoreFormData 调用）
 *
 * === 前端调用链 ===
 * 1. profile.moreForms → GET /workflow/more-form/list?instId=xxx
 * 2. FormDetail 打开时 → GET /workflow/more-form/list?procId=&stepId=
 * 3. FormDetail 保存时 → POST /workflow/more-form/save
 *
 * === 安全说明 ===
 * - 所有接口需要 workflow:moreForm:query 或 workflow:moreForm:add 权限
 * - 操作日志由前端 FormDetail 组件在保存成功后调用 fetchAddInstOperateLog 记录
 *
 * @author 2026-07-22 参照旧后端 srjeeping WorkFlowInstController 实现
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/more-form")
@Tag(name = "关联表单操作(前端)", description = "兼容旧系统 /admin/workFlowInst 接口，路径 /workflow/more-form")
public class MoreFormController {

    private final MoreFormApplicationService moreFormApplicationService;

    /**
     * 保存关联表单。
     *
     * 对应旧系统：POST /admin/workFlowInst/saveMoreFormData
     *
     * 前端调用：FormDetail.vue onSave() → fetchSaveMoreFormData()
     *
     * @param request 保存请求参数（flowId/id/flowStepId/flowInstId/formId/formVersion/formName/dataJson）
     * @return 保存结果 { id: xxx, changeInfo: "张三新增多页面：费用报销单" }
     */
    @PostMapping("/save")
    @Operation(summary = "保存关联表单", description = "记录流程实例与业务表单的关联关系（兼容旧接口 /admin/workFlowInst/saveMoreFormData）")
    @SaCheckPermission("workflow:moreForm:add")
    public R<Map<String, Object>> saveMoreForm(
            @Parameter(description = "关联表单保存请求参数") @Validated @RequestBody MoreFormSaveRequest request) {

        log.info("[MoreForm] 保存关联表单请求: flowId={}, instId={}, formId={}, formVersion={}",
                request.getFlowId(), request.getFlowInstId(), request.getFormId(), request.getFormVersion());

        try {
            // [HIGH] Issue#2 Fix: 显式校验 instId 不为空字符串
            if (!StringUtils.hasText(request.getFlowInstId())) {
                log.warn("[MoreForm] 保存失败-流程实例ID为空");
                return R.fail("流程实例ID不能为空");
            }

            MoreFormApplicationService.SaveMoreFormResult result = moreFormApplicationService.saveMoreForm(request);

            Map<String, Object> data = new HashMap<>();
            data.put("id", result.getId());
            data.put("changeInfo", result.getChangeInfo() != null ? result.getChangeInfo() : "");

            log.info("[MoreForm] 保存成功: changeInfo={}", result.getChangeInfo());
            return R.ok(data);

        } catch (IllegalArgumentException e) {
            log.warn("[MoreForm] 保存失败-参数异常: {}", e.getMessage());
            return R.fail(e.getMessage());

        } catch (Exception e) {
            log.error("[MoreForm] 保存失败-系统异常", e);
            return R.fail("保存关联表单失败：" + e.getMessage());
        }
    }

    /**
     * 获取关联表单列表（按实例ID）。
     *
     * 对应旧系统：POST /admin/workFlowInst/getMoreFormData
     *
     * 前端调用：detail.vue loadProfile() → profile.moreForms
     * 或 FormDetail.vue 初始化 → 获取该步骤的关联表单数据列表
     *
     * @param instId 流程实例ID（必须）
     * @param procId 流程定义ID（可选，用于更精确查询）
     * @param stepId 步骤定义Key（可选）
     * @return 关联表单列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取关联表单列表", description = "按流程实例ID查询关联表单（兼容旧接口 /admin/workFlowInst/getMoreFormData）")
    @SaCheckPermission("workflow:moreForm:query")
    public R<List<MoreFormVO>> getMoreFormList(
            @Parameter(description = "流程实例ID") @RequestParam(required = false) String instId,
            @Parameter(description = "流程定义ID（可选）") @RequestParam(required = false) String procId,
            @Parameter(description = "步骤定义Key（可选）") @RequestParam(required = false) String stepId) {

        log.info("[MoreForm] 查询关联表单: instId={}, procId={}, stepId={}", instId, procId, stepId);

        try {
            List<MoreFormVO> list;

            // [HIGH] Issue#2 Fix: 显式校验 instId
            if (StringUtils.hasText(instId)) {
                list = moreFormApplicationService.getMoreFormListByInstId(instId);
            } else if (StringUtils.hasText(procId) && StringUtils.hasText(stepId)) {
                // 优先按 procId+stepId 查询（更精确）
                list = moreFormApplicationService.getMoreFormListByProcIdAndStepId(procId, stepId);
            } else {
                // instId/procId/stepId 都没有，参数不合法
                log.warn("[MoreForm] 查询失败-参数不完整: instId={}, procId={}, stepId={}", instId, procId, stepId);
                return R.fail("流程实例ID或流程定义ID+步骤ID不能同时为空");
            }

            log.info("[MoreForm] 查询成功: count={}", list != null ? list.size() : 0);
            return R.ok(list);

        } catch (Exception e) {
            log.error("[MoreForm] 查询失败: instId={}", instId, e);
            return R.fail("查询关联表单失败：" + e.getMessage());
        }
    }

    /**
     * 获取关联表单 Tab 列表。
     *
     * 对应旧系统：GET /admin/workFlowInst/getMoreFormTabs
     *
     * 与 getMoreFormList 的区别：
     * - getMoreFormList: 返回完整 MoreFormVO（含 id/formId/formVersion 等）
     * - getMoreFormTabs: 返回简化列表（仅 formId/formName/formVersion，用于渲染 Tab）
     *
     * 前端调用：detail.vue profile.moreForms → Tab 列表渲染
     *
     * @param flowId 流程定义ID
     * @param flowStepId 步骤定义Key
     * @param instId 流程实例ID
     * @return Tab 信息列表
     */
    @GetMapping("/tabs")
    @Operation(summary = "获取关联表单Tab列表", description = "获取关联表单的Tab标签页信息（兼容旧接口 /admin/workFlowInst/getMoreFormTabs）")
    @SaCheckPermission("workflow:moreForm:query")
    public R<List<MoreFormVO>> getMoreFormTabs(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String flowId,
            @Parameter(description = "步骤定义Key") @RequestParam(required = false) String flowStepId,
            @Parameter(description = "流程实例ID") @RequestParam(required = false) String instId) {

        log.info("[MoreForm] 获取关联表单Tab: flowId={}, flowStepId={}, instId={}", flowId, flowStepId, instId);

        try {
            List<MoreFormVO> list;

            // [MEDIUM] Issue#8 Fix: 使用 StringUtils.hasText() 统一风格
            if (StringUtils.hasText(instId)) {
                list = moreFormApplicationService.getMoreFormListByInstId(instId);
            } else if (StringUtils.hasText(flowId) && StringUtils.hasText(flowStepId)) {
                list = moreFormApplicationService.getMoreFormListByProcIdAndStepId(flowId, flowStepId);
            } else {
                return R.ok(List.of());
            }

            log.info("[MoreForm] Tab列表查询成功: count={}", list != null ? list.size() : 0);
            return R.ok(list);

        } catch (Exception e) {
            log.error("[MoreForm] Tab列表查询失败", e);
            return R.fail("获取关联表单Tab失败：" + e.getMessage());
        }
    }
}
