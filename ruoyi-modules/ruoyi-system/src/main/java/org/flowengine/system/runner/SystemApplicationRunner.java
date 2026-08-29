package org.flowengine.system.runner;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.websocket.limiter.WebSocketConnectionLimiter;
import org.flowengine.system.service.ISysOssConfigService;
import org.flowengine.system.service.ISysWebsocketConfigService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 初始化 system 模块对应业务数据
 *
 * @author 陈伟华
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class SystemApplicationRunner implements ApplicationRunner {

    private final ISysOssConfigService ossConfigService;
    private final ISysWebsocketConfigService websocketConfigService;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        ossConfigService.init();
        log.info("初始化OSS配置成功");

        // 初始化 WebSocket 限流配置
        initWebsocketConfig();
    }

    /**
     * 初始化 WebSocket 限流配置
     */
    private void initWebsocketConfig() {
        try {
            websocketConfigService.refreshConfigCache();
            var configs = websocketConfigService.selectWebsocketConfigList();
            if (configs != null && !configs.isEmpty()) {
                int globalMax = getConfigValue(configs, "websocket.max_global_connections", 10000);
                int userMax = getConfigValue(configs, "websocket.max_user_connections", 10);
                int ipMax = getConfigValue(configs, "websocket.max_ip_connections", 20);
                int rateLimit = getConfigValue(configs, "websocket.max_connections_per_minute", 10);
                WebSocketConnectionLimiter.updateConfigs(globalMax, userMax, ipMax, rateLimit);
                log.info("WebSocket 限流配置初始化成功: 全局={}, 用户={}, IP={}, 频率={}", globalMax, userMax, ipMax, rateLimit);
            }
        } catch (Exception e) {
            log.warn("WebSocket 限流配置初始化失败，使用默认值: {}", e.getMessage());
        }
    }

    private int getConfigValue(java.util.List configs, String key, int defaultValue) {
        for (Object config : configs) {
            try {
                var method = config.getClass().getMethod("getConfigKey");
                var value = method.invoke(config);
                if (key.equals(value)) {
                    var valueMethod = config.getClass().getMethod("getConfigValue");
                    var configValue = valueMethod.invoke(config);
                    if (configValue != null) {
                        return ((Number) configValue).intValue();
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return defaultValue;
    }

}
