package org.flowengine.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.net.Socket;
import java.net.URI;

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

    @Value("${kkfileview.enabled:true}")
    private boolean enabled;

    @Value("${kkfileview.server-url:http://localhost:8012}")
    private String serverUrl;

    @Override
    public void run(String... args) {
        log.info("===========================================");
        log.info("KkFileViewStartupCheck.run() 已调用");
        log.info("kkfileview.enabled: " + enabled);
        log.info("kkfileview.server-url: " + serverUrl);
        log.info("===========================================");

        if (!enabled) {
            log.info("kkFileView服务未启用，跳过健康检查");
            log.info("kkFileView服务未启用，跳过健康检查");
            return;
        }

        int port = resolvePort(serverUrl);
        String host = resolveHost(serverUrl);

        log.info("===========================================");
        log.info("开始检查kkFileView服务健康状态...");
        log.info("kkFileView服务地址: {}", serverUrl);
        log.info("===========================================");

        try {
            // 按配置的独立部署地址探活，不再固定扫本机 8012
            if (isPortReachable(host, port)) {
                log.info("✓ kkFileView服务连接成功，地址 {}", serverUrl);
                log.info("✓ 文件预览功能可用");
            } else {
                log.warn("✗ kkFileView服务连接失败，地址 {}", serverUrl);
                log.warn("✗ 可能的原因：");
                log.warn("  1. kkFileView未启动");
                log.warn("  2. 网络或防火墙未放行 {} 端口", port);
                log.warn("  3. KKFILEVIEW_SERVER_URL 指向了错误地址");
                log.warn("✗ 集成方式见 KKFILEVIEW-INTEGRATION.md；文件预览功能将降级为下载模式");
            }
        } catch (Exception e) {
            log.error("检查kkFileView服务健康状态时发生异常", e);
            log.info("✗ kkFileView服务检查异常: " + e.getMessage());
        }
    }

    private static int resolvePort(String url) {
        try {
            URI uri = URI.create(url);
            if (uri.getPort() > 0) {
                return uri.getPort();
            }
            return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
        } catch (Exception e) {
            return 80;
        }
    }

    private static String resolveHost(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null || host.isBlank() ? "localhost" : host;
        } catch (Exception e) {
            return "localhost";
        }
    }

    private boolean isPortReachable(String host, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new java.net.InetSocketAddress(host, port), 2000);
            return socket.isConnected();
        } catch (Exception e) {
            return false;
        }
    }
}
