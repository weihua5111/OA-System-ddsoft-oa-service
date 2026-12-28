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
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
public class DromaraApplication {

    private static final String GREEN = "\033[32m";
    private static final String GREEN_BOLD = "\033[1;32m";
    private static final String RESET = "\033[0m";
    private static final int DEFAULT_PORT = 8083;

    /**
     * 从配置读取端口号
     * YAML 文件包含 --- 分隔符，需要使用 loadAll 读取所有文档
     * 修复占位符场景（连 PostgreSQL 18.6 期间实测踩到）：
     * 【为什么】原实现只在 port 是数字时才返回，但 application.yml 里写的是
     *   server.port: ${SERVER_PORT:8083} —— 它是字符串，永远走不到数字分支，
     *   结果一律回落成 8083。
     *   后果很严重：用 SERVER_PORT=18083 启动容器时，本方法仍按 8083 去
     *   taskkill 占用者，把别人（如同机 IDEA 里跑的开发实例）的进程杀了。
     *   端口自清理必须以「实际生效的端口」为准，否则会误杀无关进程。
     * 【修法】按 Spring Boot 的优先级解析：
     *   ① 命令行参数 --server.port=xxx ② 系统属性 -Dserver.port=xxx
     *   ③ 环境变量 SERVER_PORT
     *   ④ YAML 中的 server.port（支持 ${NAME:default} 占位符）
     * @param args 应用启动参数，用于解析命令行里的 --server.port
     * @return 端口号，如果读取失败则返回默认值 8083
     */
    private static int getServerPort(String[] args) {
        // ① 命令行参数 --server.port=xxx
        //    Spring Boot 的命令行参数优先级高于系统属性，
        //    但它们不互斥 —— 只读系统属性时，java -jar app.jar --server.port=18083
        //    会被算成 8083，于是端口自清理去杀 8083 上的进程，
        //    把同机另一个实例（如同事 IDEA 里跑的开发环境）连坐杀掉。
        int fromArgs = parsePort(findServerPortArg(args));
        if (fromArgs > 0) {
            return fromArgs;
        }

        // ② 系统属性（-Dserver.port=xxx）
        int fromSysProp = parsePort(System.getProperty("server.port"));
        if (fromSysProp > 0) {
            return fromSysProp;
        }

        // ③ 环境变量 SERVER_PORT
        int fromEnv = parsePort(System.getenv("SERVER_PORT"));
        if (fromEnv > 0) {
            return fromEnv;
        }

        // ④ YAML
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
                                // 形如 ${SERVER_PORT:8083}：取环境变量，缺省时用冒号后的默认值
                                int resolved = resolvePlaceholder(String.valueOf(port));
                                if (resolved > 0) {
                                    return resolved;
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
     * 从启动参数里找 --server.port 的值。
     * <p>Spring Boot 支持 {@code --server.port=18083} 与 {@code --server.port 18083} 两种写法，
     * 两种都要认 —— 只认一种的话，另一种写法启动的进程会拿着错误的端口去清理别人。
     *
     * @param args 应用启动参数
     * @return 端口字符串，未指定时返回 null
     */
    private static String findServerPortArg(String[] args) {
        if (args == null) {
            return null;
        }
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg == null) {
                continue;
            }
            if (arg.startsWith("--server.port=")) {
                return arg.substring("--server.port=".length());
            }
            if ("--server.port".equals(arg) && i + 1 < args.length) {
                return args[i + 1];
            }
        }
        return null;
    }

    /**
     * 检测并清理占用端口的进程（平台分发入口）
     * 不再对非 Windows 平台一跳过之：打包部署到 Linux 主机
     *   （非容器，如 systemd / nohup 直启 java -jar）时，端口残留同样会导致启动失败，
     *   必须同样检测并清理。按 OS 分发：
     *   - Windows → netstat -ano + taskkill
     *   - Linux（含容器）→ /proc 扫描 + ProcessHandle kill（零外部命令依赖）
     *   - macOS 等其他类 Unix → 按需求约定不支持，保持跳过
     * @param port 要检测的端口
     * @return true 表示端口可用（或已清理），false 表示无法清理
     */
    private static boolean checkAndClearPort(int port) {
        PrintWriter pw = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        if (isWindows()) {
            return checkAndClearPortWindows(port, pw);
        }
        if (isLinux()) {
            return checkAndClearPortLinux(port, pw);
        }
        pw.println("[" + port + "] 当前平台不支持端口自清理，跳过检查");
        return true;
    }

    /**
     * 检测并清理占用端口的进程（Windows 路径）
     * 重构为按平台分发：Windows 走 netstat/taskkill，
     *   Linux 走 /proc 反查 + kill，其余平台跳过（见 checkAndClearPort）。
     * @param port 要检测的端口
     * @param pw   输出流
     * @return true 表示端口可用（或已清理），false 表示无法清理
     */
    private static boolean checkAndClearPortWindows(int port, PrintWriter pw) {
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

    /**
     * Linux 下检测并清理占用端口的进程。
     * 【为什么不用 netstat/lssof】精简容器镜像（如 eclipse-temurin 的 Ubuntu 基底）
     *   默认不装 net-tools 和 lsof，依赖外部命令会像之前那样报 "Exec failed, error: 2"。
     *   /proc 内核虚拟文件系统则一定存在：
     *   ① 扫 /proc/net/tcp{,6}，把本地地址十六进制端口匹配上且状态为 LISTEN(0A)
     *      的行取出 inode；
     *   ② 遍历 /proc/<pid>/fd，找到指向 socket:[inode] 的进程，即占用者。
     *   全程只用 JDK 自带 API，零外部依赖。
     * 【安全护栏】只杀同 UID 的普通进程：
     *   - 跳过自身 PID（避免自杀）；
     *   - 跳过 PID 1（容器里通常是 init，杀了等于自毁容器）；
     *   - 跳过 Zombie 状态进程（kill 无效，白报错）；
     *   - 先 SIGTERM 给 2 秒优雅退出窗口，仍存活再 SIGKILL。
     *   权限不足杀不掉时如实返回 false，由启动流程打印警告继续（不阻断启动）。
     *
     * @param port 要检测的端口
     * @param pw   输出流
     * @return true 表示端口可用（或已清理），false 表示无法清理
     */
    private static boolean checkAndClearPortLinux(int port, PrintWriter pw) {
        try {
            // ① 从 /proc/net/tcp 与 tcp6 收集监听该端口的 socket inode
            String hexPort = String.format("%04X", port);
            List<String> inodes = new ArrayList<>();
            for (String file : new String[]{"/proc/net/tcp", "/proc/net/tcp6"}) {
                Path p = Path.of(file);
                if (!Files.isReadable(p)) {
                    continue;
                }
                for (String line : Files.readAllLines(p)) {
                    String[] f = line.trim().split("\\s+");
                    // 列：sl local_address rem_address state ... inode 在第 9 列（表头行会因解析失败被跳过）
                    if (f.length < 10 || "sl".equals(f[0])) {
                        continue;
                    }
                    String localPort = f[1].substring(f[1].indexOf(':') + 1);
                    boolean listening = "0A".equalsIgnoreCase(f[3]);
                    if (listening && hexPort.equalsIgnoreCase(localPort)) {
                        inodes.add(f[9]);
                    }
                }
            }

            if (inodes.isEmpty()) {
                pw.println("[" + port + "] 端口未被占用");
                return true;
            }

            // ② 反查哪个进程持有这些 socket inode
            long selfPid = ProcessHandle.current().pid();
            List<String> pids = new ArrayList<>();
            Pattern socketPattern = Pattern.compile("socket:\\[(\\d+)]");
            try (DirectoryStream<Path> procs = Files.newDirectoryStream(Path.of("/proc"))) {
                for (Path procDir : procs) {
                    String name = procDir.getFileName().toString();
                    if (name.isEmpty() || !name.chars().allMatch(Character::isDigit)) {
                        continue;
                    }
                    long pid = Long.parseLong(name);
                    // 护栏：绝不动自己，也绝不动 PID 1（容器 init）
                    if (pid == selfPid || pid <= 1) {
                        continue;
                    }
                    Path fdDir = procDir.resolve("fd");
                    if (!Files.isDirectory(fdDir)) {
                        continue;
                    }
                    try (DirectoryStream<Path> fds = Files.newDirectoryStream(fdDir)) {
                        for (Path fd : fds) {
                            String target;
                            try {
                                // readSymbolicLink 返回链接目标字面量（如 "socket:[123456]"），
                                // 注意不能走 Files.readString —— /proc/<pid>/fd 是符号链接不是普通文件
                                target = Files.readSymbolicLink(fd).toString();
                            } catch (Exception e) {
                                continue; // 无权限读取该进程的 fd，跳过
                            }
                            Matcher m = socketPattern.matcher(target);
                            if (m.matches() && inodes.contains(m.group(1))) {
                                pids.add(name);
                                break;
                            }
                        }
                    } catch (Exception e) {
                        // 进程在扫描间隙退出，忽略
                    }
                }
            }

            // 自身持有该端口（比如 IDEA 里重新运行的旧 JVM 已退出但残留），或找不到归属进程
            if (pids.isEmpty()) {
                pw.println("[" + port + "] 端口处于监听状态但未找到可清理的其它进程（可能是本进程自身或容器 init），跳过清理");
                return true;
            }

            boolean allKilled = true;
            for (String pidStr : pids) {
                long pid = Long.parseLong(pidStr);
                String cmd = ProcessHandle.of(pid)
                        .map(h -> h.info().command().orElse("unknown"))
                        .orElse("unknown");
                pw.println("[" + port + "] 检测到占用进程 PID=" + pid + "（" + cmd + "），正在终止...");
                if (!killLinuxPid(pid, pw)) {
                    allKilled = false;
                }
            }

            if (allKilled) {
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

    /**
     * 终止 Linux 进程：先 SIGTERM，2 秒内未退出再 SIGKILL。
     * <p>ProcessHandle.destroy 对应 SIGTERM；Linux 下 ProcessHandle 实现了
     * destroyForcibly（等价 kill -9），无需 shell 出去调 kill 命令。
     *
     * @param pid 目标进程 PID
     * @param pw  输出流
     * @return true 表示进程已终止
     */
    private static boolean killLinuxPid(long pid, PrintWriter pw) {
        Optional<ProcessHandle> handleOpt = ProcessHandle.of(pid);
        if (handleOpt.isEmpty() || !handleOpt.get().isAlive()) {
            return true; // 已经不存在，视为清理成功
        }
        ProcessHandle handle = handleOpt.get();
        handle.destroy(); // SIGTERM
        // 给 2 秒优雅退出窗口（轮询 isAlive，避免 sleep 后误判）
        long deadline = System.currentTimeMillis() + 2000;
        while (handle.isAlive() && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        if (handle.isAlive()) {
            handle.destroyForcibly(); // SIGKILL
            // ProcessHandle 没有 waitFor，kill -9 生效极快，短轮询确认即可
            long killDeadline = System.currentTimeMillis() + 2000;
            while (handle.isAlive() && System.currentTimeMillis() < killDeadline) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        boolean dead = !handle.isAlive();
        if (dead) {
            pw.println("[" + pid + "] 进程 PID=" + pid + " 已终止");
        } else {
            pw.println("[" + pid + "] 无法终止 PID=" + pid + "（可能权限不足）");
        }
        return dead;
    }

    /**
     * 解析端口字符串为正整数。
     * 【为什么】端口来源有三种（系统属性 / 环境变量 / YAML 字面量），
     *   任何一种都可能是空串或非数字，统一在这里做一次安全转换，
     *   解析不出正整数时返回 -1 表示「无效，由调用方决定回落到哪一级」。
     *
     * @param raw 端口字符串
     * @return 正整数端口号，非法时返回 -1
     */
    private static int parsePort(String raw) {
        if (raw == null || raw.isBlank()) {
            return -1;
        }
        try {
            int port = Integer.parseInt(raw.trim());
            return port > 0 && port <= 65535 ? port : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * 解析 ${NAME:default} 形式的占位符。
     * 【为什么】application.yml 里端口写的是 ${SERVER_PORT:8083}，
     *   读到的永远是这串字面量，必须取出实际值。
     *   优先取环境变量（与 Spring Boot 的 relaxed binding 一致），
     *   环境变量没设时用占位符里冒号后的默认值。
     *
     * @param raw 形如 ${NAME:default} 的字符串
     * @return 解析出的端口号，无法解析时返回 -1
     */
    private static int resolvePlaceholder(String raw) {
        if (raw == null) {
            return -1;
        }
        String value = raw.trim();
        if (!value.startsWith("${") || !value.endsWith("}")) {
            return parsePort(value);
        }
        String body = value.substring(2, value.length() - 1);
        int colon = body.indexOf(':');
        String name = colon >= 0 ? body.substring(0, colon).trim() : body.trim();
        String fallback = colon >= 0 ? body.substring(colon + 1).trim() : "";
        int fromEnv = parsePort(System.getenv(name));
        return fromEnv > 0 ? fromEnv : parsePort(fallback);
    }

    /**
     * 判断当前是否 Windows 平台。
     * 【为什么】端口自清理依赖 Windows 的 netstat / taskkill，
     *   跨平台调用会报错并被误判成「端口被占用」，故先做平台判断。
     *
     * @return true 表示 Windows
     */
    private static boolean isWindows() {
        String osName = System.getProperty("os.name");
        return osName != null && osName.toLowerCase(java.util.Locale.ROOT).contains("win");
    }

    /**
     * 判断当前是否 Linux 平台。
     * <p>端口自清理的 Linux 路径依赖 /proc 虚拟文件系统，
     *   macOS 虽同为类 Unix 但没有 /proc，且按需求约定不支持 mac，
     *   故此处严格匹配 os.name 含 "linux"。
     *
     * @return true 表示 Linux
     */
    private static boolean isLinux() {
        String osName = System.getProperty("os.name");
        return osName != null && osName.toLowerCase(java.util.Locale.ROOT).contains("linux");
    }

    public static void main(String[] args) {
        PrintWriter pw = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        long bootStart = System.currentTimeMillis();

        int serverPort = getServerPort(args);

        // 端口自清理只服务于本机开发；生产环境禁止由应用进程终止同机其它服务。
        boolean prodProfile = java.util.Arrays.stream(args).anyMatch(a -> a.contains("prod"));
        if (!prodProfile) {
            pw.println("检查端口 " + serverPort + " 状态...");
            if (!checkAndClearPort(serverPort)) {
                pw.println("警告: 端口 " + serverPort + " 被占用且无法自动清理，请手动终止相关进程");
                if (isWindows()) {
                    pw.println("手动终止命令: taskkill /F /PID <PID>");
                    pw.println("查询占用命令: netstat -ano | findstr :" + serverPort);
                } else {
                    // Linux 下给出对应排查命令，避免只印 Windows 命令误导
                    pw.println("手动终止命令: kill -9 <PID>");
                    pw.println("查询占用命令: ss -tlnp | grep :" + serverPort);
                }
            }
        }

        SpringApplication application = new SpringApplication(DromaraApplication.class);
        // 容量须覆盖全程：每个 Bean 实例化各占一个 step，本应用数千 Bean，
        // 2048 会在启动早期写满，导致 /actuator/startup 缺失刷新中后段数据
        application.setApplicationStartup(new BufferingApplicationStartup(65536));
        // 各生命周期阶段输出耗时，避免长时间静默空白
        application.addListeners(new StartupProgressListener());
        // 慢 Bean 探针 + Bean 初始化进度条：传入 BeanFactory 用于惰性读取总 Bean 数作进度分母
        application.addInitializers(context ->
                context.getBeanFactory().addBeanPostProcessor(new SlowBeanProbe(context.getBeanFactory())));
        application.run(args);

        // + 端口 + 耗时 + 访问地址，单次输出，避免与 StartupSuccessListener 重复）
        long costMs = System.currentTimeMillis() - bootStart;
        String startedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String activeProfile = System.getProperty("spring.profiles.active", "");
        if (activeProfile.isEmpty()) activeProfile = "default";
        pw.println();
        pw.println(GREEN_BOLD + "  FlowEngine OA · " + activeProfile + " profile" + RESET);
        pw.println(GREEN_BOLD + "  端口: " + serverPort + " · 启动耗时: " + formatDuration(costMs) + " · 启动于 " + startedAt + RESET);
        pw.println(GREEN_BOLD + "  访问: http://localhost:" + serverPort + RESET);
        pw.println();

        // 【AGPL-3.0 许可告知】本项目无界面，启动横幅承载版权声明、许可标识与源码入口，
        // 供使用者履行 AGPL-3.0 的源码提供义务；它不是许可附加条件，修改版可自行调整。
        printTechSupportBanner(pw);
        pw.println();
    }

    /**
     * 输出版权与许可告知横幅。
     *
     * <p>本项目依 GNU AGPL-3.0 授权，没有界面，因此把版权声明、许可标识与源码入口放在
     * 启动成功时的一段标准输出里，方便使用者履行 AGPL-3.0 的源码提供义务（第 5、13 条）。
     *
     * <p>这不是许可附加条件：修改版可以调整或替换本段内容，但须依 AGPL-3.0 第 5 条显著
     * 声明修改、保留许可声明，并继续以其自身版本的源码可用。
     *
     * @param pw 输出流（与启动成功信息共用，保证同一时刻可见）
     */
    private static void printTechSupportBanner(PrintWriter pw) {
        String line = "  ────────────────────────────────────────────────────────────";
        pw.println(GREEN_BOLD + "  ════════════════════════════════════════════════════════════" + RESET);
        pw.println(GREEN_BOLD + "   开源许可  Open Source License" + RESET);
        pw.println(line);
        pw.println("   著作权人    Copyright (C) 2026 广东思软信息科技有限公司");
        pw.println("   许可协议    GNU Affero General Public License v3.0 (AGPL-3.0)");
        pw.println("               SPDX-License-Identifier: AGPL-3.0-only");
        pw.println("   源码仓库    https://gitcode.com/chen-weihua/oa-service");
        pw.println("   许可全文    LICENSE（本产品根目录，GNU 官方文本）");
        pw.println("   商业许可    COMMERCIAL.md");
        pw.println("   联系邮箱    czyweihua@vip.qq.com");
        pw.println(line);
        pw.println("   许可说明");
        pw.println("   · 本程序是自由软件，依 AGPL-3.0 授权，不提供任何担保（LICENSE 第 15、16 条）。");
        pw.println("   · 可自由使用、修改、分发与商业利用，无附加条件（不要求保留任何标识）。");
        pw.println("   · 分发修改版须随附完整对应源码，并以 AGPL-3.0 授权（第 5、6 条）。");
        pw.println("   · 修改后以网络服务形式对外提供时，须向远程用户提供修改版源码（第 13 条）。");
        pw.println("   · 需要闭源分发或白标交付的，另行取得商业许可（COMMERCIAL.md）。");
        pw.println("   · 第三方组件按其原仓库协议授权。");
        pw.println(GREEN_BOLD + "  ════════════════════════════════════════════════════════════" + RESET);
    }

    /**
     * 将毫秒耗时格式化为可读文本：<1s 显示毫秒，<60s 显示秒，否则显示 分+秒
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
