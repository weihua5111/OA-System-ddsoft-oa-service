package org.flowengine;

import org.flowengine.common.redis.diagnostics.RedisConnectionDiagnostics;
import org.flowengine.common.redis.diagnostics.RedisDiagnosis;
import org.flowengine.common.redis.diagnostics.RedisTarget;
import org.springframework.boot.context.event.ApplicationContextInitializedEvent;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.boot.context.event.ApplicationFailedEvent;
import org.springframework.boot.context.event.ApplicationPreparedEvent;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.boot.context.event.ApplicationStartingEvent;
import org.springframework.boot.context.event.SpringApplicationEvent;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;

import java.util.Map;

/**
 * 启动阶段进度打印。
 *
 * <p>Spring Boot 生命周期每个大阶段输出一行带耗时的进度，
 * 让 30~100 秒的启动过程不再是"静默空白"，随时知道当前卡在哪一步。
 * 与 {@link SlowBeanProbe} 搭配使用：本类管"大阶段"，
 * 慢 Bean 探针管"阶段内具体是哪个服务慢"。
 *
 * <p>启动失败时，如果异常链里能定位到 Redis 连接失败，会直接打印
 * 一段白话诊断横幅（地址、原因、修复建议），而不是只甩一行
 * {@code ApplicationContextException: Failed to start bean 'redisMessageListenerContainer'}。
 *
 * @author 陈伟华
 */
public class StartupProgressListener implements ApplicationListener<ApplicationEvent>, EnvironmentAware {

    private static final String CYAN = "\033[36m";
    private static final String YELLOW = "\033[33m";
    private static final String RED = "\033[31m";
    private static final String RED_BOLD = "\033[1;31m";
    private static final String RESET = "\033[0m";

    private static final Map<Class<?>, String> STAGE_NAMES = Map.of(
        ApplicationStartingEvent.class, "Spring Boot 启动",
        ApplicationEnvironmentPreparedEvent.class, "环境/配置文件加载完成",
        ApplicationContextInitializedEvent.class, "IoC 容器创建完成",
        ApplicationPreparedEvent.class, "开始刷新容器 → 初始化 Bean(最耗时段)",
        ApplicationStartedEvent.class, "容器刷新完成,所有 Bean 就绪",
        ApplicationReadyEvent.class, "应用已就绪,可以访问",
        ApplicationFailedEvent.class, "启动失败"
    );

    private final long bootStart = System.currentTimeMillis();
    private long lastMark = bootStart;

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void onApplicationEvent(ApplicationEvent event) {
        if (!(event instanceof SpringApplicationEvent)) {
            return;
        }
        long now = System.currentTimeMillis();
        double total = (now - bootStart) / 1000.0;
        double gap = (now - lastMark) / 1000.0;
        lastMark = now;

        String name = STAGE_NAMES.getOrDefault(event.getClass(), event.getClass().getSimpleName());
        String color = event instanceof ApplicationFailedEvent ? RED
                : event instanceof ApplicationReadyEvent ? YELLOW : CYAN;
        System.out.println(color + String.format("[启动进度 %6.1fs | 本阶段 %5.1fs] %s", total, gap, name) + RESET);

        if (event instanceof ApplicationFailedEvent failed) {
            Throwable ex = failed.getException();
            if (ex != null) {
                // 优先识别 Redis 连接失败，打印友好诊断横幅
                if (tryPrintRedisDiagnosis(ex)) {
                    // Redis 诊断已打印，不再重复打干巴巴的异常类名
                    System.out.println(RED + "[启动失败] Redis 连接异常导致应用退出，详细诊断见上方红框" + RESET);
                } else {
                    String msg = ex.getMessage();
                    System.out.println(RED + String.format("[启动失败] %s: %s", ex.getClass().getSimpleName(),
                            msg == null ? "(无详细信息,看上方堆栈)" : msg) + RESET);
                }
            }
        }
        if (event instanceof ApplicationReadyEvent) {
            System.out.println(color + String.format("[启动进度] 全部就绪,总耗时 %.1fs(含端口检测等前置)", total) + RESET);
        }
    }

    /**
     * 如果异常链里能定位到 Redis 连接失败，就跑一次实时探测并打印白话诊断横幅。
     *
     * @return true=识别为 Redis 问题并已打印；false=不是 Redis 问题，调用方走原有逻辑
     */
    private boolean tryPrintRedisDiagnosis(Throwable root) {
        Throwable redisFailure = RedisConnectionDiagnostics.findRedisFailure(root);
        if (redisFailure == null) {
            return false;
        }
        try {
            RedisTarget target = RedisTarget.from(environment);
            RedisDiagnosis diagnosis = RedisConnectionDiagnostics.diagnose(target, redisFailure);
            String banner = RedisConnectionDiagnostics.render(diagnosis, target,
                    "Spring Bean 启动失败", redisFailure);
            // 用红色加粗包裹，让用户在控制台一眼看到
            System.out.println(RED_BOLD + banner + RESET);
        } catch (Exception e) {
            // 诊断本身不能把启动流程搞崩，兜底退化成原始提示
            System.out.println(RED + "[启动失败] 检测到 Redis 连接异常（诊断器自身出错：" + e.getMessage() + "）" + RESET);
        }
        return true;
    }
}
