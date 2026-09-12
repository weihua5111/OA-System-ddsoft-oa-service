package org.flowengine.filemanager.application.filemanager.preview;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * kkFileView服务健康检查
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：应用启动时检查kkFileView服务是否可用
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KkFileViewHealthCheck implements CommandLineRunner {

    private final KkFileViewService kkFileViewService;
    private final KkFileViewProperties properties;

    @Override
    public void run(String... args) {
        if (!properties.isEnabled()) {
            log.info("kkFileView服务未启用，跳过健康检查");
            return;
        }

        log.info("开始检查kkFileView服务健康状态...");
        log.info("kkFileView服务地址: {}", properties.getServerUrl());

        boolean available = kkFileViewService.refreshAvailability();
        
        if (available) {
            log.info("✓ kkFileView服务健康检查成功，服务可用");
        } else {
            log.warn("✗ kkFileView服务健康检查失败，服务不可用");
            log.warn("文件预览将优先使用前端预览（Flyfish），不会反复探测 kk");
            log.warn("请检查kkFileView服务是否在 {} 启动", properties.getServerUrl());
        }
    }
}
