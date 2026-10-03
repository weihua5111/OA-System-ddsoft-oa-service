package org.flowengine.admin.web.portal;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.portal.dto.PortalPanelSaveDTO;
import org.flowengine.admin.application.portal.dto.PortalShortcutSaveDTO;
import org.flowengine.admin.application.portal.dto.PortalUserLayoutSaveDTO;
import org.flowengine.admin.application.portal.service.PortalPanelService;
import org.flowengine.admin.application.portal.service.PortalShortcutService;
import org.flowengine.admin.application.portal.service.PortalUserLayoutService;
import org.flowengine.admin.application.portal.vo.HomePanelDataVO;
import org.flowengine.admin.domain.entity.PortalPanelEntity;
import org.flowengine.admin.domain.entity.PortalShortcutEntity;
import org.flowengine.admin.domain.entity.PortalUserLayoutEntity;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 门户控制器
 * 提供门户面板配置、用户布局、快捷方式等API
 */
@Slf4j
@Validated
@RestController("fePortalController")
@RequestMapping("/fe/portal")
@RequiredArgsConstructor
@Tag(name = "门户管理", description = "门户面板配置、用户布局、快捷方式管理")
public class PortalController {

    private final PortalPanelService panelService;
    private final PortalUserLayoutService layoutService;
    private final PortalShortcutService shortcutService;

    // ==================== 面板配置接口 ====================

    @SaCheckPermission("portal:panel:list")
    @GetMapping("/panel/list/enabled")
    @Operation(summary = "获取所有启用的面板", description = "查询所有状态为正常的面板配置")
    public R<List<PortalPanelEntity>> getEnabledPanels() {
        return R.ok(panelService.getEnabledPanels());
    }

    @SaCheckPermission("portal:panel:list")
    @GetMapping("/panel/list")
    @Operation(summary = "获取所有面板", description = "查询所有面板配置，包括停用的")
    public R<List<PortalPanelEntity>> getAllPanels() {
        return R.ok(panelService.getAllPanels());
    }

    @SaCheckPermission("portal:panel:list")
    @GetMapping("/panel/list/category/{category}")
    @Operation(summary = "根据分类查询面板", description = "根据面板分类查询面板列表")
    public R<List<PortalPanelEntity>> getPanelsByCategory(
            @Parameter(description = "面板分类") @PathVariable String category) {
        return R.ok(panelService.getPanelsByCategory(category));
    }

    @SaCheckPermission("portal:panel:query")
    @GetMapping("/panel/code/{panelCode}")
    @Operation(summary = "根据编码查询面板", description = "根据面板编码查询单个面板")
    public R<PortalPanelEntity> getPanelByCode(
            @Parameter(description = "面板编码") @PathVariable String panelCode) {
        return R.ok(panelService.getPanelByCode(panelCode));
    }

    @SaCheckPermission("portal:panel:query")
    @GetMapping("/panel/detail/{id}")
    @Operation(summary = "查询面板详情", description = "根据ID查询面板详情")
    public R<PortalPanelEntity> getPanelById(
            @Parameter(description = "面板ID") @PathVariable String id) {
        return R.ok(panelService.getPanelById(id));
    }

    @SaCheckPermission("portal:panel:add")
    @PostMapping("/panel")
    @Operation(summary = "保存面板", description = "新增或更新面板配置")
    public R<Void> savePanel(@Valid @RequestBody PortalPanelSaveDTO dto) {
        return toAjax(panelService.savePanel(dto));
    }

    @SaCheckPermission("portal:panel:remove")
    @DeleteMapping("/panel/{id}")
    @Operation(summary = "删除面板", description = "根据ID删除面板配置")
    public R<Void> deletePanel(
            @Parameter(description = "面板ID") @PathVariable String id) {
        return toAjax(panelService.deletePanel(id));
    }

    @SaCheckPermission("portal:panel:edit")
    @PutMapping("/panel/status/{id}")
    @Operation(summary = "更新面板状态", description = "启用或停用面板")
    public R<Void> updatePanelStatus(
            @Parameter(description = "面板ID") @PathVariable String id,
            @Parameter(description = "状态") @RequestParam String status) {
        return toAjax(panelService.updatePanelStatus(id, status));
    }

    @SaCheckPermission("portal:panel:add")
    @PostMapping("/panel/init")
    @Operation(summary = "初始化默认面板", description = "初始化系统默认面板配置")
    public R<Void> initDefaultPanels() {
        panelService.initDefaultPanels();
        return R.ok();
    }

    // ==================== 用户布局接口 ====================

    @GetMapping("/layout/home")
    @Operation(summary = "获取首页面板数据", description = "获取用户首页的面板数据和统计数据")
    public R<HomePanelDataVO> getHomePanelData(
            @Parameter(description = "用户ID") @RequestParam(required = false) Long userId,
            @Parameter(description = "布局类型") @RequestParam(defaultValue = "home") String layoutType) {
        if (userId == null) {
            userId = getCurrentUserId();
        }
        return R.ok(panelService.getHomePanelData(userId, layoutType));
    }

    @SaCheckPermission("portal:layout:list")
    @GetMapping("/layout/list")
    @Operation(summary = "查询用户布局列表", description = "查询指定用户的所有布局")
    public R<List<PortalUserLayoutEntity>> getUserLayouts(
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        return R.ok(layoutService.getUserLayouts(userId));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/layout/detail/{id}")
    @Operation(summary = "查询布局详情", description = "根据ID查询布局详情")
    public R<PortalUserLayoutEntity> getLayoutById(
            @Parameter(description = "布局ID") @PathVariable String id) {
        return R.ok(layoutService.getLayoutById(id));
    }

    @SaCheckPermission("portal:layout:add")
    @PostMapping("/layout")
    @Operation(summary = "保存布局", description = "新增或更新用户布局")
    public R<Void> saveLayout(@Valid @RequestBody PortalUserLayoutSaveDTO dto) {
        return toAjax(layoutService.saveLayout(dto));
    }

    @SaCheckPermission("portal:layout:edit")
    @PutMapping("/layout/config")
    @Operation(summary = "快速保存布局配置", description = "快速保存用户布局配置JSON")
    public R<Void> saveLayoutConfig(
            @Parameter(description = "用户ID") @RequestParam Long userId,
            @Parameter(description = "布局类型") @RequestParam String layoutType,
            @RequestBody String layoutConfig) {
        PortalUserLayoutEntity defaultLayout = layoutService.getUserLayouts(userId).stream()
                .filter(l -> layoutType.equals(l.getLayoutType()) && "1".equals(l.getIsDefault()))
                .findFirst()
                .orElse(null);
        String layoutId = defaultLayout != null ? defaultLayout.getId() : null;
        return toAjax(layoutService.saveLayoutConfig(layoutId, userId, layoutType, layoutConfig));
    }

    @SaCheckPermission("portal:layout:remove")
    @DeleteMapping("/layout/{id}")
    @Operation(summary = "删除布局", description = "根据ID删除布局")
    public R<Void> deleteLayout(
            @Parameter(description = "布局ID") @PathVariable String id) {
        return toAjax(layoutService.deleteLayout(id));
    }

    @SaCheckPermission("portal:layout:edit")
    @PutMapping("/layout/default/{id}")
    @Operation(summary = "设置默认布局", description = "设置指定布局为用户默认布局")
    public R<Void> setDefaultLayout(
            @Parameter(description = "布局ID") @PathVariable String id,
            @Parameter(description = "用户ID") @RequestParam Long userId,
            @Parameter(description = "布局类型") @RequestParam(defaultValue = "home") String layoutType) {
        return toAjax(layoutService.setDefaultLayout(id, userId, layoutType));
    }

    @SaCheckPermission("portal:layout:add")
    @PostMapping("/layout/init")
    @Operation(summary = "初始化用户布局", description = "为用户创建默认布局")
    public R<Void> initUserLayout(
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        layoutService.initUserLayout(userId);
        return R.ok();
    }

    // ==================== 快捷方式接口 ====================

    @SaCheckPermission("portal:shortcut:list")
    @GetMapping("/shortcut/list")
    @Operation(summary = "查询用户快捷方式", description = "查询指定用户的快捷方式列表")
    public R<List<PortalShortcutEntity>> getUserShortcuts(
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        return R.ok(shortcutService.getUserShortcuts(userId));
    }

    @SaCheckPermission("portal:shortcut:query")
    @GetMapping("/shortcut/detail/{id}")
    @Operation(summary = "查询快捷方式详情", description = "根据ID查询快捷方式详情")
    public R<PortalShortcutEntity> getShortcutById(
            @Parameter(description = "快捷方式ID") @PathVariable String id) {
        return R.ok(shortcutService.getShortcutById(id));
    }

    @SaCheckPermission("portal:shortcut:add")
    @PostMapping("/shortcut")
    @Operation(summary = "保存快捷方式", description = "新增或更新快捷方式")
    public R<Void> saveShortcut(@Valid @RequestBody PortalShortcutSaveDTO dto) {
        return toAjax(shortcutService.saveShortcut(dto));
    }

    @SaCheckPermission("portal:shortcut:remove")
    @DeleteMapping("/shortcut/{id}")
    @Operation(summary = "删除快捷方式", description = "根据ID删除快捷方式")
    public R<Void> deleteShortcut(
            @Parameter(description = "快捷方式ID") @PathVariable String id) {
        return toAjax(shortcutService.deleteShortcut(id));
    }

    @SaCheckPermission("portal:shortcut:remove")
    @DeleteMapping("/shortcut/batch")
    @Operation(summary = "批量删除快捷方式", description = "批量删除快捷方式")
    public R<Void> deleteShortcuts(@RequestBody List<String> ids) {
        return toAjax(shortcutService.deleteShortcuts(ids));
    }

    @SaCheckPermission("portal:shortcut:add")
    @PostMapping("/shortcut/batch")
    @Operation(summary = "批量保存快捷方式", description = "批量保存用户快捷方式配置")
    public R<Void> batchSaveShortcuts(
            @Parameter(description = "用户ID") @RequestParam Long userId,
            @Validated @RequestBody List<@Valid PortalShortcutSaveDTO> shortcuts) {
        return toAjax(shortcutService.batchSaveShortcuts(userId, shortcuts));
    }

    @GetMapping("/shortcut/system")
    @Operation(summary = "获取系统快捷方式", description = "获取系统预定义的快捷方式列表")
    public R<List<PortalShortcutEntity>> getSystemShortcuts() {
        return R.ok(shortcutService.getSystemShortcuts());
    }

    // ==================== 辅助方法 ====================

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }

    private Long getCurrentUserId() {
        try {
            Object userId = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            if (userId != null) {
                return Long.parseLong(userId.toString());
            }
        } catch (Exception e) {
            log.debug("获取当前用户ID失败: {}", e.getMessage());
        }
        return 1L;
    }
}
