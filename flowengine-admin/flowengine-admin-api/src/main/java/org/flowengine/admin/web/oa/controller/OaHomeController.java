package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.admin.application.oa.project.service.OaHomeAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * OA首页面板REST API
 *
 */
@Slf4j
@RestController("feOaHomeController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/home")
@Tag(name = "OA首页面板", description = "首页面板相关接口")
@SaCheckLogin
public class OaHomeController {

    private final OaHomeAppService homeAppService;

    @GetMapping("/init")
    @Operation(summary = "首页初始化")
    public R<HomeInitDTO> init(
            @Parameter(description = "面板ID") @RequestParam(required = false) String panelId) {
        log.info("首页初始化: panelId={}", panelId);
        HomeInitDTO initData = homeAppService.getInitData(panelId);
        return R.ok(initData);
    }

    @GetMapping("/panel")
    @Operation(summary = "获取用户首页面板")
    public R<HomePanelDTO> getUserPanel() {
        log.info("获取用户首页面板");
        HomePanelDTO panel = homeAppService.getUserPanel();
        return R.ok(panel);
    }

    @GetMapping("/panelById")
    @Operation(summary = "获取指定面板")
    public R<HomePanelDTO> getPanelById(
            @Parameter(description = "面板ID") @RequestParam String panelId) {
        log.info("获取指定面板: panelId={}", panelId);
        HomePanelDTO panel = homeAppService.getPanelById(panelId);
        return R.ok(panel);
    }

    @PutMapping("/panel")
    @Operation(summary = "保存用户面板配置")
    public R<Void> savePanel(@RequestBody HomePanelDTO panel) {
        log.info("保存用户面板配置");
        homeAppService.savePanel(panel);
        return R.ok("success");
    }

    @GetMapping("/config")
    @Operation(summary = "获取首页应用配置")
    public R<List<Map<String, Object>>> getAppConfig() {
        log.info("获取首页应用配置");
        List<Map<String, Object>> config = homeAppService.getAppConfig();
        return R.ok(config);
    }
}
