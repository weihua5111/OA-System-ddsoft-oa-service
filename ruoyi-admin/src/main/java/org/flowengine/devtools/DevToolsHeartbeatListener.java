package org.flowengine.devtools;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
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
 * @author devtools-auto (20260801)
 */
@Component
public class DevToolsHeartbeatListener {

    private static final String COLOR_GREEN = "\033[32m";
    private static final String COLOR_RESET = "\033[0m";

    private static final long JVM_START_TIME_MS = ManagementFactory.getRuntimeMXBean().getStartTime();
    private static final AtomicLong RESTART_COUNT = new AtomicLong(0);

    private volatile long lastSpringStartTimeMs = System.currentTimeMillis();
    private volatile boolean readyFired = false;

    @Value("${flowengine.devtools.enabled:true}")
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
