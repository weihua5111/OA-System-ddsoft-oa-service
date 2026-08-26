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
 * 20260801-新增：devtools 热重启可视化心跳
 * <p>
 * 作用：让开发者改完代码后无需重启也能确认"devtools 已经触发重启、新代码已生效"。
 * 仅在 IDEA 控制台输出，不打扰浏览器用户。
 * <p>
 * 输出三件事（受总开关 flowengine.devtools.enabled 控制）：
 *   1) 启动时打印一行 banner，包含端口 / JVM uptime / devtools 是否可用 / DCEVM 是否挂载
 *   2) 每次 Spring 容器重启（devtools 触发）打印一行 "🔄 DEVTOOLS RESTARTED"，
 *      改完代码 → 看到这行 → 立刻知道新代码已生效，不用重启 IDE
 *   3) DCEVM 检测：启动时探测 JVM 是否携带 HotswapAgent, 提示是否真正"热加载"
 * <p>
 * 三个开关（在 application-dev.yml 里）:
 *   flowengine.devtools.enabled          总开关, 一关全关
 *   flowengine.devtools.heartbeat        启动 banner + 重启 banner
 *   flowengine.devtools.dcevm-detect     DCEVM / HotswapAgent 探测行
 *
 * @author devtools-auto (20260801)
 */
@Component
public class DevToolsHeartbeatListener {

    private static final String COLOR_RED = "\033[31m";
    private static final String COLOR_GREEN = "\033[32m";
    private static final String COLOR_YELLOW = "\033[33m";
    private static final String COLOR_BLUE = "\033[34m";
    private static final String COLOR_CYAN = "\033[36m";
    private static final String COLOR_RESET = "\033[0m";

    /** 进程启动时间（JVM 启动时间） */
    private static final long JVM_START_TIME_MS = ManagementFactory.getRuntimeMXBean().getStartTime();

    /** Spring 容器启动次数（每次 devtools 重启会 +1） */
    private static final AtomicLong RESTART_COUNT = new AtomicLong(0);

    /** 上一次 Spring 容器启动时间 */
    private volatile long lastSpringStartTimeMs = System.currentTimeMillis();

    /** 20260826-是否已就绪（ApplicationReadyEvent 之后为 true）。仅"就绪后再刷新容器"才算热重启 */
    private volatile boolean readyFired = false;

    /** 总开关 (默认 true) */
    @Value("${flowengine.devtools.enabled:true}")
    private boolean devtoolsEnabled;

    /** 心跳 banner 子开关 (默认 true) */
    @Value("${flowengine.devtools.heartbeat:true}")
    private boolean heartbeatEnabled;

    /** DCEVM 检测子开关 (默认 true) */
    @Value("${flowengine.devtools.dcevm-detect:true}")
    private boolean dcevmDetectEnabled;

    @Autowired
    private Environment environment;

    /**
     * Spring Boot 完全就绪后（启动结束）执行一次
     * 输出 devtools 是否可用、端口、JVM 启动时间等关键信息
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady(ApplicationReadyEvent event) {
        if (!devtoolsEnabled || !heartbeatEnabled) {
            return;
        }
        RESTART_COUNT.incrementAndGet();
        // 20260826-标记就绪；以就绪时刻为"距上次重启"基准，真热重启时 delta 语义才准确
        readyFired = true;
        long now = System.currentTimeMillis();
        lastSpringStartTimeMs = now;
        boolean devtoolsAvailable = isDevtoolsOnClasspath();
        String activeProfiles = String.join(",", environment.getActiveProfiles());
        String port = environment.getProperty("local.server.port",
                environment.getProperty("server.port", "?"));
        long uptimeSec = (now - JVM_START_TIME_MS) / 1000;

        System.out.println();
        System.out.println(COLOR_CYAN + "╔════════════════════════════════════════════════════════════════════════╗" + COLOR_RESET);
        System.out.println(COLOR_CYAN + "║  " + COLOR_YELLOW + "🔥 DEVTOOLS HEARTBEAT - Spring 已就绪" + COLOR_CYAN + "                                    ║" + COLOR_RESET);
        System.out.println(COLOR_CYAN + "╠════════════════════════════════════════════════════════════════════════╣" + COLOR_RESET);
        System.out.printf(COLOR_CYAN + "║  " + COLOR_RESET + "容器启动次数  : %s 次（devtools 每次热重启会 +1）%n",
                COLOR_GREEN + RESTART_COUNT.get() + COLOR_RESET);
        System.out.printf(COLOR_CYAN + "║  " + COLOR_RESET + "JVM 启动时间  : %s (已运行 %ds)%n",
                new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(JVM_START_TIME_MS)), uptimeSec);
        System.out.printf(COLOR_CYAN + "║  " + COLOR_RESET + "devtools 可用 : %s%n",
                devtoolsAvailable
                        ? COLOR_GREEN + "✅ YES (改 Java 方法体会自动重启, ~2s)" + COLOR_RESET
                        : COLOR_RED + "❌ NO  (没有引入 spring-boot-devtools)" + COLOR_RESET);

        // DCEVM 检测行: 受 dcevm-detect 开关控制
        if (dcevmDetectEnabled) {
            boolean dcevmAvailable = isDcevmAvailable();
            System.out.printf(COLOR_CYAN + "║  " + COLOR_RESET + "DCEVM 装载  : %s%n",
                    dcevmAvailable
                            ? COLOR_GREEN + "✅ YES (改字节码真正热加载, ~0.5s, 容器不重启)" + COLOR_RESET
                            : COLOR_YELLOW + "⚠️  NO  (当前用 devtools 重启模式, 想热加载见 README)" + COLOR_RESET);
        }

        System.out.printf(COLOR_CYAN + "║  " + COLOR_RESET + "监听端口      : %s%n", port);
        System.out.printf(COLOR_CYAN + "║  " + COLOR_RESET + "当前 profile  : %s%n",
                activeProfiles.isEmpty() ? "(default)" : activeProfiles);
        System.out.println(COLOR_CYAN + "║  " + COLOR_RESET
                + "改 Java 代码后, 切换到本控制台焦点即可触发热重启 (~2s)" + COLOR_RESET);
        System.out.println(COLOR_CYAN + "╚════════════════════════════════════════════════════════════════════════╝" + COLOR_RESET);
        System.out.println();
    }

    /**
     * devtools 每次触发"重启 Spring 容器"时，ApplicationContext 会被刷新，
     * ContextRefreshedEvent 会再次触发（除了首次启动）。
     * <p>
     * 20260826-修复：以 {@link #readyFired}（ApplicationReadyEvent 已触发）为准判断是否热重启，
     * 首次启动的 ContextRefreshed 直接跳过——无 devtools 时该横幅永远不打印。
     */
    @EventListener(ContextRefreshedEvent.class)
    public void onContextRefreshed(ContextRefreshedEvent event) {
        if (!devtoolsEnabled || !heartbeatEnabled) {
            return;
        }
        // 20260826-修复误报：无 devtools 时容器只刷新一次（首次启动），此刻 readyFired 仍为 false，
        // 直接跳过——此前用 RESTART_COUNT==1 判断，但 ContextRefreshedEvent 先于 ApplicationReadyEvent
        // 触发，导致"首次启动"被误打印成 "RESTARTED #1"。只有就绪后再刷新容器才算真热重启。
        if (!readyFired) {
            return;
        }

        long now = System.currentTimeMillis();
        long delta = now - lastSpringStartTimeMs;
        lastSpringStartTimeMs = now;

        RESTART_COUNT.incrementAndGet();
        long totalUptimeSec = (now - JVM_START_TIME_MS) / 1000;

        System.out.println();
        System.out.println(COLOR_GREEN + "♻️  ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━" + COLOR_RESET);
        System.out.println(COLOR_GREEN + "    🔄 DEVTOOLS RESTARTED #" + RESTART_COUNT.get()
                + "    (距上次重启 " + delta + " ms)" + COLOR_RESET);
        System.out.println(COLOR_GREEN + "    🕐 " + new SimpleDateFormat("HH:mm:ss.SSS").format(new Date(now))
                + "    ⏱  JVM 累计运行 " + totalUptimeSec + "s" + COLOR_RESET);
        System.out.println(COLOR_GREEN + "    ✅ 你的改动已经生效 — 不用手动重启 IDEA！" + COLOR_RESET);
        System.out.println(COLOR_GREEN + "♻️  ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━" + COLOR_RESET);
        System.out.println();
    }

    /**
     * devtools 是否在 classpath 上
     */
    private boolean isDevtoolsOnClasspath() {
        try {
            Class.forName("org.springframework.boot.devtools.restart.Restarter");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * DCEVM / HotswapAgent 是否挂载。
     * <p>
     * 判断依据: 尝试加载 HotswapAgent 注入的 classes (注入到当前 classloader),
     * 或者通过 JVM 启动参数包含 -javaagent:hotswap-agent.jar 来判断。
     */
    private boolean isDcevmAvailable() {
        // 方式 1: 检查 JVM 启动参数
        String inputArgs = ManagementFactory.getRuntimeMXBean().getInputArguments().toString();
        if (inputArgs.toLowerCase().contains("hotswap")) {
            return true;
        }
        // 方式 2: 检查 JBR (JetBrainsRuntime) 的 DCEVM 标记
        try {
            String bootClassPath = System.getProperty("sun.boot.class.path", "");
            if (bootClassPath.toLowerCase().contains("dcevm")
                    || bootClassPath.toLowerCase().contains("jbr")) {
                return true;
            }
        } catch (Exception ignore) {
            // 非标准 JDK 可能没有 sun.boot.class.path
        }
        // 方式 3: 尝试反射加载 HotswapAgent 注入的 sentinel class
        try {
            Class.forName("org.hotswap.agent.plugin.spring.GetKey");
            return true;
        } catch (ClassNotFoundException ignore) {
            // not loaded
        }
        return false;
    }

    public long getRestartCount() {
        return RESTART_COUNT.get();
    }

    public long getJvmUptimeSec() {
        return (System.currentTimeMillis() - JVM_START_TIME_MS) / 1000;
    }
}