package org.flowengine.studio.infrastructure.config;

import org.flowengine.studio.domain.collab.CollabEditLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 协同编辑锁装配。
 *
 * <p>领域层按 ADR-0006 不带 Spring stereotype， bean 由基础设施侧声明。
 * 单例语义与原 @Component 一致——锁表是进程内状态，必须全应用共用一个实例。
 */
@Configuration
public class StudioCollabConfig {

    @Bean
    public CollabEditLock collabEditLock() {
        return new CollabEditLock();
    }
}