package org.flowengine.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 系统启动成功提示。
 *
 * <p>2026-08-25：原启动横幅（banner）已被 application-dev.yml 的
 * {@code spring.main.banner-mode: off} 关闭（避免控制台 ASCII 艺术乱码）。
 * 本监听器在应用<b>完全启动后</b>（{@link ApplicationReadyEvent}，所有 Bean 初始化完成、
 * 所有 ApplicationRunner/CommandLineRunner 执行完毕）向控制台输出绿色启动成功标记，
 * 便于在 IDEA 控制台一眼确认系统已就绪。
 *
 * <p>直接使用 {@code System.out} 输出（带 ANSI 绿色），因为 logback 控制台 appender
 * 仅输出 ERROR 级别，普通 INFO 不会显示在控制台。提示文本统一用<b>英文</b>，
 * 避免不同控制台编码（GBK/UTF-8）差异导致中文乱码。
 *
 * @author 陈伟华 Team
 */
@Slf4j
@Component
public class StartupSuccessListener {

    /** ANSI 颜色码：加粗 + 亮绿色 */
    private static final String GREEN_BOLD = "\u001B[1;32m";
    /** ANSI 颜色重置码 */
    private static final String RESET = "\u001B[0m";

    private static final DateTimeFormatter TIME_FORMATTER =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Environment environment;

    public StartupSuccessListener(Environment environment) {
        this.environment = environment;
    }

    /**
     * 应用完全启动成功后输出启动成功标记。
     */
    @EventListener(ApplicationReadyEvent.class)
    @Order(Ordered.LOWEST_PRECEDENCE)
    public void onApplicationReady() {
        String port = environment.getProperty("server.port", "8083");
        String startTime = LocalDateTime.now().format(TIME_FORMATTER);
        String line = "=".repeat(52);

        System.out.println();
        System.out.println(GREEN_BOLD + line + RESET);
        System.out.println(GREEN_BOLD + "  ★  FlowEngine started successfully ★" + RESET);
        System.out.println(GREEN_BOLD + "     URL: http://localhost:" + port + RESET);
        System.out.println(GREEN_BOLD + "     Started at: " + startTime + RESET);
        System.out.println(GREEN_BOLD + line + RESET);
        System.out.println();

        log.info("FlowEngine started successfully, URL: http://localhost:{}, started at: {}",
            port, startTime);
    }
}
