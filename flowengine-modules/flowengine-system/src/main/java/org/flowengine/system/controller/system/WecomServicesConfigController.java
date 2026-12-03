package org.flowengine.system.controller.system;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.idempotent.annotation.RepeatSubmit;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.bo.WecomServicesConfigBo;
import org.flowengine.system.domain.vo.WecomServicesConfigVo;
import org.flowengine.system.service.IWecomServicesConfigService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 企业微信服务页配置控制器。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/wecomServicesConfig")
@SaCheckLogin
public class WecomServicesConfigController {

    private final IWecomServicesConfigService service;

    @GetMapping("/get")
    public R<WecomServicesConfigVo> get() {
        return R.ok(service.get());
    }

    @RepeatSubmit
    @PostMapping("/save")
    public R<Void> save(@RequestBody WecomServicesConfigBo bo) {
        // 与既有服务页配置同一权限口径：模块内没有已注册的权限点，写操作走管理员守卫
        if (!LoginHelper.isAdmin() && !LoginHelper.isTenantAdmin()) {
            return R.fail("无权限维护服务页配置");
        }
        service.save(bo);
        return R.ok();
    }
}
