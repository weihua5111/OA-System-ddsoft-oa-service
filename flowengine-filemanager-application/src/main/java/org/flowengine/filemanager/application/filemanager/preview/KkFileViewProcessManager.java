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
 * - kkFileView源码已集成到oa-service中，无需Submodule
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
        } catch (IOException e) {
            log.error("kkFileView自动启动失败（IO异常）", e);
            log.error("可能的原因：");
            log.error("1. kkFileView启动脚本不存在或路径错误");
            log.error("2. Java环境未正确配置");
            log.error("3. kkFileView配置文件有误");
            log.error("请检查项目根目录下的kkfileview文件夹");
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

        // 检查启动脚本是否存在
        String scriptPath = processBuilder.command().get(processBuilder.command().size() - 1);
        java.io.File scriptFile = new java.io.File(scriptPath);
        if (!scriptFile.exists()) {
            log.error("kkFileView启动脚本不存在: {}", scriptPath);
            log.error("请检查kkFileView源码是否正确复制到项目目录");
            throw new IOException("kkFileView启动脚本不存在: " + scriptPath);
        }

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
        String kkfileviewPath = getKkFileViewPath();
        String startupBat = kkfileviewPath + java.io.File.separator + "server" + java.io.File.separator + "src" + java.io.File.separator + "main" + java.io.File.separator + "bin" + java.io.File.separator + "startup.bat";
        
        log.info("kkFileView路径: {}", kkfileviewPath);
        log.info("启动脚本: {}", startupBat);
        
        return new ProcessBuilder("cmd", "/c", startupBat);
    }

    /**
     * 构建Unix启动命令
     */
    private ProcessBuilder buildUnixCommand() {
        String kkfileviewPath = getKkFileViewPath();
        String startupSh = kkfileviewPath + java.io.File.separator + "server" + java.io.File.separator + "src" + java.io.File.separator + "main" + java.io.File.separator + "bin" + java.io.File.separator + "startup.sh";
        
        log.info("kkFileView路径: {}", kkfileviewPath);
        log.info("启动脚本: {}", startupSh);
        
        return new ProcessBuilder("bash", startupSh);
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
}
