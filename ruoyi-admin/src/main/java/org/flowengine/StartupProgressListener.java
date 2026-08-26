package org.flowengine;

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

import java.util.Map;

/**
 * 启动阶段进度打印。
 *
 * <p>Spring Boot 生命周期每个大阶段输出一行带耗时的进度，
 * 让 30~100 秒的启动过程不再是"静默空白"，随时知道当前卡在哪一步。
 * 与 {@link SlowBeanProbe} 搭配使用：本类管"大阶段"，
 * 慢 Bean 探针管"阶段内具体是哪个服务慢"。
 *
 * @author 陈伟华
 */
public class StartupProgressListener implements ApplicationListener<ApplicationEvent> {

    private static final String CYAN = "\033[36m";
    private static final String YELLOW = "\033[33m";
    private static final String RED = "\033[31m";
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
                String msg = ex.getMessage();
                System.out.println(RED + String.format("[启动失败] %s: %s", ex.getClass().getSimpleName(),
                        msg == null ? "(无详细信息,看上方堆栈)" : msg) + RESET);
            }
        }
        if (event instanceof ApplicationReadyEvent) {
            System.out.println(color + String.format("[启动进度] 全部就绪,总耗时 %.1fs(含端口检测等前置)", total) + RESET);
        }
    }
}
