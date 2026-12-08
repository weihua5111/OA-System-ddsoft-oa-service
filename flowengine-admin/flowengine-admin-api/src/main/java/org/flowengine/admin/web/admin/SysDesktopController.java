package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.service.SysDesktopService;
import org.flowengine.admin.domain.entity.SysDesktopConfig;
import org.flowengine.admin.domain.entity.SysDesktopMenu;
import org.flowengine.admin.domain.entity.SysDesktopToolbar;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 桌面配置控制器
 */
@Slf4j
@Validated
@RestController("feSysDesktopController")
@RequestMapping("/fe/system/desktop")
@RequiredArgsConstructor
public class SysDesktopController {

    private final SysDesktopService desktopService;

    @SaCheckPermission("system:desktop:list")
    @GetMapping("/config/list")
    public R<List<SysDesktopConfig>> getConfigList() {
        return R.ok(desktopService.getNormalConfigs());
    }

    @SaCheckPermission("system:desktop:list")
    @GetMapping("/config/all")
    public R<List<SysDesktopConfig>> getAllConfigs() {
        return R.ok(desktopService.getAllConfigs());
    }

    @SaCheckPermission("system:desktop:query")
    @GetMapping("/config/{configId}")
    public R<SysDesktopConfig> getConfig(@PathVariable Long configId) {
        return R.ok(desktopService.getConfigById(configId));
    }

    @SaCheckPermission("system:desktop:add")
    @PostMapping("/config")
    public R<Void> addConfig(@Validated @RequestBody SysDesktopConfig config) {
        return toAjax(desktopService.addConfig(config));
    }

    @SaCheckPermission("system:desktop:edit")
    @PutMapping("/config")
    public R<Void> updateConfig(@Validated @RequestBody SysDesktopConfig config) {
        return toAjax(desktopService.updateConfig(config));
    }

    @SaCheckPermission("system:desktop:remove")
    @DeleteMapping("/config/{configId}")
    public R<Void> deleteConfig(@PathVariable Long configId) {
        return toAjax(desktopService.deleteConfig(configId));
    }

    @SaCheckPermission("system:desktop:list")
    @GetMapping("/menu/list/{configId}")
    public R<List<SysDesktopMenu>> getMenuList(@PathVariable Long configId) {
        return R.ok(desktopService.getMenusByConfigId(configId));
    }

    @SaCheckPermission("system:desktop:query")
    @GetMapping("/menu/{menuId}")
    public R<SysDesktopMenu> getMenu(@PathVariable Long menuId) {
        return R.ok(desktopService.getMenuById(menuId));
    }

    @SaCheckPermission("system:desktop:add")
    @PostMapping("/menu")
    public R<Void> addMenu(@Validated @RequestBody SysDesktopMenu menu) {
        return toAjax(desktopService.addMenu(menu));
    }

    @SaCheckPermission("system:desktop:edit")
    @PutMapping("/menu")
    public R<Void> updateMenu(@Validated @RequestBody SysDesktopMenu menu) {
        return toAjax(desktopService.updateMenu(menu));
    }

    @SaCheckPermission("system:desktop:remove")
    @DeleteMapping("/menu/{menuId}")
    public R<Void> deleteMenu(@PathVariable Long menuId) {
        return toAjax(desktopService.deleteMenu(menuId));
    }

    @SaCheckPermission("system:desktop:list")
    @GetMapping("/toolbar/list/{configId}")
    public R<List<SysDesktopToolbar>> getToolbarList(@PathVariable Long configId) {
        return R.ok(desktopService.getToolbarsByConfigId(configId));
    }

    @SaCheckPermission("system:desktop:query")
    @GetMapping("/toolbar/{toolbarId}")
    public R<SysDesktopToolbar> getToolbar(@PathVariable Long toolbarId) {
        return R.ok(desktopService.getToolbarById(toolbarId));
    }

    @SaCheckPermission("system:desktop:add")
    @PostMapping("/toolbar")
    public R<Void> addToolbar(@Validated @RequestBody SysDesktopToolbar toolbar) {
        return toAjax(desktopService.addToolbar(toolbar));
    }

    @SaCheckPermission("system:desktop:edit")
    @PutMapping("/toolbar")
    public R<Void> updateToolbar(@Validated @RequestBody SysDesktopToolbar toolbar) {
        return toAjax(desktopService.updateToolbar(toolbar));
    }

    @SaCheckPermission("system:desktop:remove")
    @DeleteMapping("/toolbar/{toolbarId}")
    public R<Void> deleteToolbar(@PathVariable Long toolbarId) {
        return toAjax(desktopService.deleteToolbar(toolbarId));
    }

    private R<Void> toAjax(boolean result) {
        return result ? R.ok("success") : R.fail("operation failed");
    }
}
