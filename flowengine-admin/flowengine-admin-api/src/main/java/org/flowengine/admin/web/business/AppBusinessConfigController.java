package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.AppBusinessConfigService;
import org.flowengine.admin.domain.model.business.entity.AppBusinessConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Slf4j
@Validated
@RestController("feAppBusinessConfigController")
@RequestMapping("/fe/business/app-business")
@RequiredArgsConstructor
public class AppBusinessConfigController {
    private final AppBusinessConfigService service;

    @SaCheckPermission("system:app:list")
    @GetMapping("/list")
    public R<List<AppBusinessConfig>> list() { return R.ok(service.list()); }

    @SaCheckPermission("system:app:list")
    @GetMapping("/type/{configType}")
    public R<List<AppBusinessConfig>> listByType(@PathVariable String configType) { return R.ok(service.listByConfigType(configType)); }

    @SaCheckPermission("system:app:list")
    @GetMapping("/parent/{parentId}")
    public R<List<AppBusinessConfig>> listByParent(@PathVariable Long parentId) { return R.ok(service.listByParentId(parentId)); }

    @SaCheckPermission("system:app:query")
    @GetMapping("/{id}")
    public R<AppBusinessConfig> getById(@PathVariable Long id) { return R.ok(service.getById(id)); }

    @SaCheckPermission("system:app:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody AppBusinessConfig entity) { return toAjax(service.save(entity)); }

    @SaCheckPermission("system:app:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody AppBusinessConfig entity) { return toAjax(service.save(entity)); }

    @SaCheckPermission("system:app:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) { return toAjax(service.deleteById(id)); }

    @SaCheckPermission("system:app:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) { return toAjax(service.enable(id)); }

    @SaCheckPermission("system:app:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) { return toAjax(service.disable(id)); }

    private R<Void> toAjax(boolean result) { return result ? R.ok() : R.fail(); }
}
