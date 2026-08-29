package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.MobileTabbarService;
import org.flowengine.admin.domain.model.business.entity.MobileTabbar;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 移动端TabBar配置控制器
 */
@Slf4j
@Validated
@RestController("feMobileTabbarController")
@RequestMapping("/fe/business/mobile-tabbar")
@RequiredArgsConstructor
public class MobileTabbarController {

    private final MobileTabbarService mobileTabbarService;

    /**
     * 获取TabBar配置列表
     */
    @SaCheckPermission("system:mobile:list")
    @GetMapping("/list")
    public R<List<MobileTabbar>> list() {
        return R.ok(mobileTabbarService.list());
    }

    /**
     * 查询已启用的配置
     */
    @SaCheckPermission("system:mobile:list")
    @GetMapping("/enabled")
    public R<List<MobileTabbar>> listEnabled() {
        return R.ok(mobileTabbarService.listEnabled());
    }

    /**
     * 根据用户ID获取生效配置
     */
    @SaCheckPermission("system:mobile:list")
    @GetMapping("/user/{userId}")
    public R<MobileTabbar> getByUserId(@PathVariable String userId) {
        return R.ok(mobileTabbarService.getByUserId(userId));
    }

    /**
     * 获取TabBar配置详情
     */
    @SaCheckPermission("system:mobile:query")
    @GetMapping("/{id}")
    public R<MobileTabbar> getById(@PathVariable Long id) {
        return R.ok(mobileTabbarService.getById(id));
    }

    /**
     * 保存TabBar配置
     */
    @SaCheckPermission("system:mobile:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody MobileTabbar entity) {
        return toAjax(mobileTabbarService.save(entity));
    }

    /**
     * 更新TabBar配置
     */
    @SaCheckPermission("system:mobile:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody MobileTabbar entity) {
        return toAjax(mobileTabbarService.save(entity));
    }

    /**
     * 删除TabBar配置
     */
    @SaCheckPermission("system:mobile:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(mobileTabbarService.deleteById(id));
    }

    /**
     * 启用TabBar配置
     */
    @SaCheckPermission("system:mobile:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(mobileTabbarService.enable(id));
    }

    /**
     * 禁用TabBar配置
     */
    @SaCheckPermission("system:mobile:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(mobileTabbarService.disable(id));
    }

    /**
     * 添加TabBar按钮
     */
    @SaCheckPermission("system:mobile:edit")
    @PostMapping("/{id}/button")
    public R<Void> addTabBarButton(@PathVariable Long id, @RequestBody MobileTabbar.TabBarButton button) {
        return toAjax(mobileTabbarService.addTabBarButton(id, button));
    }

    /**
     * 更新TabBar按钮
     */
    @SaCheckPermission("system:mobile:edit")
    @PutMapping("/{id}/button")
    public R<Void> updateTabBarButton(@PathVariable Long id, @RequestBody MobileTabbar.TabBarButton button) {
        return toAjax(mobileTabbarService.updateTabBarButton(id, button));
    }

    /**
     * 删除TabBar按钮
     */
    @SaCheckPermission("system:mobile:edit")
    @DeleteMapping("/{id}/button/{buttonId}")
    public R<Void> deleteTabBarButton(@PathVariable Long id, @PathVariable String buttonId) {
        return toAjax(mobileTabbarService.deleteTabBarButton(id, buttonId));
    }

    /**
     * 添加自定义按钮
     */
    @SaCheckPermission("system:mobile:edit")
    @PostMapping("/{id}/custom-button")
    public R<Void> addCustomButton(@PathVariable Long id, @RequestBody MobileTabbar.CustomButton button) {
        return toAjax(mobileTabbarService.addCustomButton(id, button));
    }

    /**
     * 删除自定义按钮
     */
    @SaCheckPermission("system:mobile:edit")
    @DeleteMapping("/{id}/custom-button/{buttonId}")
    public R<Void> deleteCustomButton(@PathVariable Long id, @PathVariable String buttonId) {
        return toAjax(mobileTabbarService.deleteCustomButton(id, buttonId));
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
