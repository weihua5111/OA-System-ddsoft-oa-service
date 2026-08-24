package org.flowengine.common.monitor.endpoint;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.util.*;

/**
 * FlowEngine 模块健康检查端点
 * <p>
 * 提供 /actuator/module-health 端点，返回各模块的启用状态和健康指标。
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@Configuration
@Slf4j
@Endpoint(id = "module-health")
public class ModuleHealthEndpoint {

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private Environment environment;

    @ReadOperation
    public ModuleHealthResponse getModuleHealth() {
        List<ModuleHealthInfo> modules = collectModuleHealth();

        ModuleHealthResponse response = new ModuleHealthResponse();
        response.setTotalModules(modules.size());
        response.setEnabledCount((int) modules.stream().filter(ModuleHealthInfo::isEnabled).count());
        response.setDisabledCount((int) modules.stream().filter(m -> !m.isEnabled()).count());
        response.setModules(modules);

        log.debug("【ModuleHealthEndpoint】返回模块健康状态: total={}, enabled={}, disabled={}",
                response.getTotalModules(), response.getEnabledCount(), response.getDisabledCount());

        return response;
    }

    private List<ModuleHealthInfo> collectModuleHealth() {
        // 从配置中推断模块状态
        Set<String> allModules = new LinkedHashSet<>();
        String[] commonModules = {
                "im", "notice", "workflow", "form", "market",
                "home", "portal", "carousel", "tool", "search",
                "community", "oaproject", "filemanager", "cms",
                "admin", "adapter", "application", "infrastructure",
                "im.application", "oaproject.application"
        };

        for (String module : commonModules) {
            String key = "flowengine." + module + ".enabled";
            try {
                String value = environment.getProperty(key);
                if (value != null || environment.containsProperty(key)) {
                    allModules.add(module);
                }
            } catch (Exception e) {
                // 忽略
            }
        }

        // 收集每个模块的状态
        List<ModuleHealthInfo> moduleList = new ArrayList<>();
        for (String module : allModules) {
            ModuleHealthInfo info = new ModuleHealthInfo();
            info.setModule(module);
            info.setEnabled(!"false".equalsIgnoreCase(environment.getProperty("flowengine." + module + ".enabled")));
            info.setConfigKey("flowengine." + module + ".enabled");

            // 收集相关配置指标
            collectModuleMetrics(info, module);

            moduleList.add(info);
        }

        return moduleList;
    }

    private void collectModuleMetrics(ModuleHealthInfo info, String module) {
        // 收集该模块相关的 metrics
        Map<String, Object> metrics = new HashMap<>();

        try {
            meterRegistry.getMeters().forEach(meter -> {
                String name = meter.getId().getName();
                if (name.contains(module) || name.contains("flowengine")) {
                    // 收集计数类指标
                    if (meter instanceof io.micrometer.core.instrument.Counter) {
                        Counter counter = (Counter) meter;
                        String tagValue = meter.getId().getTag("module");
                        if (module.equals(tagValue)) {
                            metrics.put(name + "_count", counter.count());
                        }
                    }
                }
            });
        } catch (Exception e) {
            log.warn("【ModuleHealthEndpoint】收集模块 {} 的指标时发生错误: {}", module, e.getMessage());
        }

        info.setMetrics(metrics);
    }

    @Data
    public static class ModuleHealthResponse {
        private int totalModules;
        private int enabledCount;
        private int disabledCount;
        private List<ModuleHealthInfo> modules;
    }

    @Data
    public static class ModuleHealthInfo {
        private String module;
        private boolean enabled;
        private String configKey;
        private Map<String, Object> metrics;
    }
}