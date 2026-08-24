package org.flowengine.workflow.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.FormMacroApplicationService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 表单宏控制器
 * API前缀: /workflow/form/macro
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/form/macro")
@Tag(name = "表单宏管理", description = "表单宏组件相关接口")
public class FormMacroController {

    private final FormMacroApplicationService formMacroApplicationService;

    /**
     * 获取宏列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取宏列表", description = "获取所有可用的表单宏组件")
    public R<List<Map<String, Object>>> list() {
        log.info("获取宏列表");
        return R.ok(formMacroApplicationService.getMacroList());
    }

    /**
     * 获取宏详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取宏详情", description = "获取指定宏组件的详细信息")
    public R<Map<String, Object>> getMacro(
            @Parameter(description = "宏ID") @PathVariable String id) {
        log.info("获取宏详情: id={}", id);
        return R.ok(formMacroApplicationService.getMacro(id));
    }

    /**
     * 保存宏
     */
    @PostMapping("/")
    @Operation(summary = "保存宏", description = "保存新的表单宏组件")
    @SaCheckPermission("workflow:form:macro:edit")
    @Validated
    public R<Void> saveMacro(@RequestBody Map<String, Object> macro) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("保存宏: userId={}", userId);
        formMacroApplicationService.saveMacro(macro, userId);
        return R.ok();
    }

    /**
     * 更新宏
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新宏", description = "更新指定的表单宏组件")
    @SaCheckPermission("workflow:form:macro:edit")
    @Validated
    public R<Void> updateMacro(
            @Parameter(description = "宏ID") @PathVariable String id,
            @RequestBody Map<String, Object> macro) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("更新宏: id={}, userId={}", id, userId);
        formMacroApplicationService.updateMacro(id, macro, userId);
        return R.ok();
    }

    /**
     * 删除宏
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除宏", description = "删除指定的表单宏组件")
    @SaCheckPermission("workflow:form:macro:remove")
    public R<Void> deleteMacro(
            @Parameter(description = "宏ID") @PathVariable String id) {
        String userId = StpUtil.getLoginIdAsString();
        log.info("删除宏: id={}, userId={}", id, userId);
        formMacroApplicationService.deleteMacro(id, userId);
        return R.ok();
    }

    /**
     * 预览宏
     */
    @GetMapping("/preview/{id}")
    @Operation(summary = "预览宏", description = "预览指定宏组件的渲染效果")
    public R<Map<String, Object>> previewMacro(
            @Parameter(description = "宏ID") @PathVariable String id,
            @Parameter(description = "数据") @RequestParam(required = false) String data) {
        log.info("预览宏: id={}", id);
        return R.ok(formMacroApplicationService.previewMacro(id, data));
    }

    /**
     * 测试宏
     */
    @PostMapping("/test")
    @Operation(summary = "测试宏", description = "测试表单宏组件的渲染结果")
    @SaCheckPermission("workflow:form:macro:query")
    @Validated
    public R<Map<String, Object>> testMacro(@RequestBody Map<String, Object> macro) {
        log.info("测试宏");
        return R.ok(formMacroApplicationService.testMacro(macro));
    }
}
