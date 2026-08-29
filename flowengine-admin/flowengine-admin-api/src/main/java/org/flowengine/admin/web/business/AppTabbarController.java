package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.AppTabbarService;
import org.flowengine.admin.domain.model.business.entity.AppTabbar;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 个人设置 - App端TabBar配置控制器（uniapp配置）
 * 参照若依 AppIcon实现
 *
 * @author ChenWeihua
 */
@Slf4j
@Validated
@RestController("feAppTabbarController")
@RequestMapping("/fe/app/tabbar")
@RequiredArgsConstructor
public class AppTabbarController {

    private final AppTabbarService appTabbarService;

    // ==================== 查询接口 ====================

    /**
     * 获取TabBar列表
     */
    @SaCheckPermission("app:tabbar:list")
    @GetMapping("/list")
    public R<List<AppTabbar>> list(
            @RequestParam(required = false) String type) {
        return R.ok(appTabbarService.listByType(type));
    }

    /**
     * 获取已启用的TabBar列表
     */
    @SaCheckPermission("app:tabbar:list")
    @GetMapping("/enabled")
    public R<List<AppTabbar>> listEnabled() {
        return R.ok(appTabbarService.listEnabled());
    }

    /**
     * 位置排序获取TabBar列表
     */
    @SaCheckPermission("app:tabbar:list")
    @GetMapping("/sorted")
    public R<List<AppTabbar>> listSorted() {
        return R.ok(appTabbarService.listBySort());
    }

    /**
     * 根据用户ID获取生效的TabBar配置
     */
    @SaCheckPermission("app:tabbar:list")
    @GetMapping("/user/{userId}")
    public R<List<AppTabbar>> getByUserId(@PathVariable Long userId) {
        return R.ok(appTabbarService.listByUserId(userId));
    }

    /**
     * 获取TabBar详情
     */
    @SaCheckPermission("app:tabbar:query")
    @GetMapping("/{id}")
    public R<AppTabbar> getById(@PathVariable Long id) {
        return R.ok(appTabbarService.getById(id));
    }

    /**
     * 获取标签页类型TabBar
     */
    @SaCheckPermission("app:tabbar:list")
    @GetMapping("/tabs")
    public R<List<AppTabbar>> listTabs() {
        return R.ok(appTabbarService.listTabs());
    }

    /**
     * 获取链接类型TabBar
     */
    @SaCheckPermission("app:tabbar:list")
    @GetMapping("/links")
    public R<List<AppTabbar>> listLinks() {
        return R.ok(appTabbarService.listLinks());
    }

    // ==================== 保存接口 ====================

    /**
     * 保存TabBar配置
     */
    @SaCheckPermission("app:tabbar:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody AppTabbar config) {
        if (!appTabbarService.checkNameUnique(config)) {
            return R.fail("TabBar名称已存在");
        }
        return toAjax(appTabbarService.saveConfig(config));
    }

    /**
     * 更新TabBar配置
     */
    @SaCheckPermission("app:tabbar:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody AppTabbar config) {
        if (!appTabbarService.checkNameUnique(config)) {
            return R.fail("TabBar名称已存在");
        }
        return toAjax(appTabbarService.saveConfig(config));
    }

    // ==================== 删除接口 ====================

    /**
     * 删除TabBar配置
     */
    @SaCheckPermission("app:tabbar:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(appTabbarService.deleteByConfigId(id));
    }

    /**
     * 批量删除TabBar配置
     */
    @SaCheckPermission("app:tabbar:remove")
    @DeleteMapping("/batch")
    public R<Void> deleteBatch(@RequestBody List<Long> ids) {
        return toAjax(appTabbarService.deleteByIds(ids));
    }

    // ==================== 辅助方法 ====================

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
