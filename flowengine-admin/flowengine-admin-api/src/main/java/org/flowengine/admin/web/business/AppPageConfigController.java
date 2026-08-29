package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.AppPageConfigService;
import org.flowengine.admin.domain.model.business.entity.AppPageConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Slf4j
@Validated
@RestController("feAppPageConfigController")
@RequestMapping("/fe/business/app-page")
@RequiredArgsConstructor
public class AppPageConfigController {
    private final AppPageConfigService service;

    @SaCheckPermission("system:apppage:list")
    @GetMapping("/list")
    public R<List<AppPageConfig>> list() { return R.ok(service.list()); }

    @SaCheckPermission("system:apppage:list")
    @GetMapping("/page/{effectPage}")
    public R<List<AppPageConfig>> listByPage(@PathVariable String effectPage) { return R.ok(service.listByEffectPage(effectPage)); }

    @SaCheckPermission("system:apppage:list")
    @GetMapping("/type/{configType}")
    public R<List<AppPageConfig>> listByType(@PathVariable String configType) { return R.ok(service.listByConfigType(configType)); }

    @SaCheckPermission("system:apppage:enabled")
    @GetMapping("/enabled")
    public R<List<AppPageConfig>> listEnabled() { return R.ok(service.listEnabled()); }

    @SaCheckPermission("system:apppage:query")
    @GetMapping("/{id}")
    public R<AppPageConfig> getById(@PathVariable Long id) { return R.ok(service.getById(id)); }

    @SaCheckPermission("system:apppage:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody AppPageConfig entity) { return toAjax(service.save(entity)); }

    @SaCheckPermission("system:apppage:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody AppPageConfig entity) { return toAjax(service.save(entity)); }

    @SaCheckPermission("system:apppage:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) { return toAjax(service.deleteById(id)); }

    @SaCheckPermission("system:apppage:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) { return toAjax(service.enable(id)); }

    @SaCheckPermission("system:apppage:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) { return toAjax(service.disable(id)); }

    private R<Void> toAjax(boolean result) { return result ? R.ok() : R.fail(); }
}
