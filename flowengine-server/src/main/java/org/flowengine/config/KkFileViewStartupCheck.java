package org.flowengine.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.net.Socket;

/**
 * kkFileView启动时健康检查
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：OA项目启动时检查kkFileView服务是否可用
 */
@Slf4j
@Component
public class KkFileViewStartupCheck implements CommandLineRunner {

    @Value("${kkfileview.enabled:false}")
    private boolean enabled;

    @Value("${kkfileview.server-url:http://localhost:8012}")
    private String serverUrl;

    private static final int KKFILEVIEW_PORT = 8012;

    @Override
    public void run(String... args) {
        System.out.println("===========================================");
        System.out.println("KkFileViewStartupCheck.run() 已调用");
        System.out.println("kkfileview.enabled: " + enabled);
        System.out.println("kkfileview.server-url: " + serverUrl);
        System.out.println("===========================================");

        if (!enabled) {
            log.info("kkFileView服务未启用，跳过健康检查");
            System.out.println("kkFileView服务未启用，跳过健康检查");
            return;
        }

        log.info("===========================================");
        log.info("开始检查kkFileView服务健康状态...");
        log.info("kkFileView服务地址: {}", serverUrl);
        log.info("===========================================");

        try {
            // 检查端口是否在监听
            if (isPortInUse(KKFILEVIEW_PORT)) {
                log.info("✓ kkFileView服务连接成功，端口{}已监听", KKFILEVIEW_PORT);
                log.info("✓ kkFileView服务地址: {}", serverUrl);
                log.info("✓ 文件预览功能可用");
                System.out.println("✓ kkFileView服务连接成功，端口" + KKFILEVIEW_PORT + "已监听");
            } else {
                log.warn("✗ kkFileView服务连接失败，端口{}未监听", KKFILEVIEW_PORT);
                log.warn("✗ 可能的原因：");
                log.warn("  1. kkFileView未启动");
                log.warn("  2. kkFileView启动失败");
                log.warn("  3. 端口{}被其他程序占用", KKFILEVIEW_PORT);
                log.warn("✗ 解决方法：");
                log.warn("  - 运行: start-kkfileview.bat");
                log.warn("  - 或运行: start-all.bat");
                log.warn("  - 检查日志: third-party/kkfileview.log");
                log.warn("✗ 文件预览功能将降级为下载模式");
                System.out.println("✗ kkFileView服务连接失败，端口" + KKFILEVIEW_PORT + "未监听");
            }
        } catch (Exception e) {
            log.error("检查kkFileView服务健康状态时发生异常", e);
            e.printStackTrace();
        }

        log.info("===========================================");
    }

    /**
     * 检查端口是否被占用
     */
    private boolean isPortInUse(int port) {
        try (Socket socket = new Socket("localhost", port)) {
            return socket.isConnected();
        } catch (Exception e) {
            return false;
        }
    }
}
