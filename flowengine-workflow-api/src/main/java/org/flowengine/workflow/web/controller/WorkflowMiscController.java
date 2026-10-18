package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.util.*;

/**
 * 杂项功能控制器
 * 提供系统健康检查、版本信息、系统配置和环境变量等接口
 */
@Slf4j
@RestController
@RequestMapping("/workflow/misc")
@Tag(name = "杂项功能", description = "系统杂项功能接口 - 健康检查、版本信息、配置、环境变量")
public class WorkflowMiscController {

    private final Environment environment;

    @Value("${spring.application.name:flowengine-workflow}")
    private String applicationName;

    @Value("${server.port:8080}")
    private String serverPort;

    @Value("${flowengine.version:1.0.0}")
    private String projectVersion;

    public WorkflowMiscController(Environment environment) {
        this.environment = environment;
    }

    /**
     * 健康检查
     * 返回系统健康状态，包括运行时长、内存使用等信息
     * 20260507-修复：添加 @SaIgnore，允许未认证访问（登录前后都需要健康检查）
     */
    @SaIgnore
    @GetMapping("/health")
    @Operation(summary = "健康检查", description = "获取系统健康状态，包括运行时长、内存使用等信息")
    public R<Map<String, Object>> health() {
        log.debug("执行健康检查");

        Map<String, Object> health = new LinkedHashMap<>();
        health.put("status", "UP");
        health.put("timestamp", System.currentTimeMillis());

        // JVM运行时信息
        long uptime = ManagementFactory.getRuntimeMXBean().getUptime();
        health.put("uptime", uptime);
        health.put("uptimeText", formatUptime(uptime));

        // 内存信息
        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heapUsage = memoryMXBean.getHeapMemoryUsage();
        MemoryUsage nonHeapUsage = memoryMXBean.getNonHeapMemoryUsage();

        Map<String, Object> memory = new LinkedHashMap<>();
        memory.put("heapUsed", heapUsage.getUsed());
        memory.put("heapCommitted", heapUsage.getCommitted());
        memory.put("heapMax", heapUsage.getMax());
        memory.put("heapUsedPercent", heapUsage.getUsed() * 100 / heapUsage.getCommitted());
        memory.put("nonHeapUsed", nonHeapUsage.getUsed());
        memory.put("nonHeapCommitted", nonHeapUsage.getCommitted());
        health.put("memory", memory);

        // 线程信息
        int threadCount = ManagementFactory.getThreadMXBean().getThreadCount();
        int peakThreadCount = ManagementFactory.getThreadMXBean().getPeakThreadCount();
        Map<String, Object> threads = new LinkedHashMap<>();
        threads.put("count", threadCount);
        threads.put("peakCount", peakThreadCount);
        health.put("threads", threads);

        // 系统信息
        Runtime runtime = Runtime.getRuntime();
        int availableProcessors = runtime.availableProcessors();
        Map<String, Object> system = new LinkedHashMap<>();
        system.put("availableProcessors", availableProcessors);
        system.put("freeMemory", runtime.freeMemory());
        system.put("totalMemory", runtime.totalMemory());
        system.put("maxMemory", runtime.maxMemory());
        health.put("system", system);

        return R.ok(health);
    }

    /**
     * 版本信息
     * 返回Spring Boot版本、Java版本、项目版本等信息
     * 20261017-R2B(R2-060)：移除 @SaIgnore，版本/profile 不再匿名暴露，需登录访问。
     */
    @GetMapping("/version")
    @Operation(summary = "版本信息", description = "获取系统版本信息，包括Spring Boot、Java、项目版本等")
    public R<Map<String, Object>> version() {
        log.debug("获取版本信息");

        Map<String, Object> versionInfo = new LinkedHashMap<>();
        versionInfo.put("project", applicationName);
        versionInfo.put("projectVersion", projectVersion);
        versionInfo.put("springBootVersion", SpringBootVersion.getVersion());
        versionInfo.put("javaVersion", System.getProperty("java.version"));
        versionInfo.put("javaVendor", System.getProperty("java.vendor"));
        versionInfo.put("javaHome", System.getProperty("java.home"));
        versionInfo.put("osName", System.getProperty("os.name"));
        versionInfo.put("osVersion", System.getProperty("os.version"));
        versionInfo.put("osArch", System.getProperty("os.arch"));

        return R.ok(versionInfo);
    }

    /**
     * 获取系统配置
     * 从环境变量和配置文件中读取系统配置信息
     */
    @GetMapping("/config")
    @Operation(summary = "系统配置", description = "获取系统配置信息")
    public R<Map<String, Object>> config() {
        // 20261017-R2B(R2-059)：DB 用户名/URL/系统配置仅管理员可读，system:config:read 未注册，内联管理员守卫
        assertConfigAdmin();
        log.debug("获取系统配置");

        Map<String, Object> config = new LinkedHashMap<>();

        // 应用配置
        Map<String, Object> appConfig = new LinkedHashMap<>();
        appConfig.put("name", applicationName);
        appConfig.put("port", serverPort);
        appConfig.put("version", projectVersion);
        appConfig.put("profile", environment.getProperty("spring.profiles.active", "default"));
        config.put("application", appConfig);

        // 数据库配置（不包含密码）
        Map<String, Object> dbConfig = new LinkedHashMap<>();
        dbConfig.put("url", maskSensitive(environment.getProperty("spring.datasource.url", "")));
        dbConfig.put("driverClassName", environment.getProperty("spring.datasource.driver-class-name", ""));
        dbConfig.put("username", environment.getProperty("spring.datasource.username", ""));
        config.put("database", dbConfig);

        // Flowable配置
        Map<String, Object> flowableConfig = new LinkedHashMap<>();
        flowableConfig.put("databaseSchemaUpdate", environment.getProperty("flowable.database-schema-update", ""));
        flowableConfig.put("asyncExecutorEnabled", environment.getProperty("flowable.async.executor.enabled", ""));
        config.put("flowable", flowableConfig);

        // 文件存储配置
        Map<String, Object> storageConfig = new LinkedHashMap<>();
        storageConfig.put("type", environment.getProperty("flowengine.storage.type", "local"));
        storageConfig.put("endpoint", environment.getProperty("flowengine.storage.endpoint", ""));
        config.put("storage", storageConfig);

        return R.ok(config);
    }

    /**
     * 获取环境变量
     * 返回系统环境变量，敏感字段进行脱敏处理
     */
    @GetMapping("/environment")
    @Operation(summary = "环境变量", description = "获取系统环境变量（敏感字段已脱敏）")
    public R<Map<String, Object>> environment() {
        // 20261017-R2B(R2-059)：Java 系统属性/环境变量仅管理员可读，内联管理员守卫
        assertConfigAdmin();
        log.debug("获取环境变量");

        Map<String, Object> envInfo = new LinkedHashMap<>();
        envInfo.put("timestamp", System.currentTimeMillis());

        // Java系统属性
        Properties props = System.getProperties();
        Map<String, String> systemProps = new LinkedHashMap<>();
        systemProps.put("java.version", props.getProperty("java.version"));
        systemProps.put("java.vendor", props.getProperty("java.vendor"));
        systemProps.put("java.home", props.getProperty("java.home"));
        systemProps.put("java.class.version", props.getProperty("java.class.version"));
        systemProps.put("os.name", props.getProperty("os.name"));
        systemProps.put("os.arch", props.getProperty("os.arch"));
        systemProps.put("os.version", props.getProperty("os.version"));
        systemProps.put("user.name", props.getProperty("user.name"));
        systemProps.put("user.dir", props.getProperty("user.dir"));
        systemProps.put("user.timezone", props.getProperty("user.timezone"));
        systemProps.put("file.encoding", props.getProperty("file.encoding"));
        envInfo.put("systemProperties", systemProps);

        // 敏感环境变量列表
        Set<String> sensitiveKeys = new HashSet<>(Arrays.asList(
                "password", "secret", "token", "key", "credential", "auth",
                "PASSWORD", "SECRET", "TOKEN", "KEY", "CREDENTIAL", "AUTH",
                "private", "PRIVATE", "access", "ACCESS", "api_key", "API_KEY"
        ));

        // 环境变量（脱敏）
        Map<String, String> envVars = new LinkedHashMap<>();
        Map<String, String> env = System.getenv();
        for (Map.Entry<String, String> entry : env.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (isSensitiveKey(key, sensitiveKeys)) {
                envVars.put(key, maskSensitive(value));
            } else {
                envVars.put(key, value);
            }
        }
        envInfo.put("environmentVariables", envVars);

        return R.ok(envInfo);
    }

    /**
     * 20261017-R2B(R2-059)：系统配置/环境变量读取，system:config:read 未注册，内联管理员守卫。
     */
    private void assertConfigAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限查看系统配置与环境信息，请联系管理员");
        }
    }

    /**
     * 判断是否为敏感Key
     */
    private boolean isSensitiveKey(String key, Set<String> sensitiveKeys) {
        key = key.toLowerCase();
        for (String sensitive : sensitiveKeys) {
            if (key.contains(sensitive.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 脱敏处理
     */
    private String maskSensitive(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        int length = value.length();
        if (length <= 4) {
            return "****";
        }
        return value.substring(0, 2) + "****" + value.substring(length - 2);
    }

    /**
     * 格式化运行时长
     */
    private String formatUptime(long uptime) {
        long days = uptime / (1000 * 60 * 60 * 24);
        long hours = (uptime % (1000 * 60 * 60 * 24)) / (1000 * 60 * 60);
        long minutes = (uptime % (1000 * 60 * 60)) / (1000 * 60);
        long seconds = (uptime % (1000 * 60)) / 1000;

        StringBuilder sb = new StringBuilder();
        if (days > 0) {
            sb.append(days).append("d ");
        }
        if (hours > 0 || days > 0) {
            sb.append(hours).append("h ");
        }
        if (minutes > 0 || hours > 0 || days > 0) {
            sb.append(minutes).append("m ");
        }
        sb.append(seconds).append("s");
        return sb.toString();
    }

    /**
     * Spring Boot版本获取工具类
     */
    private static class SpringBootVersion {
        private static final String VERSION;

        static {
            String version = "Unknown";
            try {
                Class<?> clazz = Class.forName("org.springframework.boot.SpringBootVersion");
                java.lang.reflect.Method method = clazz.getMethod("getVersion");
                version = (String) method.invoke(null);
            } catch (Exception e) {
                // ignore
            }
            VERSION = version;
        }

        public static String getVersion() {
            return VERSION;
        }
    }
}
