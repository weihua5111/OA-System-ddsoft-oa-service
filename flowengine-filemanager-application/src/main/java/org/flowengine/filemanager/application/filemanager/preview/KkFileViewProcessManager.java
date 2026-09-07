package org.flowengine.filemanager.application.filemanager.preview;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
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
 * - kkFileView源码已集成到oa-service中，无需Submodule
 */
@Slf4j
@Component
public class KkFileViewProcessManager implements CommandLineRunner, DisposableBean {

    @Autowired
    private KkFileViewProperties properties;

    private Process kkFileViewProcess;
    private static final int KKFILEVIEW_PORT = 8012;
    private static final int STARTUP_TIMEOUT = 60; // 启动超时时间（秒）

    @PostConstruct
    public void init() {
        log.info("===========================================");
        log.info("KkFileViewProcessManager @PostConstruct 已调用");
        log.info("kkFileView启用状态: {}", properties.isEnabled());
        log.info("kkFileView自动启动状态: {}", properties.isAutoStart());
        log.info("kkFileView服务地址: {}", properties.getServerUrl());
        log.info("组件已完全初始化");
        log.info("===========================================");
    }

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
            
            // 启动后主动检查kkFileView服务是否可用
            log.info("等待kkFileView服务完全启动...");
            Thread.sleep(5000); // 等待5秒
            checkKkFileViewHealth();
        } catch (IOException e) {
            log.error("kkFileView自动启动失败（IO异常）", e);
            log.error("可能的原因：");
            log.error("1. Maven命令未正确配置");
            log.error("2. kkFileView目录不存在或路径错误");
            log.error("3. Java环境未正确配置");
            log.error("4. kkFileView依赖下载失败");
            log.error("建议：手动在kkfileview目录下执行 mvn spring-boot:run -pl server 进行调试");
        } catch (InterruptedException e) {
            log.error("kkFileView自动启动被中断", e);
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("kkFileView自动启动失败（未知异常）", e);
        }
    }

    @Override
    public void destroy() {
        if (!properties.isEnabled() || !properties.isAutoStart()) {
            return;
        }

        log.info("正在关闭kkFileView服务...");
        
        // 调用停止脚本
        try {
            String osName = System.getProperty("os.name").toLowerCase();
            String userDir = System.getProperty("user.dir");
            String stopScript;
            
            if (osName.contains("win")) {
                stopScript = userDir + java.io.File.separator + "third-party" + java.io.File.separator + "stop-kkfileview.bat";
                ProcessBuilder pb = new ProcessBuilder("cmd", "/c", stopScript);
                pb.redirectErrorStream(true);
                Process stopProcess = pb.start();
                
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stopProcess.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        log.info("[kkFileView停止] {}", line);
                    }
                }
                
                stopProcess.waitFor(15, TimeUnit.SECONDS);
            } else if (osName.contains("nix") || osName.contains("nux") || osName.contains("mac")) {
                stopScript = userDir + java.io.File.separator + "third-party" + java.io.File.separator + "stop-kkfileview.sh";
                ProcessBuilder pb = new ProcessBuilder("bash", stopScript);
                pb.redirectErrorStream(true);
                Process stopProcess = pb.start();
                
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stopProcess.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        log.info("[kkFileView停止] {}", line);
                    }
                }
                
                stopProcess.waitFor(15, TimeUnit.SECONDS);
            }
            
            log.info("kkFileView服务关闭脚本已执行");
        } catch (Exception e) {
            log.error("执行kkFileView停止脚本失败", e);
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

        if (osName.contains("win")) {
            // Windows环境
            processBuilder = buildWindowsCommand();
        } else if (osName.contains("nix") || osName.contains("nux") || osName.contains("mac")) {
            // Linux/Mac环境
            processBuilder = buildUnixCommand();
        } else {
            throw new UnsupportedOperationException("不支持的操作系统: " + osName);
        }

        // 重定向错误流到输出流
        processBuilder.redirectErrorStream(true);

        log.info("启动kkFileView命令: {}", String.join(" ", processBuilder.command()));

        try {
            // 启动进程
            kkFileViewProcess = processBuilder.start();
            log.info("kkFileView进程已启动，PID: {}", kkFileViewProcess.pid());

            // 启动日志线程
            startLogThread(kkFileViewProcess);

            // 启动进程监控线程
            startProcessMonitorThread(kkFileViewProcess);

            // 等待服务启动
            waitForServiceStartup();
        } catch (IOException e) {
            log.error("启动kkFileView进程失败", e);
            throw e;
        }
    }

    /**
     * 构建Windows启动命令
     */
    private ProcessBuilder buildWindowsCommand() {
        String userDir = System.getProperty("user.dir");
        String startBat = userDir + java.io.File.separator + "third-party" + java.io.File.separator + "start-kkfileview.bat";
        
        log.info("kkFileView启动脚本: {}", startBat);
        
        return new ProcessBuilder("cmd", "/c", startBat);
    }

    /**
     * 构建Unix启动命令
     */
    private ProcessBuilder buildUnixCommand() {
        String userDir = System.getProperty("user.dir");
        String startSh = userDir + java.io.File.separator + "third-party" + java.io.File.separator + "start-kkfileview.sh";
        
        log.info("kkFileView启动脚本: {}", startSh);
        
        return new ProcessBuilder("bash", startSh);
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
     * 启动进程监控线程
     */
    private void startProcessMonitorThread(Process process) {
        Thread monitorThread = new Thread(() -> {
            try {
                int exitCode = process.waitFor();
                if (exitCode != 0) {
                    log.error("kkFileView进程异常退出，退出码: {}", exitCode);
                    log.error("请检查kkFileView日志和配置");
                } else {
                    log.info("kkFileView进程正常退出");
                }
            } catch (InterruptedException e) {
                log.error("等待kkFileView进程退出时被中断", e);
                Thread.currentThread().interrupt();
            }
        });
        monitorThread.setDaemon(true);
        monitorThread.setName("kkFileView-Monitor-Thread");
        monitorThread.start();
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

    /**
     * 检查kkFileView服务健康状态
     */
    private void checkKkFileViewHealth() {
        String serverUrl = properties.getServerUrl();
        log.info("正在检查kkFileView服务健康状态: {}", serverUrl);
        
        try {
            // 检查端口是否在监听
            if (isPortInUse(KKFILEVIEW_PORT)) {
                log.info("✓ kkFileView服务连接成功，端口{}已监听", KKFILEVIEW_PORT);
                log.info("kkFileView服务地址: {}", serverUrl);
            } else {
                log.warn("✗ kkFileView服务连接失败，端口{}未监听", KKFILEVIEW_PORT);
                log.warn("可能的原因：");
                log.warn("1. kkFileView进程启动失败");
                log.warn("2. kkFileView进程异常退出");
                log.warn("3. 端口{}被其他程序占用", KKFILEVIEW_PORT);
                log.warn("请检查: third-party/kkfileview.log");
            }
        } catch (Exception e) {
            log.error("检查kkFileView服务健康状态时发生异常", e);
        }
    }
}
