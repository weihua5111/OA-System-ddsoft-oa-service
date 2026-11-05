package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.info.service.InfoSystemConfigService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 信息系统配置接口
 *
 * @author flowengine
 * @since JDK 25
 */
@RestController
@RequestMapping("/fe/info-c/system")
public class InfoSystemConfigController {

    private final InfoSystemConfigService configService;

    public InfoSystemConfigController(InfoSystemConfigService configService) {
        this.configService = configService;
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
        configService.saveConfig(configKey, configValue, remark);
        return R.ok();
    }
}
