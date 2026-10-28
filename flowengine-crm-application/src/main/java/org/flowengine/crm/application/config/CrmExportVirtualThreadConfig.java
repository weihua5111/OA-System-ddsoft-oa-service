package org.flowengine.crm.application.config;

import org.flowengine.crm.application.export.CrmExportTaskExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * CRM 导出任务虚拟线程配置（JDK 25）。
 *
 * <p>20261026-chenweihua：全量导出是「落文件 + 查库」的 I/O 型长任务，
 * 用虚拟线程跑最合适（每个任务约占 1KB 栈，比平台线程小三个数量级）。
 *
 * <p><b>用模块独立线程池而不是 Spring 默认的 {@code @Async} 线程池</b>：
 * 默认线程池是全项目共用的，一个慢任务把队列占满，
 * 别的模块的异步任务全被拖住；导出这种动辄几十秒的任务更不能占公共资源。
 */
@Configuration
public class CrmExportVirtualThreadConfig {

    private static final Logger log = LoggerFactory.getLogger(CrmExportVirtualThreadConfig.class);

    /**
     * 导出任务虚拟线程池。
     *
     * <p>适用：CRM 全量导出的文件生成（取数 + 写 CSV）。
     *
     * <p>20261026-chenweihua：对外暴露的是 {@link CrmExportTaskExecutor} 而不是裸的
     * {@link ExecutorService} —— 容器里有多个同类型 Bean，按类型注入会歧义，
     * 包一层专属类型后构造注入就能唯一确定是哪个池。
     */
    @Bean("crmExportTaskExecutor")
    public CrmExportTaskExecutor crmExportTaskExecutor() {
        ThreadFactory factory = virtualThreadFactory("crm-export");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[CRM] 导出任务虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return new CrmExportTaskExecutor(executor);
    }

    /** 虚拟线程工厂：带名字便于排查线程栈 */
    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }
}
