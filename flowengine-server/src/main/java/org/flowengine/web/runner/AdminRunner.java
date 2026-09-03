package org.flowengine.web.runner;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * FlowEngine Admin 启动时任务执行器
 *
 * @author 陈伟华 Team
 */
@Slf4j
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 100)
public class AdminRunner implements ApplicationRunner {

    @Override
    public void run(ApplicationArguments args) throws Exception {
        log.info("【AdminRunner】FlowEngine 管理后台启动任务开始执行...");
        log.info("【AdminRunner】系统版本: 6.0.0");
        log.info("【AdminRunner】启动参数数量: {}", args.getSourceArgs().length);
        log.info("【AdminRunner】FlowEngine 管理后台启动任务执行完成");
    }
}
