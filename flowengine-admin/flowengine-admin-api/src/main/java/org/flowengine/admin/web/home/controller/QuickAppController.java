package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.QuickAppDTO;
import org.flowengine.admin.application.home.dto.SaveQuickAppRequest;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 快捷应用REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/app")
@Tag(name = "快捷应用", description = "快捷应用相关接口")
@SaCheckLogin
public class QuickAppController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取快捷应用列表
     */
    @GetMapping("/quick/list")
    @Operation(summary = "获取快捷应用列表", description = "获取当前用户的快捷应用列表")
    public R<List<QuickAppDTO>> getQuickAppList() {
        log.info("获取快捷应用列表");
        List<QuickAppDTO> apps = homeDashboardAppService.getQuickAppList();
        return R.ok(apps);
    }

    /**
     * 保存快捷应用配置
     */
    @PostMapping("/quick/save")
    @Operation(summary = "保存快捷应用配置", description = "保存用户选择的快捷应用配置")
    public R<Void> saveQuickAppConfig(@RequestBody @Valid SaveQuickAppRequest request) {
        log.info("保存快捷应用配置: appIds={}", request.getAppIds());
        boolean success = homeDashboardAppService.saveQuickAppConfig(request);
        return success ? R.ok("success") : R.fail("保存失败");
    }
}
