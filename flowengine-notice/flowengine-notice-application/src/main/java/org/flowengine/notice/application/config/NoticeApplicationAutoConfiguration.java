package org.flowengine.notice.application.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.notice.application.service.NoticeApplicationService;
import org.flowengine.notice.application.service.impl.NoticeApplicationServiceImpl;
import org.flowengine.notice.domain.repository.notice.NoticeRepository;
import org.flowengine.notice.domain.service.notice.NoticeDomainService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * FlowEngine 通知公告 Application 层 Spring 配置
 *
 * <p>配置项前缀：flowengine.notice
 *
 * <p>此模块为 DDD Application 层，依赖 Domain 层服务。
 * 所有 @Bean 由 flowengine-notice-api 模块的 AutoConfiguration 汇总注册。
 *
 * @author 陈伟华
 * @since JDK 25
 * @date 2026-04-13
 */
@Slf4j
@AutoConfiguration
@EnableConfigurationProperties
public class NoticeApplicationAutoConfiguration {

    /**
     * 注册通知公告领域服务
     * <p>
     * NoticeDomainService 依赖 NoticeRepository，在 Infrastructure 层实现
     */
    @Bean
    public NoticeDomainService noticeDomainService(NoticeRepository noticeRepository) {
        log.info("[NoticeApplication] 注册 NoticeDomainService");
        return new NoticeDomainService(noticeRepository);
    }

    /**
     * 注册通知公告应用服务
     * <p>
     * NoticeApplicationServiceImpl 依赖 NoticeDomainService
     */
    @Bean
    public NoticeApplicationService noticeApplicationService(NoticeDomainService noticeDomainService) {
        log.info("[NoticeApplication] 注册 NoticeApplicationService");
        return new NoticeApplicationServiceImpl(noticeDomainService);
    }
}