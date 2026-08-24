package org.flowengine.dynamic.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 动态表单模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25 虚拟线程）：
 * - 使用虚拟线程处理动态表单高并发操作
 * - 适用于动态表单渲染、动态数据处理等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * - 虚拟线程按需创建，支撑高并发动态表单
 *
 * @author 陈伟华
 * @note 20260415-优化：JDK 25 全面支持虚拟线程，替代传统固定线程池
 */
@Configuration
public class DynamicVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(DynamicVirtualThreadConfig.class);

    /**
     * 动态表单处理虚拟线程池
     * - 适用：动态表单渲染、表单数据处理、表单校验
     */
    @Bean("dynamicFormVirtualThreadPool")
    public ExecutorService dynamicFormVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Dynamic] 动态表单处理虚拟线程池初始化完成");
        return executor;
    }

    /**
     * 动态数据查询线程池
     * - 适用：动态数据查询、动态报表生成
     */
    @Bean("dynamicQueryVirtualThreadPool")
    public ExecutorService dynamicQueryVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Dynamic] 动态数据查询虚拟线程池初始化完成");
        return executor;
    }
}
