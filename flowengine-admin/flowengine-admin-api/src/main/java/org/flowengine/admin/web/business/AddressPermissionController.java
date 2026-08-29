package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.AddressPermissionService;
import org.flowengine.admin.domain.model.business.entity.AddressPermission;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * 通讯录权限控制器
 */
@Slf4j
@Validated
@RestController("feAddressPermissionController")
@RequestMapping("/fe/business/address-permission")
@RequiredArgsConstructor
public class AddressPermissionController {
    private final AddressPermissionService addressPermissionService;

    @SaCheckPermission("system:address:list")
    @GetMapping("/list")
    public R<List<AddressPermission>> list() {
        return R.ok(addressPermissionService.list());
    }

    @SaCheckPermission("system:address:list")
    @GetMapping("/type/{configType}")
    public R<List<AddressPermission>> listByConfigType(@PathVariable String configType) {
        return R.ok(addressPermissionService.listByConfigType(configType));
    }

    @SaCheckPermission("system:address:list")
    @GetMapping("/enabled")
    public R<List<AddressPermission>> listEnabled() {
        return R.ok(addressPermissionService.listEnabled());
    }

    @SaCheckPermission("system:address:query")
    @GetMapping("/{id}")
    public R<AddressPermission> getById(@PathVariable Long id) {
        return R.ok(addressPermissionService.getById(id));
    }

    @SaCheckPermission("system:address:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody AddressPermission entity) {
        return toAjax(addressPermissionService.save(entity));
    }

    @SaCheckPermission("system:address:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody AddressPermission entity) {
        return toAjax(addressPermissionService.save(entity));
    }

    @SaCheckPermission("system:address:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(addressPermissionService.deleteById(id));
    }

    @SaCheckPermission("system:address:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(addressPermissionService.enable(id));
    }

    @SaCheckPermission("system:address:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(addressPermissionService.disable(id));
    }

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
