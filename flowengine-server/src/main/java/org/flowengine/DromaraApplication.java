package org.flowengine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Platform startup class.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Only responsible for Spring Boot startup and platform-level configuration</li>
 *   <li>Does not carry business logic, not the orchestration center for specific business modules</li>
 *   <li>Business capabilities should be provided through API modules + AutoConfiguration + conditional configuration</li>
 * </ul>
 *
 * <p>Future goal: Gradually converge the current "explicit module aggregation" to "kernel launcher + module auto-plug" mode.
 *
 * @author 陈伟华
 */
@EnableScheduling
@SpringBootApplication(scanBasePackages = {"org.flowengine"},
        exclude = {
                // Exclude MyBatis-Plus auto-configuration, SqlSessionFactory is provided manually by MybatisPlusConfig
                // Combined with @MapperScan(nameGenerator) to completely solve same-name Mapper Bean conflicts across modules
                com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration.class,
                // Exclude reactive Redis auto-configuration (redisson and lettuce both define RedisConnectionFactory)
                // Spring Boot 4: RedisReactiveAutoConfiguration has been removed, use RedisAutoConfiguration only
        })
@Import(org.flowengine.filemanager.config.FileManagerAutoConfiguration.class)
public class DromaraApplication {

    private static final String GREEN = "\033[32m";
    private static final String GREEN_BOLD = "\033[1;32m";
    private static final String RESET = "\033[0m";
    private static final int DEFAULT_PORT = 8083;

    /**
     * 20260507-陈伟华-从配置文件读取端口号
     * 20260603-修复：YAML 文件包含 --- 分隔符，需要使用 loadAll 读取所有文档
     * @return 端口号，如果读取失败则返回默认值 8083
     */
    private static int getServerPort() {
        try {
            Yaml yaml = new Yaml();
            ClassPathResource resource = new ClassPathResource("application.yml");
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                // YAML 文件包含 --- 分隔符，需要遍历所有文档查找 server 配置
                for (Object doc : yaml.loadAll(reader)) {
                    if (doc instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> config = (Map<String, Object>) doc;
                        if (config.containsKey("server")) {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> server = (Map<String, Object>) config.get("server");
                            if (server != null && server.containsKey("port")) {
                                Object port = server.get("port");
                                if (port instanceof Number) {
                                    return ((Number) port).intValue();
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("[端口检测] 读取配置文件失败，使用默认端口: " + DEFAULT_PORT);
        }
        return DEFAULT_PORT;
    }

    /**
     * 20260507-陈伟华-检测并清理占用端口的进程
     * @param port 要检测的端口
     * @return true 表示端口可用（或已清理），false 表示无法清理
     */
    private static boolean checkAndClearPort(int port) {
        PrintWriter pw = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        try {
            // Windows: netstat -ano | findstr :8083
            ProcessBuilder pb = new ProcessBuilder("netstat", "-ano");
            pb.redirectErrorStream(true);
            Process process = pb.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }

            int exitCode = process.waitFor();
            if (exitCode != 0) {
                pw.println("[" + port + "] netstat 执行失败，exitCode=" + exitCode);
                return false;
            }

            String result = output.toString();
            AtomicBoolean portInUse = new AtomicBoolean(false);
            AtomicBoolean killed = new AtomicBoolean(false);

            result.lines()
                .filter(line -> line.contains(":" + port))
                .filter(line -> line.contains("LISTENING"))
                .forEach(line -> {
                    // 提取 PID
                    String[] parts = line.trim().split("\\s+");
                    if (parts.length > 0) {
                        String pidStr = parts[parts.length - 1];
                        try {
                            int pid = Integer.parseInt(pidStr);
                            portInUse.set(true);
                            pw.println("[" + port + "] 检测到占用进程 PID=" + pid + "，正在终止...");

                            // 终止进程
                            ProcessBuilder killPb = new ProcessBuilder("taskkill", "/F", "/PID", pidStr);
                            Process killProcess = killPb.start();
                            int killExitCode = killProcess.waitFor();

                            if (killExitCode == 0) {
                                killed.set(true);
                                pw.println("[" + port + "] 进程 PID=" + pid + " 已终止");
                            } else {
                                pw.println("[" + port + "] 无法终止 PID=" + pid);
                            }
                        } catch (NumberFormatException e) {
                            pw.println("[" + port + "] 无法解析 PID: " + pidStr);
                        } catch (Exception e) {
                            pw.println("[" + port + "] 终止进程异常: " + e.getMessage());
                        }
                    }
                });

            if (!portInUse.get()) {
                pw.println("[" + port + "] 端口未被占用");
                return true;
            }

            if (killed.get()) {
                // 等待一下让端口释放
                Thread.sleep(1000);
                pw.println("[" + port + "] 端口已释放，可以启动");
                return true;
            }

            return false;

        } catch (Exception e) {
            pw.println("[" + port + "] 检测端口时异常: " + e.getMessage());
            return false;
        }
    }

    public static void main(String[] args) {
        PrintWriter pw = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        // 20260825-陈伟华-启动总计时（覆盖端口检测等全部前置步骤）
        long bootStart = System.currentTimeMillis();

        // 20260507-陈伟华-从配置文件读取端口号
        int serverPort = getServerPort();

        // 启动前检测端口是否被占用，如果是则自动清理
        pw.println("检查端口 " + serverPort + " 状态...");
        if (!checkAndClearPort(serverPort)) {
            pw.println("警告: 端口 " + serverPort + " 被占用且无法自动清理，请手动终止相关进程");
            pw.println("手动终止命令: taskkill /F /PID <PID>");
            pw.println("查询占用命令: netstat -ano | findstr :" + serverPort);
        }

        SpringApplication application = new SpringApplication(DromaraApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(2048));
        // 20260825-启动过程进度打印：各生命周期阶段输出耗时，避免长时间静默空白
        application.addListeners(new StartupProgressListener());
        // 慢 Bean 探针 + Bean 初始化进度条：传入 BeanFactory 用于惰性读取总 Bean 数作进度分母
        application.addInitializers(context ->
                context.getBeanFactory().addBeanPostProcessor(new SlowBeanProbe(context.getBeanFactory())));
        application.run(args);

        // 20260827-启动完成精简总结（profile + 端口 + 耗时 + 访问地址，单次输出，避免与 StartupSuccessListener 重复）
        long costMs = System.currentTimeMillis() - bootStart;
        String startedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String activeProfile = System.getProperty("spring.profiles.active", "");
        if (activeProfile.isEmpty()) activeProfile = "default";
        pw.println();
        pw.println(GREEN_BOLD + "  FlowEngine OA · " + activeProfile + " profile" + RESET);
        pw.println(GREEN_BOLD + "  端口: " + serverPort + " · 启动耗时: " + formatDuration(costMs) + " · 启动于 " + startedAt + RESET);
        pw.println(GREEN_BOLD + "  访问: http://localhost:" + serverPort + RESET);
        pw.println();
    }

    /**
     * 20260825-陈伟华-将毫秒耗时格式化为可读文本：<1s 显示毫秒，<60s 显示秒，否则显示 分+秒
     */
    private static String formatDuration(long ms) {
        if (ms < 1000) {
            return ms + " 毫秒";
        }
        double sec = ms / 1000.0;
        if (sec < 60) {
            return String.format("%.2f 秒", sec);
        }
        long minutes = ms / 60000;
        double remainSec = (ms % 60000) / 1000.0;
        return minutes + " 分 " + String.format("%.1f 秒", remainSec);
    }

}
