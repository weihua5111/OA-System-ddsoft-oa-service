package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.MenuScopeSettingService;
import org.flowengine.admin.domain.model.business.entity.MenuScopeSetting;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 菜单配置控制器
 * 路径：/system/menuScopeSetting
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feMenuScopeSettingController")
@RequestMapping("/system/menuScopeSetting")
@RequiredArgsConstructor
public class MenuScopeSettingController {

    private final MenuScopeSettingService service;

    @SaCheckPermission("system:menuScope:list")
    @GetMapping("/list")
    public R<List<MenuScopeSetting>> list(@RequestParam(defaultValue = "default") String scopeType) {
        return R.ok(service.listByScopeType(scopeType));
    }

    @SaCheckPermission("system:menuScope:query")
    @GetMapping("/{id}")
    public R<MenuScopeSetting> getById(@PathVariable Long id) {
        return R.ok(service.getById(id));
    }

    @SaCheckPermission("system:menuScope:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody MenuScopeSetting entity) {
        return service.save(entity) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:menuScope:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return service.deleteById(id) ? R.ok() : R.fail();
    }
}