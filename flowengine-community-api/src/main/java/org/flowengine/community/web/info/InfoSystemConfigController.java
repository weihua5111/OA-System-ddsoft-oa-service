package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.community.application.info.service.InfoSystemConfigService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 信息系统配置接口
 *
 */
@RestController
@RequestMapping("/fe/info-c/system")
@SaCheckLogin
public class InfoSystemConfigController {

    private final InfoSystemConfigService configService;

    public InfoSystemConfigController(InfoSystemConfigService configService) {
        this.configService = configService;
    }

    /**
     * 配置写入口原先无判定，任何登录用户都能覆写 home_config / publish_config，
     * 而 publish_config 决定全站文章的栏目归属，属于全局配置。与同包 InfoManageController 沿用
     * LoginHelper 管理员口径一致（模块内没有已注册的 info:* 权限点，新增未注册权限点会全员 403）。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 读取所有配置
     */
    @GetMapping("/config")
    @RateLimiter(name = "communityCommonLimiter")
    public R<Map<String, String>> getConfig() {
        return R.ok(configService.getAllConfig());
    }

    /**
     * 保存配置
     *
     * @param configKey   配置键（home_config / publish_config）
     * @param configValue 配置值（JSON 字符串）
     * @param remark      配置说明
     */
    @PostMapping("/config")
    public R<Void> saveConfig(@RequestParam String configKey,
                              @RequestParam String configValue,
                              @RequestParam(required = false) String remark) {
        if (!isAdminOperator()) {
            return R.fail("无权限修改信息系统配置");
        }
        configService.saveConfig(configKey, configValue, remark);
        return R.ok();
    }
}
