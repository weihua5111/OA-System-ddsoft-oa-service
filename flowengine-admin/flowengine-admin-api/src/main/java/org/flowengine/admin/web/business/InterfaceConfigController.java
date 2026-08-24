package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.InterfaceConfigService;
import org.flowengine.admin.domain.model.business.entity.InterfaceConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * 接口/SQL配置控制器
 */
@Slf4j
@Validated
@RestController("feInterfaceConfigController")
@RequestMapping("/fe/business/interface")
@RequiredArgsConstructor
public class InterfaceConfigController {
    private final InterfaceConfigService interfaceConfigService;

    @SaCheckPermission("system:interface:list")
    @GetMapping("/list")
    public R<List<InterfaceConfig>> list() {
        return R.ok(interfaceConfigService.list());
    }

    @SaCheckPermission("system:interface:list")
    @GetMapping("/type/{configType}")
    public R<List<InterfaceConfig>> listByConfigType(@PathVariable String configType) {
        return R.ok(interfaceConfigService.listByConfigType(configType));
    }

    @SaCheckPermission("system:interface:list")
    @GetMapping("/enabled")
    public R<List<InterfaceConfig>> listEnabled() {
        return R.ok(interfaceConfigService.listEnabled());
    }

    @SaCheckPermission("system:interface:query")
    @GetMapping("/{id}")
    public R<InterfaceConfig> getById(@PathVariable Long id) {
        return R.ok(interfaceConfigService.getById(id));
    }

    @SaCheckPermission("system:interface:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody InterfaceConfig entity) {
        return toAjax(interfaceConfigService.save(entity));
    }

    @SaCheckPermission("system:interface:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody InterfaceConfig entity) {
        return toAjax(interfaceConfigService.save(entity));
    }

    @SaCheckPermission("system:interface:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(interfaceConfigService.deleteById(id));
    }

    @SaCheckPermission("system:interface:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(interfaceConfigService.enable(id));
    }

    @SaCheckPermission("system:interface:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(interfaceConfigService.disable(id));
    }

    @SaCheckPermission("system:interface:edit")
    @PostMapping("/test/{id}")
    public R<Void> testConnection(@PathVariable Long id) {
        return toAjax(interfaceConfigService.testConnection(id));
    }

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
