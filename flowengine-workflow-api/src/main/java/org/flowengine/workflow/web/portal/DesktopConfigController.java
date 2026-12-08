package org.flowengine.workflow.web.portal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.portal.dto.DesktopConfigDTO;
import org.flowengine.workflow.application.portal.service.DesktopConfigApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 桌面配置控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/desktop")
@Tag(name = "桌面配置管理", description = "桌面快捷方式、组件布局、主题配置的增删改查")
@SaCheckLogin
public class DesktopConfigController {

    private final DesktopConfigApplicationService configService;

    /**
     * 获取桌面配置列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取配置列表", description = "获取用户指定类型的桌面配置列表")
    public R<List<DesktopConfigDTO>> getConfigs(
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "配置类型：1=快捷方式，2=组件布局，3=主题配置") @RequestParam Integer configType) {
        return R.ok(configService.getConfigs(userId, configType));
    }

    /**
     * 获取默认配置
     */
    @GetMapping("/default")
    @Operation(summary = "获取默认配置", description = "获取用户指定类型的默认配置")
    public R<DesktopConfigDTO> getDefaultConfig(
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "配置类型") @RequestParam Integer configType) {
        return R.ok(configService.getDefaultConfig(userId, configType));
    }

    /**
     * 获取公共配置
     */
    @GetMapping("/public")
    @Operation(summary = "获取公共配置", description = "获取公共桌面配置")
    public R<List<DesktopConfigDTO>> getPublicConfigs(
            @Parameter(description = "配置类型") @RequestParam Integer configType) {
        return R.ok(configService.getPublicConfigs(configType));
    }

    /**
     * 保存配置
     */
    @PostMapping
    @Operation(summary = "保存配置", description = "新增或更新桌面配置")
    public R<Long> saveConfig(
            @Parameter(description = "配置信息") @RequestBody DesktopConfigDTO dto) {
        String operator = "admin";
        Long id = configService.saveConfig(dto, operator);
        return R.ok(id);
    }

    /**
     * 删除配置
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除配置", description = "删除指定的桌面配置")
    public R<Void> deleteConfig(
            @Parameter(description = "配置ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        configService.deleteConfig(id, userId);
        return R.ok("success");
    }

    /**
     * 设置默认配置
     */
    @PutMapping("/{id}/default")
    @Operation(summary = "设置默认", description = "将指定配置设为默认")
    public R<Void> setDefault(
            @Parameter(description = "配置ID") @PathVariable Long id,
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "配置类型") @RequestParam Integer configType) {
        configService.setDefault(id, userId, configType);
        return R.ok("success");
    }
}
