package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.RoleScopeSettingService;
import org.flowengine.admin.domain.model.business.entity.RoleScopeSetting;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 角色配置控制器
 * 路径：/system/roleScopeSetting
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feRoleScopeSettingController")
@RequestMapping("/system/roleScopeSetting")
@RequiredArgsConstructor
public class RoleScopeSettingController {

    private final RoleScopeSettingService service;

    @SaCheckPermission("system:roleScope:list")
    @GetMapping("/list")
    public R<List<RoleScopeSetting>> list(@RequestParam(defaultValue = "default") String scopeType) {
        return R.ok(service.listByScopeType(scopeType));
    }

    @SaCheckPermission("system:roleScope:query")
    @GetMapping("/{id}")
    public R<RoleScopeSetting> getById(@PathVariable Long id) {
        return R.ok(service.getById(id));
    }

    @SaCheckPermission("system:roleScope:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody RoleScopeSetting entity) {
        return service.save(entity) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:roleScope:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return service.deleteById(id) ? R.ok() : R.fail();
    }
}