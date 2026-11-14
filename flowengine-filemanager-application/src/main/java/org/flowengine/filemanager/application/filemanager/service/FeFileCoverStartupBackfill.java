package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 20261114-chenweihua：存量封面补生成的一次性开关。
 *
 * <p>历史文件在上线封面功能前没有 cover_url，需要通过
 * {@code POST /fe/file/cover/backfill} 补一遍。该接口要求登录，部署脚本/运维手里
 * 不一定有可用 token，所以提供这个启动开关：带有
 * {@code flowengine.file.cover.backfill-on-startup=true} 启动时自动跑一次，
 * 跑完看日志「存量封面补生成完成」即可。</p>
 *
 * <p>任务本身是幂等的，但会占用转换资源，**跑完请把这个开关关掉**（默认 false）。</p>
 *
 * @author chenweihua
 * @since 2026-11-14
 */
@Slf4j
@Component
public class FeFileCoverStartupBackfill implements ApplicationRunner {

    private final FeFileCoverService fileCoverService;
    private final boolean enabled;

    public FeFileCoverStartupBackfill(
            FeFileCoverService fileCoverService,
            @Value("${flowengine.file.cover.backfill-on-startup:false}") boolean enabled) {
        this.fileCoverService = fileCoverService;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        log.info("检测到 flowengine.file.cover.backfill-on-startup=true，开始存量封面补生成");
        fileCoverService.backfillCoversAsync();
    }
}
