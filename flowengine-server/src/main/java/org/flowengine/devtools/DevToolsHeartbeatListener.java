package org.flowengine.devtools;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.atomic.AtomicLong;

/**
 * devtools 热重启可视化心跳\uff08精简版\uff09\u3002
 *
 * <p>20260801-新增：让开发者改完代码后无需重启也能确认"devtools 已经触发重启、新代码已生效"\u3002
 *
 * <p>20260827-精简：删除首次启动时的 9 行大横幅\uff08与 StartupProgressListener / 启动成功 banner 重复\uff0c
 * 且 devtools 未装时只能打 "❌ NO" 没意义\uff09\u3002仅在 devtools 真触发容器热重启时才打 1 行简短提示\u3002
 *
 * <p>两个开关:
 *   flowengine.devtools.enabled    总开关
 *   flowengine.devtools.heartbeat  重启 banner\uff08默认 true\uff09
 *
 * <p>20261019-安全加固（SEC-17-08）：本类与 {@code DevToolsRequestTraceFilter} 读的是
 * <b>同一个</b> {@code flowengine.devtools.enabled} 键，此前两处声明的默认值并不一致
 * （本类 true、过滤器 true→改为 false）。共用一个开关却给两个默认值，
 * 会出现「以为关掉了 devtools、实际只关掉一半」的状态，排查时极易误判。
 * 现统一为 false，并同样加 {@code @Profile("!prod")}：
 * 两个 devtools 组件要么一起注册、要么一起不注册。
 * <p>需要时在 application-dev.yml 显式打开（键名无 {@code .enabled} 后缀）：
 * <pre>
 * flowengine:
 *   devtools:
 *     enabled: true
 *     heartbeat: true
 * </pre>
 *
 * @author devtools-auto (20260801)
 */
@Component
@Profile("!prod")
public class DevToolsHeartbeatListener {

    private static final String COLOR_GREEN = "\033[32m";
    private static final String COLOR_RESET = "\033[0m";

    private static final long JVM_START_TIME_MS = ManagementFactory.getRuntimeMXBean().getStartTime();
    private static final AtomicLong RESTART_COUNT = new AtomicLong(0);

    private volatile long lastSpringStartTimeMs = System.currentTimeMillis();
    private volatile boolean readyFired = false;

    /**
     * 20261019-安全加固（SEC-17-08）：默认值 true → false，与
     * {@code DevToolsRequestTraceFilter} 的同名键保持一致（共用一个开关只能有一个默认值）。
     */
    @Value("${flowengine.devtools.enabled:false}")
    private boolean devtoolsEnabled;

    @Value("${flowengine.devtools.heartbeat:true}")
    private boolean heartbeatEnabled;

    /** 20260827-DCEVM 检测开关已废弃\uff0c保留 @Value 避免 yml 解析报错 */
    @Value("${flowengine.devtools.dcevm-detect:true}")
    @SuppressWarnings("unused")
    private boolean dcevmDetectEnabled = true;

    /** 20260827-Environment 已不再使用\uff0c保留 @Autowired 以允 bean 装配失败 */
    @Autowired
    @SuppressWarnings("unused")
    private Environment environment;

    /** 20260827-精简：仅更新内部计数器\uff0c不再打印 9 行大横幅 */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady(ApplicationReadyEvent event) {
        if (!devtoolsEnabled) return;
        RESTART_COUNT.incrementAndGet();
        readyFired = true;
        lastSpringStartTimeMs = System.currentTimeMillis();
    }

    /** 20260827-精简：仅 1 行输出\uff08原 8 行分隔线+时间+累计+JVM+完工+空行\uff09 */
    @EventListener(ContextRefreshedEvent.class)
    public void onContextRefreshed(ContextRefreshedEvent event) {
        if (!devtoolsEnabled || !heartbeatEnabled) return;
        if (!readyFired) return;
        long now = System.currentTimeMillis();
        long delta = now - lastSpringStartTimeMs;
        lastSpringStartTimeMs = now;
        RESTART_COUNT.incrementAndGet();
        long totalUptimeSec = (now - JVM_START_TIME_MS) / 1000;
        System.out.println(COLOR_GREEN + "\u267b DEVTOOLS RESTARTED #" + RESTART_COUNT.get()
                + "  \u00b7 \u8ddd\u4e0a\u6b21 " + delta + "ms  \u00b7 JVM " + totalUptimeSec + "s  \u00b7 "
                + new SimpleDateFormat("HH:mm:ss").format(new Date(now))
                + "  \u00b7 \u4f60\u7684\u6539\u52a8\u5df2\u751f\u6548" + COLOR_RESET);
    }

    public long getRestartCount() { return RESTART_COUNT.get(); }
    public long getJvmUptimeSec() { return (System.currentTimeMillis() - JVM_START_TIME_MS) / 1000; }
}
