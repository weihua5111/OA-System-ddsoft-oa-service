package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.SysThemeOptionService;
import org.flowengine.admin.domain.model.business.entity.SysThemeOption;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Slf4j
@Validated
@RestController("feSysThemeOptionController")
@RequestMapping("/fe/business/theme")
@RequiredArgsConstructor
public class SysThemeOptionController {

    private final SysThemeOptionService themeService;

    @SaCheckPermission("system:theme:list")
    @GetMapping("/list")
    public R<SysThemeOption> list(@RequestParam(required = false) Long userId) {
        if (userId != null) {
            SysThemeOption theme = themeService.findByUserId(userId);
            return R.ok(theme);
        }
        return R.ok(themeService.findByUserId(0L));
    }

    @SaCheckPermission("system:theme:query")
    @GetMapping("/{id}")
    public R<SysThemeOption> getById(@PathVariable Long id) {
        return R.ok(themeService.getById(id));
    }

    @SaCheckPermission("system:theme:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody SysThemeOption themeOption) {
        themeService.save(themeOption);
        return R.ok();
    }

    @SaCheckPermission("system:theme:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody SysThemeOption themeOption) {
        themeService.save(themeOption);
        return R.ok();
    }

    @SaCheckPermission("system:theme:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        themeService.deleteById(id);
        return R.ok();
    }

    @SaCheckPermission("system:theme:edit")
    @PutMapping("/default/{id}")
    public R<Void> setDefault(@PathVariable Long id) {
        themeService.setDefault(id);
        return R.ok();
    }
}
