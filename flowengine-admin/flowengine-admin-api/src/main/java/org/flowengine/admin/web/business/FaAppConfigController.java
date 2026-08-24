package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.FaAppConfigService;
import org.flowengine.admin.domain.model.business.entity.FaAppConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Slf4j
@Validated
@RestController("feFaAppConfigController")
@RequestMapping("/fe/business/faapp")
@RequiredArgsConstructor
public class FaAppConfigController {
    private final FaAppConfigService service;

    @SaCheckPermission("system:faapp:list")
    @GetMapping("/list")
    public R<List<FaAppConfig>> list() { return R.ok(service.list()); }

    @SaCheckPermission("system:faapp:list")
    @GetMapping("/type/{configType}")
    public R<List<FaAppConfig>> listByType(@PathVariable String configType) { return R.ok(service.listByConfigType(configType)); }

    @SaCheckPermission("system:faapp:list")
    @GetMapping("/page/{effectPage}")
    public R<List<FaAppConfig>> listByPage(@PathVariable String effectPage) { return R.ok(service.listByEffectPage(effectPage)); }

    @SaCheckPermission("system:faapp:enabled")
    @GetMapping("/enabled")
    public R<List<FaAppConfig>> listEnabled() { return R.ok(service.listEnabled()); }

    @SaCheckPermission("system:faapp:query")
    @GetMapping("/{id}")
    public R<FaAppConfig> getById(@PathVariable Long id) { return R.ok(service.getById(id)); }

    @SaCheckPermission("system:faapp:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody FaAppConfig entity) { return toAjax(service.save(entity)); }

    @SaCheckPermission("system:faapp:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody FaAppConfig entity) { return toAjax(service.save(entity)); }

    @SaCheckPermission("system:faapp:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) { return toAjax(service.deleteById(id)); }

    @SaCheckPermission("system:faapp:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) { return toAjax(service.enable(id)); }

    @SaCheckPermission("system:faapp:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) { return toAjax(service.disable(id)); }

    private R<Void> toAjax(boolean result) { return result ? R.ok() : R.fail(); }
}
