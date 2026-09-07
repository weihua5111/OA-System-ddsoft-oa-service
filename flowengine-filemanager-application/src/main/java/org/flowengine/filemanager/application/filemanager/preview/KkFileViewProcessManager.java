package org.flowengine.filemanager.application.filemanager.preview;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.util.concurrent.TimeUnit;

/**
 * kkFileView进程管理器
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：管理kkFileView进程的启动和关闭
 * - 主项目启动时检查kkFileView是否已启动，未启动则自动启动
 * - 主项目关闭时自动关闭kkFileView进程
 * - kkFileView仍可单独启动，不依赖主项目
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KkFileViewProcessManager implements CommandLineRunner, DisposableBean {

    private final KkFileViewProperties properties;
    private final KkFileViewHealthCheck healthCheck;

    private Process kkFileViewProcess;
    private static final int KKFILEVIEW_PORT = 8012;
    private static final int STARTUP_TIMEOUT = 60; // 启动超时时间（秒）

    @Override
    public void run(String... args) {
        if (!properties.isEnabled()) {
            log.info("kkFileView未启用，跳过进程管理");
            return;
        }

        if (!properties.isAutoStart()) {
            log.info("kkFileView自动启动未启用，请手动启动kkFileView服务");
            return;
        }

        try {
            // 检查kkFileView是否已启动
            if (isPortInUse(KKFILEVIEW_PORT)) {
                log.info("kkFileView服务已在运行（端口{}被占用），跳过自动启动", KKFILEVIEW_PORT);
                return;
            }

            log.info("kkFileView服务未运行，开始自动启动...");
            startKkFileView();
        } catch (Exception e) {
            log.error("kkFileView自动启动失败", e);
        }
    }

    @Override
    public void destroy() {
        if (!properties.isEnabled() || !properties.isAutoStart()) {
            return;
        }

        if (kkFileViewProcess != null && kkFileViewProcess.isAlive()) {
            log.info("正在关闭kkFileView进程...");
            kkFileViewProcess.destroy();
            
            try {
                // 等待进程退出，最多等待10秒
                if (!kkFileViewProcess.waitFor(10, TimeUnit.SECONDS)) {
                    log.warn("kkFileView进程未在10秒内退出，强制关闭");
                    kkFileViewProcess.destroyForcibly();
                }
                log.info("kkFileView进程已关闭");
            } catch (InterruptedException e) {
                log.error("等待kkFileView进程退出时被中断", e);
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * 启动kkFileView进程
     */
    private void startKkFileView() throws IOException, InterruptedException {
        String osName = System.getProperty("os.name").toLowerCase();
        ProcessBuilder processBuilder;

        // 查找或编译JAR包
        String jarPath = findOrCompileJar();
        
        log.info("使用JAR包启动kkFileView: {}", jarPath);
        processBuilder = buildJarCommand(jarPath);

        // 重定向错误流到输出流
        processBuilder.redirectErrorStream(true);

        log.info("启动kkFileView命令: {}", String.join(" ", processBuilder.command()));

        // 启动进程
        kkFileViewProcess = processBuilder.start();

        // 启动日志线程
        startLogThread(kkFileViewProcess);

        // 等待服务启动
        waitForServiceStartup();
    }

    /**
     * 查找或编译JAR包
     */
    private String findOrCompileJar() throws IOException, InterruptedException {
        String jarPath = findCompiledJar();
        if (jarPath != null) {
            return jarPath;
        }

        log.warn("========================================");
        log.warn("kkFileView未编译，开始自动编译...");
        log.warn("首次编译需要2-5分钟，请耐心等待");
        log.warn("编译完成后会自动启动kkFileView服务");
        log.warn("如需跳过编译，请手动执行：cd kkfileview && mvn -q -pl server -DskipTests package");
        log.warn("========================================");
        
        compileKkFileView();
        
        jarPath = findCompiledJar();
        if (jarPath == null) {
            throw new RuntimeException("kkFileView编译失败，未找到JAR包");
        }
        
        log.info("kkFileView编译成功: {}", jarPath);
        return jarPath;
    }

    /**
     * 编译kkFileView
     */
    private void compileKkFileView() throws IOException, InterruptedException {
        String mvnCmd = findMavenCommand();
        String kkfileviewPath = getKkFileViewPath();
        
        ProcessBuilder compileBuilder = new ProcessBuilder(
            mvnCmd,
            "-q",
            "-pl", "server",
            "-DskipTests",
            "package"
        ).directory(new java.io.File(kkfileviewPath));
        
        compileBuilder.redirectErrorStream(true);
        
        log.info("编译kkFileView命令: {}", String.join(" ", compileBuilder.command()));
        
        Process compileProcess = compileBuilder.start();
        
        // 启动编译日志线程
        Thread compileLogThread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(compileProcess.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.info("[kkFileView-Compile] {}", line);
                }
            } catch (IOException e) {
                log.error("读取kkFileView编译输出失败", e);
            }
        });
        compileLogThread.setDaemon(true);
        compileLogThread.setName("kkFileView-Compile-Log-Thread");
        compileLogThread.start();
        
        // 等待编译完成，最多等待5分钟
        if (!compileProcess.waitFor(5, TimeUnit.MINUTES)) {
            log.error("kkFileView编译超时");
            compileProcess.destroyForcibly();
            throw new RuntimeException("kkFileView编译超时");
        }
        
        int exitCode = compileProcess.exitValue();
        if (exitCode != 0) {
            throw new RuntimeException("kkFileView编译失败，退出码: " + exitCode);
        }
    }

    /**
     * 查找已编译的JAR包
     */
    private String findCompiledJar() {
        String kkfileviewPath = getKkFileViewPath();
        java.io.File targetDir = new java.io.File(kkfileviewPath, "server/target");
        
        if (!targetDir.exists() || !targetDir.isDirectory()) {
            return null;
        }

        // 查找server-*.jar文件
        java.io.File[] jarFiles = targetDir.listFiles((dir, name) -> 
            name.startsWith("server-") && name.endsWith(".jar") && !name.endsWith("-sources.jar")
        );

        if (jarFiles == null || jarFiles.length == 0) {
            return null;
        }

        // 返回最新的JAR文件
        java.io.File latestJar = jarFiles[0];
        for (java.io.File jar : jarFiles) {
            if (jar.lastModified() > latestJar.lastModified()) {
                latestJar = jar;
            }
        }

        return latestJar.getAbsolutePath();
    }

    /**
     * 构建JAR包启动命令
     */
    private ProcessBuilder buildJarCommand(String jarPath) {
        String javaCmd = findJavaCommand();
        
        return new ProcessBuilder(
            javaCmd,
            "-jar",
            jarPath
        );
    }

    /**
     * 查找Java命令
     */
    private String findJavaCommand() {
        String javaHome = System.getProperty("java.home");
        String osName = System.getProperty("os.name").toLowerCase();
        
        if (osName.contains("win")) {
            return javaHome + "\\bin\\java.exe";
        } else {
            return javaHome + "/bin/java";
        }
    }

    /**
     * 查找Maven命令
     */
    private String findMavenCommand() {
        String osName = System.getProperty("os.name").toLowerCase();
        if (osName.contains("win")) {
            // Windows优先使用mvn.cmd，其次使用mvn
            if (isCommandAvailable("mvn.cmd")) {
                return "mvn.cmd";
            }
            return "mvn";
        } else {
            // Unix系统使用mvn
            return "mvn";
        }
    }

    /**
     * 检查命令是否可用
     */
    private boolean isCommandAvailable(String command) {
        try {
            Process process = new ProcessBuilder(command, "--version").start();
            return process.waitFor(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 获取kkFileView路径
     */
    private String getKkFileViewPath() {
        // 相对于oa-service的kkfileview目录
        String userDir = System.getProperty("user.dir");
        return userDir + java.io.File.separator + "kkfileview";
    }

    /**
     * 启动日志线程
     */
    private void startLogThread(Process process) {
        Thread logThread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.info("[kkFileView] {}", line);
                }
            } catch (IOException e) {
                log.error("读取kkFileView进程输出失败", e);
            }
        });
        logThread.setDaemon(true);
        logThread.setName("kkFileView-Log-Thread");
        logThread.start();
    }

    /**
     * 等待服务启动
     */
    private void waitForServiceStartup() throws InterruptedException {
        log.info("等待kkFileView服务启动（最多{}秒）...", STARTUP_TIMEOUT);
        
        int elapsed = 0;
        while (elapsed < STARTUP_TIMEOUT) {
            if (isPortInUse(KKFILEVIEW_PORT)) {
                log.info("kkFileView服务启动成功");
                return;
            }
            
            Thread.sleep(1000);
            elapsed++;
        }
        
        throw new RuntimeException("kkFileView服务启动超时");
    }

    /**
     * 检查端口是否被占用
     */
    private boolean isPortInUse(int port) {
        try (Socket socket = new Socket("localhost", port)) {
            return socket.isConnected();
        } catch (IOException e) {
            return false;
        }
    }
}
