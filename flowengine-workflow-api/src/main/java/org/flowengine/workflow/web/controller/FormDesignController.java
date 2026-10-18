package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.form.dto.*;
import org.flowengine.workflow.application.form.dto.FormDesignSaveRequest;
import org.flowengine.workflow.application.form.dto.FormImportRequest;
import org.flowengine.workflow.application.form.service.FormDesignApplicationService;
import org.flowengine.workflow.application.workflow.service.WorkflowFormRuntimeApplicationService;
import org.flowengine.workflow.domain.model.value.WorkflowPageResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 表单设计器Controller
 *
 * API前缀: /flow/form
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController("workflowFormDesignController")
@RequestMapping({"/flow/form", "/workflow/workflow/form"})
@RequiredArgsConstructor
@Tag(name = "表单设计器", description = "表单设计器相关接口")
@SaCheckLogin
public class FormDesignController {

    private final FormDesignApplicationService formDesignApplicationService;
    private final WorkflowFormRuntimeApplicationService workflowFormRuntimeApplicationService;

    /**
     * 获取表单列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取表单列表", description = "分页获取表单设计列表")
    public R<PageResult<FormDesignDTO>> list(
            @Parameter(description = "表单名称") @RequestParam(required = false) String name,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer size) {
        // P1-6：应用层已改返回领域分页值对象，Controller 出口统一转成通用 PageResult，响应体结构不变。
        WorkflowPageResult<FormDesignDTO> pageResult = formDesignApplicationService.list(name, status, page, size);
        return R.ok(PageResult.of(
                pageResult.getRows(),
                pageResult.getTotal(),
                pageResult.getPageNum(),
                pageResult.getPageSize()
        ));
    }

    /**
     * 获取表单详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取表单详情", description = "根据ID获取表单详细信息")
    public R<FormDesignDTO> getById(
            @Parameter(description = "表单ID") @PathVariable Long id) {
        return R.ok(formDesignApplicationService.getById(id));
    }

    /**
     * 获取表单JSON
     */
    @GetMapping("/{id}/json")
    @Operation(summary = "获取表单JSON", description = "获取表单设计的JSON配置")
    public R<String> getFormJson(
            @Parameter(description = "表单ID") @PathVariable Long id) {
        String json = formDesignApplicationService.getFormJson(id);
        return new R<>(R.SUCCESS_CODE, "success", json);
    }

    /**
     * 保存表单
     */
    @PostMapping("/save")
    @Operation(summary = "保存表单", description = "保存或更新表单设计")
    @SaCheckPermission("workflow:form:edit")
    public R<Long> save(@Validated @RequestBody FormDesignSaveRequest request) {
        return R.ok(formDesignApplicationService.save(request));
    }

    /**
     * 保存新版本
     */
    @PostMapping("/saveVersion")
    @Operation(summary = "保存新版本", description = "保存为新版本")
    @SaCheckPermission("workflow:form:edit")
    public R<Long> saveVersion(@Validated @RequestBody FormDesignSaveRequest request) {
        return R.ok(formDesignApplicationService.saveVersion(request));
    }

    /**
     * 删除表单
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除表单", description = "删除指定的表单")
    @SaCheckPermission("workflow:form:edit")
    public R<Void> delete(
            @Parameter(description = "表单ID") @PathVariable Long id) {
        formDesignApplicationService.delete(id);
        return R.ok();
    }

    /**
     * 部署表单
     */
    @PostMapping("/{id}/deploy")
    @Operation(summary = "部署表单", description = "部署表单使其可用于流程")
    @SaCheckPermission("workflow:form:edit")
    public R<Void> deploy(
            @Parameter(description = "表单ID") @PathVariable Long id) {
        formDesignApplicationService.deploy(id);
        return R.ok();
    }

    /**
     * 获取版本历史
     */
    @GetMapping("/{id}/versions")
    @Operation(summary = "获取版本历史", description = "获取表单的历史版本列表")
    public R<List<FormVersionDTO>> getVersions(
            @Parameter(description = "表单ID") @PathVariable Long id) {
        return R.ok(formDesignApplicationService.getVersions(id));
    }

    /**
     * 导入表单
     */
    @PostMapping("/import")
    @Operation(summary = "导入表单", description = "从JSON导入表单设计")
    @SaCheckPermission("workflow:form:edit")
    public R<Long> importForm(@Validated @RequestBody FormImportRequest request) {
        return R.ok(formDesignApplicationService.importForm(request));
    }

    /**
     * 获取已部署表单列表
     */
    @GetMapping("/deployed")
    @Operation(summary = "获取已部署表单列表", description = "获取所有已部署的表单供流程选择")
    public R<List<FormDesignDTO>> getDeployedList() {
        return R.ok(formDesignApplicationService.getDeployedList());
    }

    /**
     * 获取所有表单编码
     */
    @GetMapping("/codes")
    @Operation(summary = "获取所有表单编码", description = "获取所有表单编码用于流程选择")
    public R<List<FormCodeDTO>> getAllCodes() {
        return R.ok(formDesignApplicationService.getAllCodes());
    }

    /**
     * 导出表单 JSON
     */
    @GetMapping("/{id}/export")
    @Operation(summary = "导出表单JSON", description = "导出表单设计为JSON文件")
    public R<String> exportForm(
            @Parameter(description = "表单ID") @PathVariable Long id) {
        String json = formDesignApplicationService.exportForm(id);
        if (json == null) {
            return R.fail("表单不存在");
        }
        return new R<>(R.SUCCESS_CODE, "success", json);
    }

    /**
     * 检查编码唯一性
     */
    @GetMapping("/checkCode")
    @Operation(summary = "检查编码唯一性", description = "检查表单编码是否已存在")
    public R<Boolean> checkCode(
            @Parameter(description = "表单编码") @RequestParam String code,
            @Parameter(description = "排除的表单ID") @RequestParam(required = false) Long excludeId) {
        return R.ok(formDesignApplicationService.checkCodeUnique(code, excludeId));
    }

    /**
     * 预览表单
     */
    @GetMapping("/preview/{id}")
    @Operation(summary = "预览表单", description = "预览表单渲染效果")
    public R<String> preview(
            @Parameter(description = "表单ID") @PathVariable Long id,
            @Parameter(description = "模式：add/edit/view") @RequestParam(defaultValue = "edit") String mode) {
        String json = formDesignApplicationService.preview(id, mode);
        if (json == null) {
            return R.fail("表单不存在");
        }
        return new R<>(R.SUCCESS_CODE, "success", json);
    }

    @GetMapping("/render/{id}")
    @Operation(summary = "表单渲染(兼容)", description = "返回表单schema和只读模式")
    public R<java.util.Map<String, Object>> render(
            @PathVariable Long id,
            @RequestParam(required = false, defaultValue = "edit") String mode,
            @RequestParam(required = false) Boolean readonly) {
        return renderById(id, mode, readonly);
    }

    @GetMapping("/render")
    @Operation(summary = "表单渲染(兼容参数入口)")
    public R<java.util.Map<String, Object>> renderByParam(
            @RequestParam(required = false) Long formId,
            @RequestParam(required = false) Long id,
            @RequestParam(required = false, defaultValue = "edit") String mode,
            @RequestParam(required = false) Boolean readonly,
            @RequestParam(required = false) String instId,
            @RequestParam(required = false) String stepId) {
        Long resolvedId = formId != null ? formId : id;
        if (resolvedId == null) {
            return R.fail("表单ID不能为空");
        }
        return renderByRuntime(resolvedId, mode, readonly, instId, stepId);
    }

    private R<java.util.Map<String, Object>> renderById(Long id, String mode, Boolean readonly) {
        return renderByRuntime(id, mode, readonly, null, null);
    }

    private R<java.util.Map<String, Object>> renderByRuntime(Long id, String mode, Boolean readonly, String instId, String stepId) {
        String json = formDesignApplicationService.preview(id, mode);
        if (json == null) {
            return R.fail("表单不存在");
        }
        return R.ok(workflowFormRuntimeApplicationService.buildRuntimePayload(id, mode, readonly, instId, stepId, json));
    }

    @GetMapping("/schema/{id}")
    @Operation(summary = "获取表单schema(兼容)")
    public R<java.util.Map<String, Object>> schema(@PathVariable Long id) {
        String json = formDesignApplicationService.getFormJson(id);
        return R.ok(workflowFormRuntimeApplicationService.loadSchemaPayload(id, json));
    }

    @PostMapping("/data/save")
    @Operation(summary = "保存表单数据(兼容)")
    public R<java.util.Map<String, Object>> saveFormData(@RequestBody java.util.Map<String, Object> data) {
        try {
            return R.ok(workflowFormRuntimeApplicationService.saveRuntimeData(data));
        } catch (org.flowengine.workflow.domain.service.WorkflowBusinessException e) {
            return R.fail(e.getMessage());
        }
    }
}
