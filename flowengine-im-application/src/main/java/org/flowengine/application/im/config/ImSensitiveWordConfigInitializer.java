package org.flowengine.application.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImSensitiveWordManagementService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * IM敏感词配置初始化
 * <p>
 * 应用启动时从数据库加载敏感词库
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImSensitiveWordConfigInitializer implements CommandLineRunner {

    private final ImSensitiveWordManagementService managementService;

    @Override
    public void run(String... args) {
        try {
            managementService.loadSensitiveWordsFromDatabase();
            log.info("[SensitiveWord] 敏感词库初始化完成");
        } catch (Exception e) {
            log.error("[SensitiveWord] 敏感词库初始化失败: {}", e.getMessage(), e);
        }
    }
}
