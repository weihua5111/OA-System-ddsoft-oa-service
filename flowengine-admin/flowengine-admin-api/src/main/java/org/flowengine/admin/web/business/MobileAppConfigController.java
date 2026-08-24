package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.MobileAppConfigService;
import org.flowengine.admin.domain.model.business.entity.MobileAppConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 移动端整体配置控制器（单例）
 * 路径：/system/mobileAppConfig
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feMobileAppConfigController")
@RequestMapping("/system/mobileAppConfig")
@RequiredArgsConstructor
public class MobileAppConfigController {

    private final MobileAppConfigService service;

    @SaCheckLogin
    @GetMapping
    public R<MobileAppConfig> get() {
        return R.ok(service.get());
    }

    @SaCheckPermission("system:mobileApp:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody MobileAppConfig entity) {
        log.info("保存移动端配置: {}", entity);
        return service.save(entity) ? R.ok() : R.fail();
    }
}