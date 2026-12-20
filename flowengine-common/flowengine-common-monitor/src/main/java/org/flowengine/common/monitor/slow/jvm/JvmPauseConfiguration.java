package org.flowengine.common.monitor.slow.jvm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;

import javax.sql.DataSource;

/**
 * JVM GC 停顿留痕装配。
 *
 * <p>20261219-chenweihua：以 AutoConfiguration 方式装配，引入 monitor jar 即生效；
 * {@code flowengine.slow-log.jvm.enabled=false} 时整体不装配。
 */
@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(JvmPauseProperties.class)
@ConditionalOnProperty(prefix = "flowengine.slow-log.jvm", name = "enabled", havingValue = "true", matchIfMissing = true)
public class JvmPauseConfiguration {

    /** 异步落库器（有界队列，写库失败不影响 GC 通知线程） */
    @Bean
    @ConditionalOnMissingBean
    public JvmPauseWriter jvmPauseWriter(DataSource dataSource, JvmPauseProperties properties) {
        return new JvmPauseWriter(dataSource, properties);
    }

    /** 查询服务（JdbcTemplate 直查，绕过 MyBatis 插件避免自采集） */
    @Bean
    @ConditionalOnMissingBean
    public JvmPauseQueryService jvmPauseQueryService(DataSource dataSource) {
        return new JvmPauseQueryService(dataSource);
    }

    /**
     * GC 停顿监听器：启动即向各 GarbageCollectorMXBean 挂通知监听。
     *
     * <p><b>必须 {@code @Lazy(false)}</b>：本项目开了 {@code spring.main.lazy-initialization=true}，
     * 该 Bean 没有业务注入点，懒加载下永远不会被实例化、监听也就不会挂载，
     * 表现为接口可用但表里永远没有记录。
     */
    @Bean
    @Lazy(false)
    @ConditionalOnMissingBean
    public JvmGcPauseMonitor jvmGcPauseMonitor(JvmPauseWriter writer, JvmPauseProperties properties) {
        log.info("[JVM停顿] 装配 GC 停顿监听：threshold={}ms queueCapacity={} retentionDays={}",
                properties.getPauseThresholdMs(), properties.getQueueCapacity(), properties.getRetentionDays());
        return new JvmGcPauseMonitor(writer, properties);
    }
}
