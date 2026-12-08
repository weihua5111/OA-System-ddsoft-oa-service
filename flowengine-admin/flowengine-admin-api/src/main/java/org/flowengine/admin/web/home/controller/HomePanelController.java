package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.HomePanelDTO;
import org.flowengine.admin.application.home.dto.SaveHomePanelRequest;
import org.flowengine.admin.application.home.service.HomePanelAppService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 首页面板管理REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/home/panel")
@Tag(name = "首页面板管理", description = "首页面板模板管理接口")
@Validated
@SaCheckLogin
public class HomePanelController {

    private final HomePanelAppService homePanelAppService;

    /**
     * 获取所有首页模板列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取所有首页模板列表", description = "管理员获取所有首页模板")
    public R<List<HomePanelDTO>> getHomePanelList() {
        log.info("获取所有首页模板列表");
        List<HomePanelDTO> list = homePanelAppService.getHomePanelList();
        return R.ok(list);
    }

    /**
     * 获取指定模板详情
     */
    @GetMapping("/detail/{id}")
    @Operation(summary = "获取指定模板详情", description = "根据ID获取首页模板详情")
    public R<HomePanelDTO> getHomePanelById(
            @Parameter(description = "模板ID") @PathVariable Long id) {
        log.info("获取指定模板详情: id={}", id);
        HomePanelDTO panel = homePanelAppService.getHomePanelById(id);
        if (panel == null) {
            return R.fail("模板不存在");
        }
        return R.ok(panel);
    }

    /**
     * 根据代码获取模板详情
     */
    @GetMapping("/detail/code/{panelCode}")
    @Operation(summary = "根据代码获取模板详情", description = "根据面板代码获取首页模板详情")
    public R<HomePanelDTO> getHomePanelByCode(
            @Parameter(description = "面板代码") @PathVariable String panelCode) {
        log.info("根据代码获取模板详情: panelCode={}", panelCode);
        HomePanelDTO panel = homePanelAppService.getHomePanelByCode(panelCode);
        if (panel == null) {
            return R.fail("模板不存在");
        }
        return R.ok(panel);
    }

    /**
     * 保存首页模板
     */
    @PostMapping
    @Operation(summary = "保存首页模板", description = "新建或更新首页模板")
    public R<HomePanelDTO> saveHomePanel(@RequestBody @Valid SaveHomePanelRequest request) {
        log.info("保存首页模板: panelName={}", request.getPanelName());
        String userId = LoginHelper.getUserIdStr();
        HomePanelDTO panel = homePanelAppService.saveHomePanel(request, userId);
        return R.ok(panel);
    }

    /**
     * 删除首页模板
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除首页模板", description = "根据ID删除首页模板")
    public R<Void> delHomePanel(
            @Parameter(description = "模板ID") @PathVariable Long id) {
        log.info("删除首页模板: id={}", id);
        if (id == 1L) {
            return R.fail("默认模板不能删除");
        }
        boolean success = homePanelAppService.delHomePanel(id);
        return success ? R.ok("success") : R.fail("删除失败");
    }

    /**
     * 获取用户首页模板
     */
    @GetMapping("/user")
    @Operation(summary = "获取用户首页模板", description = "获取当前用户有权限使用的首页模板")
    public R<HomePanelDTO> getUserHomePanel() {
        log.info("获取用户首页模板");
        String userId = LoginHelper.getUserIdStr();
        HomePanelDTO panel = homePanelAppService.getUserHomePanel(userId);
        return R.ok(panel);
    }
}
