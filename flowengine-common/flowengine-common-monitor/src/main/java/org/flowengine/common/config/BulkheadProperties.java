package org.flowengine.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 舱壁模式配置属性
 *
 * <p>用于配置三个优先级的线程池参数，实现任务隔离。
 * 配置前缀: flowengine.bulkhead
 *
 * @author 陈伟华
 * @see BulkheadExecutorConfig
 */
@Data
@ConfigurationProperties(prefix = "flowengine.bulkhead")
public class BulkheadProperties {

    /**
     * 是否启用舱壁模式
     */
    private boolean enabled = true;

    // ==================== 高优先级线程池配置 ====================

    /**
     * 高优先级线程池核心线程数
     * <p>默认值: 10，适用于核心业务、实时响应场景
     */
    private int highCoreSize = 10;

    /**
     * 高优先级线程池最大线程数
     * <p>默认值: 50
     */
    private int highMaxSize = 50;

    /**
     * 高优先级线程池队列容量
     * <p>默认值: 1000
     */
    private int highQueueCapacity = 1000;

    /**
     * 高优先级线程池空闲时间(秒)
     * <p>默认值: 60
     */
    private int highKeepAliveSeconds = 60;

    // ==================== 普通优先级线程池配置 ====================

    /**
     * 普通优先级线程池核心线程数
     * <p>默认值: 5，适用于常规业务处理
     */
    private int normalCoreSize = 5;

    /**
     * 普通优先级线程池最大线程数
     * <p>默认值: 20
     */
    private int normalMaxSize = 20;

    /**
     * 普通优先级线程池队列容量
     * <p>默认值: 500
     */
    private int normalQueueCapacity = 500;

    /**
     * 普通优先级线程池空闲时间(秒)
     * <p>默认值: 60
     */
    private int normalKeepAliveSeconds = 60;

    // ==================== 低优先级线程池配置 ====================

    /**
     * 低优先级线程池核心线程数
     * <p>默认值: 2，适用于后台任务、批处理
     */
    private int lowCoreSize = 2;

    /**
     * 低优先级线程池最大线程数
     * <p>默认值: 10
     */
    private int lowMaxSize = 10;

    /**
     * 低优先级线程池队列容量
     * <p>默认值: 2000
     */
    private int lowQueueCapacity = 2000;

    /**
     * 低优先级线程池空闲时间(秒)
     * <p>默认值: 30
     */
    private int lowKeepAliveSeconds = 30;

    // ==================== 全局默认异步线程池配置 ====================

    /**
     * 全局默认线程池核心线程数
     * <p>默认值: 20，适用于通用异步任务处理
     */
    private int defaultCoreSize = 20;

    /**
     * 全局默认线程池最大线程数
     * <p>默认值: 50
     */
    private int defaultMaxSize = 50;

    /**
     * 全局默认线程池队列容量
     * <p>默认值: 2000
     */
    private int defaultQueueCapacity = 2000;

    /**
     * 全局默认线程池空闲时间(秒)
     * <p>默认值: 60
     */
    private int defaultKeepAliveSeconds = 60;
}
