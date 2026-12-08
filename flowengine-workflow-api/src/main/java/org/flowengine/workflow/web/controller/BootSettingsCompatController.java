package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.definition.BootSettingsApplicationService;
import org.flowengine.workflow.application.definition.dto.BootSettingsDTO;
import org.flowengine.workflow.application.definition.dto.BootSettingsSaveRequest;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.springframework.web.bind.annotation.*;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 引导配置兼容控制器
 * <p>
 * 对齐 j 前端 /workflow/process/bootsettings/* 调用口径：
 * <ul>
 *   <li>GET    /workflow/process/bootsettings/findByFlowId?flowId=xxx</li>
 *   <li>POST   /workflow/process/bootsettings/saveBootsettings</li>
 *   <li>POST   /workflow/process/bootsettings/batchSave</li>
 *   <li>DELETE /workflow/process/bootsettings/{id}</li>
 * </ul>
 * 业务由 {@link BootSettingsApplicationService} 提供。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/process/bootsettings")
@Tag(name = "引导配置(前端兼容)", description = "兼容前端 /workflow/process/bootsettings/* 调用")
@SaCheckLogin
public class BootSettingsCompatController {

    private final BootSettingsApplicationService bootSettingsApplicationService;

    @GetMapping("/findByFlowId")
    @Operation(summary = "根据流程ID获取引导配置")
    public R<BootSettingsDTO> findByFlowId(@RequestParam String flowId) {
        return R.ok(bootSettingsApplicationService.findByFlowId(flowId));
    }

    @PostMapping("/saveBootsettings")
    @Operation(summary = "保存引导配置(新增或更新)")
    public R<SaveResult> saveBootsettings(@RequestBody BootSettingsSaveRequest request) {
        Long userId = currentUserId();
        // Service 在事务内做 UPSERT + 同事务内反查校验，任一不通过即抛 IllegalStateException 触发回滚
        // → 全局异常处理器映射为 R.fail(500, msg)。
        // Controller 正常返回即代表 result.saved===true。
        SaveResult result = bootSettingsApplicationService.saveBootSettings(request, userId);
        return R.ok(result);
    }

    @PostMapping("/batchSave")
    @Operation(summary = "批量保存引导步骤(兼容)")
    public R<SaveResult> batchSave(@RequestBody BootSettingsSaveRequest request) {
        Long userId = currentUserId();
        // Service 行为与 saveBootsettings 一致：注解仅保留以兼容历史调用方。
        SaveResult result = bootSettingsApplicationService.saveBootSettings(request, userId);
        return R.ok(result);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除引导步骤")
    public R<Void> delete(@PathVariable Long id) {
        bootSettingsApplicationService.deleteById(id);
        return R.ok("success");
    }

    private Long currentUserId() {
        try {
            String id = StpUtil.getLoginIdAsString();
            return id == null || id.isBlank() ? null : Long.parseLong(id);
        } catch (Exception e) {
            return null;
        }
    }
}
