package org.flowengine.common.monitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;

import java.util.*;
import java.util.stream.Collectors;

/**
 * FlowEngine 模块启动状态监听器
 * <p>
 * 监听应用启动事件，自动收集各模块的配置开关状态并上报到健康指标系统。
 * <p>
 * 配置前缀：
 * <ul>
 *   <li>flowengine.*.enabled - 模块启用开关</li>
 *   <li>flowengine.monitor.enabled - 健康监控开关（默认true）</li>
 * </ul>
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@Configuration
public class ModuleStartupListener {

    private static final Logger log = LoggerFactory.getLogger(ModuleStartupListener.class);

    /**
     * 监听应用启动完成事件，收集模块状态
     */
    @Configuration
    @Order(100)
    static class ModuleStatusCollector implements ApplicationListener<ApplicationStartedEvent> {

        @Autowired
        private Environment env;

        @Override
        public void onApplicationEvent(ApplicationStartedEvent event) {
            log.info("【ModuleStartupListener】开始收集模块状态...");

            // 收集所有 flowengine.*.enabled 配置
            Set<String> modules = Arrays.stream(env.getActiveProfiles())
                    .flatMap(profile -> {
                        try {
                            return Arrays.stream(env.getProperty("flowengine.modules", "").split(","));
                        } catch (Exception e) {
                            return java.util.stream.Stream.empty();
                        }
                    })
                    .filter(s -> !s.isBlank())
                    .collect(Collectors.toSet());

            // 如果没有配置模块列表，则尝试从配置中推断
            if (modules.isEmpty()) {
                modules = inferModulesFromConfiguration(env);
            }

            log.info("【ModuleStartupListener】发现 {} 个模块配置", modules.size());
        }

        private Set<String> inferModulesFromConfiguration(Environment env) {
            // 尝试从 application.yml 推断已注册的模块
            Set<String> modules = new HashSet<>();

            // 常见的业务模块名称
            String[] commonModules = {
                    "im", "notice", "workflow", "form", "market",
                    "home", "portal", "carousel", "tool", "search",
                    "community", "oaproject", "filemanager", "cms",
                    "admin", "adapter", "application", "infrastructure"
            };

            for (String module : commonModules) {
                String key = "flowengine." + module + ".enabled";
                try {
                    String value = env.getProperty(key);
                    if (value != null) {
                        modules.add(module);
                        ModuleHealthIndicator.registerModule(module, !"false".equalsIgnoreCase(value));
                    }
                } catch (Exception e) {
                    // 忽略无法读取的配置
                }
            }

            return modules;
        }
    }

    /**
     * 监听应用就绪事件，输出模块启动汇总
     */
    @Configuration
    @Order(200)
    static class ModuleStartupSummary implements ApplicationListener<ApplicationReadyEvent> {

        @Override
        public void onApplicationEvent(ApplicationReadyEvent event) {
            log.info("【ModuleStartupListener】应用已就绪，所有模块启动完成");
        }
    }
}