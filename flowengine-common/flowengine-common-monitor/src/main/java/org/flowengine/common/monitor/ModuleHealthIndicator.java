package org.flowengine.common.monitor;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * FlowEngine 模块健康指标上报器
 * <p>
 * 在应用启动时自动收集并上报各模块的启动状态、开关状态等信息到 Micrometer metrics。
 * <p>
 * 配置开关：flowengine.monitor.enabled（默认true）
 *
 * <p>指标说明：
 * <ul>
 *   <li>flowengine_module_enabled_total: 各模块启用状态计数器</li>
 *   <li>flowengine_module_startup_duration_seconds: 模块启动耗时分布</li>
 *   <li>flowengine_module_status: 模块状态 (1=启用, 0=禁用)</li>
 * </ul>
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@AutoConfiguration
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.monitor", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ModuleHealthIndicator {

    private static final Map<String, ModuleInfo> MODULE_REGISTRY = new ConcurrentHashMap<>();
    private static final AtomicBoolean STARTUP_REPORTED = new AtomicBoolean(false);

    @Autowired
    private MeterRegistry meterRegistry;

    @Bean
    @Order(Integer.MAX_VALUE)
    public ApplicationRunner moduleHealthReporter() {
        return args -> {
            if (!STARTUP_REPORTED.compareAndSet(false, true)) {
                return;
            }

            log.info("【ModuleHealthIndicator】开始上报模块健康指标...");

            MODULE_REGISTRY.forEach((moduleName, moduleInfo) -> {
                // 上报模块启用状态
                Counter.builder("flowengine_module_enabled_total")
                        .tag("module", moduleName)
                        .tag("status", moduleInfo.enabled ? "enabled" : "disabled")
                        .register(meterRegistry)
                        .increment();

                // 上报模块状态 Gauge (1=启用, 0=禁用)
                Gauge.builder("flowengine_module_status", moduleInfo, info -> info.enabled ? 1.0 : 0.0)
                        .tag("module", moduleName)
                        .description("模块启用状态 (1=启用, 0=禁用)")
                        .register(meterRegistry);

                // 上报模块启动耗时
                if (moduleInfo.startupTimeMs > 0) {
                    Gauge.builder("flowengine_module_startup_duration_seconds", moduleInfo, info -> info.startupTimeMs / 1000.0)
                            .tag("module", moduleName)
                            .description("模块启动耗时（秒）")
                            .register(meterRegistry);
                }

                log.info("【ModuleHealthIndicator】模块 {} 已上报: enabled={}, startupTime={}ms",
                        moduleName, moduleInfo.enabled, moduleInfo.startupTimeMs);
            });

            log.info("【ModuleHealthIndicator】模块健康指标上报完成，共上报 {} 个模块", MODULE_REGISTRY.size());
        };
    }

    /**
     * 注册模块信息
     *
     * @param moduleName 模块名称
     * @param enabled 是否启用
     */
    public static void registerModule(String moduleName, boolean enabled) {
        registerModule(moduleName, enabled, 0);
    }

    /**
     * 注册模块信息（带启动耗时）
     *
     * @param moduleName 模块名称
     * @param enabled 是否启用
     * @param startupTimeMs 启动耗时（毫秒）
     */
    public static void registerModule(String moduleName, boolean enabled, long startupTimeMs) {
        MODULE_REGISTRY.compute(moduleName, (k, v) -> {
            if (v == null) {
                return new ModuleInfo(moduleName, enabled, startupTimeMs);
            } else {
                v.enabled = enabled;
                v.startupTimeMs = startupTimeMs;
                return v;
            }
        });
    }

    /**
     * 模块信息内部类
     */
    private static class ModuleInfo {
        volatile boolean enabled;
        volatile long startupTimeMs;

        ModuleInfo(String name, boolean enabled, long startupTimeMs) {
            this.enabled = enabled;
            this.startupTimeMs = startupTimeMs;
        }
    }
}