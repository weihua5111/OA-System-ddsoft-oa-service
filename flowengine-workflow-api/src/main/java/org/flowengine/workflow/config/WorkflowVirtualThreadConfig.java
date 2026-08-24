package org.flowengine.workflow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 流程引擎虚拟线程配置
 * 
 * 【强制定义】所有高并发 I/O 操作必须使用虚拟线程
 * 
 * @author ChenWeihua
 * @since JDK 25
 */
@Configuration
public class WorkflowVirtualThreadConfig {

    /**
     * HTTP 调用虚拟线程池
     * 用于 RestTemplate、WebClient、Feign 等HTTP 调用
     */
    @Bean(name = "workflowHttpVirtualThreadPool")
    public ExecutorService httpVirtualThreadPool() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * 数据库查询虚拟线程池
     * 用于 MyBatis-Plus、JDBC 等数据库操作
     */
    @Bean(name = "workflowDbVirtualThreadPool")
    public ExecutorService dbVirtualThreadPool() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * 消息队列虚拟线程池
     * 用于 Kafka/RocketMQ 消息发送和消费
     */
    @Bean(name = "workflowMqVirtualThreadPool")
    public ExecutorService mqVirtualThreadPool() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * 异步任务虚拟线程池
     * 用于 @Async 注解的异步任务
     */
    @Bean(name = "workflowAsyncVirtualThreadPool")
    public ExecutorService asyncVirtualThreadPool() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * 文件 I/O 虚拟线程池
     * 用于文件读写、大文件处理
     */
    @Bean(name = "workflowFileVirtualThreadPool")
    public ExecutorService fileVirtualThreadPool() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * 缓存操作虚拟线程池
     * 用于 Redis/Memcached 缓存读写
     */
    @Bean(name = "workflowCacheVirtualThreadPool")
    public ExecutorService cacheVirtualThreadPool() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * 外部服务调用虚拟线程池
     * 用于第三方API调用（支付、短息、邮件）
     */
    @Bean(name = "workflowExternalVirtualThreadPool")
    public ExecutorService externalVirtualThreadPool() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * 统计查询虚拟线程池
     * 用于大量统计数据和查询操作
     */
    @Bean(name = "workflowStatisticsVirtualThreadPool")
    public ExecutorService statisticsVirtualThreadPool() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    // ==================== 护航模式：三级优先级线程池隔离====================

    /**
     * 高优先级线程池 - 审批提交等核心业务（核心线程20，最大50）
     * 用于：流程提交、审核通过/退回、加签减签等核心P0业务
     * 拒绝策略：Abort - 队列满直接拒绝，保障核心业务响应
     */
    @Bean("highPriorityVirtualThreadPool")
    public ExecutorService highPriorityVirtualThreadPool() {
        return new ThreadPoolExecutor(
            20, 50, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(2000),
            Thread.ofVirtual().name("hp-").factory(),
            new ThreadPoolExecutor.AbortPolicy()
        );
    }

    /**
     * 中优先级线程池 - 列表查询（核心线程10，最大30）
     * 用于：流程列表查询、待办任务查询、已办任务查询等中优先级业务
     * 拒绝策略：CallerRunsPolicy - 队列满由调用者执行，防止任务丢失
     */
    @Bean("mediumPriorityVirtualThreadPool")
    public ExecutorService mediumPriorityVirtualThreadPool() {
        return new ThreadPoolExecutor(
            10, 30, 30L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(1000),
            Thread.ofVirtual().name("mp-").factory(),
            new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    /**
     * 低优先级线程池 - 统计导出（核心线程2，最大5）
     * 用于：数据导出、统计分析、历史数据归档等可延迟业务
     * 拒绝策略：CallerRunsPolicy - 队列满由调用者执行，可能被限流降级
     */
    @Bean("lowPriorityVirtualThreadPool")
    public ExecutorService lowPriorityVirtualThreadPool() {
        return new ThreadPoolExecutor(
            2, 5, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(100),
            Thread.ofVirtual().name("lp-").factory(),
            new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }
}
