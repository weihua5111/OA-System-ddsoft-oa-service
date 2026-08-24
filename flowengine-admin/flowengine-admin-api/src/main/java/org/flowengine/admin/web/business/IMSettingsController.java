package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.IMSettingsService;
import org.flowengine.admin.domain.model.business.entity.IMSettings;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Slf4j
@Validated
@RestController("feIMSettingsController")
@RequestMapping("/fe/business/im-settings")
@RequiredArgsConstructor
public class IMSettingsController {
    private final IMSettingsService service;

    @SaCheckPermission("system:im:list")
    @GetMapping("/list")
    public R<List<IMSettings>> list() { return R.ok(service.list()); }

    @SaCheckPermission("system:im:list")
    @GetMapping("/type/{configType}")
    public R<List<IMSettings>> listByType(@PathVariable String configType) { return R.ok(service.listByConfigType(configType)); }

    @SaCheckPermission("system:im:list")
    @GetMapping("/enabled")
    public R<List<IMSettings>> listEnabled() { return R.ok(service.listEnabled()); }

    @SaCheckPermission("system:im:query")
    @GetMapping("/{id}")
    public R<IMSettings> getById(@PathVariable Long id) { return R.ok(service.getById(id)); }

    @SaCheckPermission("system:im:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody IMSettings entity) { return toAjax(service.save(entity)); }

    @SaCheckPermission("system:im:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody IMSettings entity) { return toAjax(service.save(entity)); }

    @SaCheckPermission("system:im:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) { return toAjax(service.deleteById(id)); }

    @SaCheckPermission("system:im:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) { return toAjax(service.enable(id)); }

    @SaCheckPermission("system:im:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) { return toAjax(service.disable(id)); }

    private R<Void> toAjax(boolean result) { return result ? R.ok() : R.fail(); }
}
