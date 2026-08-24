package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.LoginPageConfigService;
import org.flowengine.admin.domain.model.business.entity.LoginPageConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * 登录页配置控制器
 */
@Slf4j
@Validated
@RestController("feLoginPageConfigController")
@RequestMapping("/fe/business/login-page")
@RequiredArgsConstructor
public class LoginPageConfigController {
    private final LoginPageConfigService loginPageConfigService;

    @SaCheckPermission("system:login:list")
    @GetMapping("/list")
    public R<List<LoginPageConfig>> list() {
        return R.ok(loginPageConfigService.list());
    }

    @SaCheckPermission("system:login:list")
    @GetMapping("/type/{configType}")
    public R<List<LoginPageConfig>> listByConfigType(@PathVariable String configType) {
        return R.ok(loginPageConfigService.listByConfigType(configType));
    }

    @SaCheckPermission("system:login:list")
    @GetMapping("/enabled")
    public R<List<LoginPageConfig>> listEnabled() {
        return R.ok(loginPageConfigService.listEnabled());
    }

    @SaCheckPermission("system:login:query")
    @GetMapping("/{id}")
    public R<LoginPageConfig> getById(@PathVariable Long id) {
        return R.ok(loginPageConfigService.getById(id));
    }

    @SaCheckPermission("system:login:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody LoginPageConfig entity) {
        return toAjax(loginPageConfigService.save(entity));
    }

    @SaCheckPermission("system:login:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody LoginPageConfig entity) {
        return toAjax(loginPageConfigService.save(entity));
    }

    @SaCheckPermission("system:login:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(loginPageConfigService.deleteById(id));
    }

    @SaCheckPermission("system:login:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(loginPageConfigService.enable(id));
    }

    @SaCheckPermission("system:login:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(loginPageConfigService.disable(id));
    }

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
