package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.UserScopeSettingService;
import org.flowengine.admin.domain.model.business.entity.UserScopeSetting;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户配置控制器（默认用户 / 用户权限）
 * 路径：/system/userScopeSetting
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feUserScopeSettingController")
@RequestMapping("/system/userScopeSetting")
@RequiredArgsConstructor
public class UserScopeSettingController {

    private final UserScopeSettingService service;

    @SaCheckPermission("system:userScope:list")
    @GetMapping("/list")
    public R<List<UserScopeSetting>> list(@RequestParam(defaultValue = "default") String scopeType) {
        return R.ok(service.listByScopeType(scopeType));
    }

    @SaCheckPermission("system:userScope:query")
    @GetMapping("/{id}")
    public R<UserScopeSetting> getById(@PathVariable Long id) {
        return R.ok(service.getById(id));
    }

    @SaCheckPermission("system:userScope:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody UserScopeSetting entity) {
        return service.save(entity) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:userScope:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return service.deleteById(id) ? R.ok() : R.fail();
    }
}