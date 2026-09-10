package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20260908-新增：浏览器支持检测服务
 * <p>
 * 功能说明：
 * 1. 根据User-Agent检测浏览器类型和版本
 * 2. 判断各实时通信协议的浏览器支持情况
 * 3. 动态决定是否启用特定协议
 * 4. 提供浏览器兼容性建议
 * <p>
 * 支持的协议：
 * - WebSocket: 主流浏览器都支持
 * - SSE: 现代浏览器支持，IE不支持
 * - MQTT: 通过WebSocket支持，依赖WebSocket
 * - WebTransport: Chrome 97+, Edge 97+ 支持
 *
 * @author chenweihua, 2026-09-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImBrowserSupportDetector {

    /**
     * 浏览器类型枚举
     */
    public enum BrowserType {
        CHROME("Chrome"),
        EDGE("Edge"),
        FIREFOX("Firefox"),
        SAFARI("Safari"),
        OPERA("Opera"),
        IE("Internet Explorer"),
        UNKNOWN("Unknown");

        private final String name;

        BrowserType(String name) {
            this.name = name;
        }
    }

    /**
     * 浏览器版本信息
     */
    public static class BrowserInfo {
        private BrowserType type;
        private String version;
        private String os;
        private String userAgent;
        private boolean mobile;
        private boolean tablet;

        // Getters and Setters
        public BrowserType getType() { return type; }
        public void setType(BrowserType type) { this.type = type; }
        public String getVersion() { return version; }
        public void setVersion(String version) { this.version = version; }
        public String getOs() { return os; }
        public void setOs(String os) { this.os = os; }
        public String getUserAgent() { return userAgent; }
        public void setUserAgent(String userAgent) { this.userAgent = userAgent; }
        public boolean isMobile() { return mobile; }
        public void setMobile(boolean mobile) { this.mobile = mobile; }
        public boolean isTablet() { return tablet; }
        public void setTablet(boolean tablet) { this.tablet = tablet; }
    }

    /**
     * 协议支持情况
     */
    public static class ProtocolSupport {
        private boolean webSocket;
        private boolean sse;
        private boolean mqtt;
        private boolean webTransport;
        private String recommendedProtocol;
        private String reason;

        // Getters and Setters
        public boolean isWebSocket() { return webSocket; }
        public void setWebSocket(boolean webSocket) { this.webSocket = webSocket; }
        public boolean isSse() { return sse; }
        public void setSse(boolean sse) { this.sse = sse; }
        public boolean isMqtt() { return mqtt; }
        public void setMqtt(boolean mqtt) { this.mqtt = mqtt; }
        public boolean isWebTransport() { return webTransport; }
        public void setWebTransport(boolean webTransport) { this.webTransport = webTransport; }
        public String getRecommendedProtocol() { return recommendedProtocol; }
        public void setRecommendedProtocol(String recommendedProtocol) { this.recommendedProtocol = recommendedProtocol; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }

    // 用户浏览器信息缓存
    private final Map<String, BrowserInfo> browserInfoCache = new ConcurrentHashMap<>();

    // 协议支持缓存
    private final Map<String, ProtocolSupport> protocolSupportCache = new ConcurrentHashMap<>();

    // User-Agent 正则表达式
    private static final Pattern CHROME_PATTERN = Pattern.compile("Chrome/(\\d+\\.\\d+\\.\\d+\\.\\d+)");
    private static final Pattern EDGE_PATTERN = Pattern.compile("Edg/(\\d+\\.\\d+\\.\\d+\\.\\d+)");
    private static final Pattern FIREFOX_PATTERN = Pattern.compile("Firefox/(\\d+\\.\\d+)");
    private static final Pattern SAFARI_PATTERN = Pattern.compile("Version/(\\d+\\.\\d+).*Safari");
    private static final Pattern OPERA_PATTERN = Pattern.compile("OPR/(\\d+\\.\\d+\\.\\d+\\.\\d+)");
    private static final Pattern IE_PATTERN = Pattern.compile("MSIE (\\d+\\.\\d+)|Trident/.*rv:(\\d+\\.\\d+)");

    /**
     * 检测浏览器信息
     *
     * @param userAgent User-Agent字符串
     * @return 浏览器信息
     */
    public BrowserInfo detectBrowser(String userAgent) {
        if (userAgent == null || userAgent.isEmpty()) {
            return createDefaultBrowserInfo();
        }

        // 检查缓存
        String cacheKey = userAgent.hashCode() + "";
        if (browserInfoCache.containsKey(cacheKey)) {
            return browserInfoCache.get(cacheKey);
        }

        BrowserInfo info = new BrowserInfo();
        info.setUserAgent(userAgent);

        // 检测浏览器类型和版本
        detectBrowserTypeAndVersion(info, userAgent);

        // 检测操作系统
        detectOS(info, userAgent);

        // 检测设备类型
        detectDeviceType(info, userAgent);

        // 缓存结果
        browserInfoCache.put(cacheKey, info);

        log.debug("[BrowserDetector] 检测到浏览器: type={}, version={}, os={}, mobile={}",
                info.getType(), info.getVersion(), info.getOs(), info.isMobile());

        return info;
    }

    /**
     * 检测浏览器类型和版本
     */
    private void detectBrowserTypeAndVersion(BrowserInfo info, String userAgent) {
        String ua = userAgent;

        // Edge (基于Chromium)
        Matcher edgeMatcher = EDGE_PATTERN.matcher(ua);
        if (edgeMatcher.find()) {
            info.setType(BrowserType.EDGE);
            info.setVersion(edgeMatcher.group(1));
            return;
        }

        // Chrome
        Matcher chromeMatcher = CHROME_PATTERN.matcher(ua);
        if (chromeMatcher.find() && !ua.contains("Edg/")) {
            info.setType(BrowserType.CHROME);
            info.setVersion(chromeMatcher.group(1));
            return;
        }

        // Firefox
        Matcher firefoxMatcher = FIREFOX_PATTERN.matcher(ua);
        if (firefoxMatcher.find()) {
            info.setType(BrowserType.FIREFOX);
            info.setVersion(firefoxMatcher.group(1));
            return;
        }

        // Safari
        Matcher safariMatcher = SAFARI_PATTERN.matcher(ua);
        if (safariMatcher.find() && !ua.contains("Chrome")) {
            info.setType(BrowserType.SAFARI);
            info.setVersion(safariMatcher.group(1));
            return;
        }

        // Opera
        Matcher operaMatcher = OPERA_PATTERN.matcher(ua);
        if (operaMatcher.find()) {
            info.setType(BrowserType.OPERA);
            info.setVersion(operaMatcher.group(1));
            return;
        }

        // IE
        Matcher ieMatcher = IE_PATTERN.matcher(ua);
        if (ieMatcher.find()) {
            info.setType(BrowserType.IE);
            info.setVersion(ieMatcher.group(1) != null ? ieMatcher.group(1) : ieMatcher.group(2));
            return;
        }

        // 默认
        info.setType(BrowserType.UNKNOWN);
        info.setVersion("unknown");
    }

    /**
     * 检测操作系统
     */
    private void detectOS(BrowserInfo info, String userAgent) {
        String ua = userAgent.toLowerCase();

        if (ua.contains("windows")) {
            info.setOs("Windows");
        } else if (ua.contains("mac os x") || ua.contains("macintosh")) {
            info.setOs("macOS");
        } else if (ua.contains("linux")) {
            info.setOs("Linux");
        } else if (ua.contains("android")) {
            info.setOs("Android");
        } else if (ua.contains("iphone") || ua.contains("ipad")) {
            info.setOs("iOS");
        } else {
            info.setOs("Unknown");
        }
    }

    /**
     * 检测设备类型
     */
    private void detectDeviceType(BrowserInfo info, String userAgent) {
        String ua = userAgent.toLowerCase();

        if (ua.contains("mobile") || ua.contains("android") || ua.contains("iphone")) {
            info.setMobile(true);
        }

        if (ua.contains("tablet") || ua.contains("ipad")) {
            info.setTablet(true);
        }
    }

    /**
     * 检测协议支持情况
     *
     * @param userAgent User-Agent字符串
     * @return 协议支持情况
     */
    public ProtocolSupport detectProtocolSupport(String userAgent) {
        if (userAgent == null || userAgent.isEmpty()) {
            return createDefaultProtocolSupport();
        }

        // 检查缓存
        String cacheKey = userAgent.hashCode() + "";
        if (protocolSupportCache.containsKey(cacheKey)) {
            return protocolSupportCache.get(cacheKey);
        }

        BrowserInfo browserInfo = detectBrowser(userAgent);
        ProtocolSupport support = new ProtocolSupport();

        // WebSocket支持（几乎所有现代浏览器）
        support.setWebSocket(true);

        // SSE支持（IE不支持）
        support.setSse(browserInfo.getType() != BrowserType.IE);

        // MQTT支持（通过WebSocket，依赖WebSocket）
        support.setMqtt(support.isWebSocket());

        // WebTransport支持（Chrome 97+, Edge 97+）
        support.setWebTransport(checkWebTransportSupport(browserInfo));

        // 推荐协议
        determineRecommendedProtocol(support, browserInfo);

        // 缓存结果
        protocolSupportCache.put(cacheKey, support);

        log.info("[BrowserDetector] 协议支持检测: WS={}, SSE={}, MQTT={}, WebTransport={}, 推荐={}",
                support.isWebSocket(), support.isSse(), support.isMqtt(), support.isWebTransport(),
                support.getRecommendedProtocol());

        return support;
    }

    /**
     * 检查WebTransport支持
     */
    private boolean checkWebTransportSupport(BrowserInfo browserInfo) {
        if (browserInfo.getType() == BrowserType.CHROME) {
            return compareVersion(browserInfo.getVersion(), "97.0.0.0") >= 0;
        }

        if (browserInfo.getType() == BrowserType.EDGE) {
            return compareVersion(browserInfo.getVersion(), "97.0.0.0") >= 0;
        }

        return false;
    }

    /**
     * 版本比较
     */
    private int compareVersion(String version1, String version2) {
        try {
            String[] v1 = version1.split("\\.");
            String[] v2 = version2.split("\\.");

            for (int i = 0; i < Math.max(v1.length, v2.length); i++) {
                int num1 = i < v1.length ? Integer.parseInt(v1[i]) : 0;
                int num2 = i < v2.length ? Integer.parseInt(v2[i]) : 0;

                if (num1 != num2) {
                    return num1 - num2;
                }
            }
            return 0;
        } catch (Exception e) {
            log.warn("[BrowserDetector] 版本比较失败: version1={}, version2={}", version1, version2);
            return -1;
        }
    }

    /**
     * 确定推荐协议
     */
    private void determineRecommendedProtocol(ProtocolSupport support, BrowserInfo browserInfo) {
        if (support.isWebTransport()) {
            support.setRecommendedProtocol("WebTransport");
            support.setReason("浏览器支持WebTransport，推荐使用以获得最佳性能");
        } else if (support.isWebSocket()) {
            support.setRecommendedProtocol("WebSocket");
            support.setReason("WebSocket兼容性最好，作为主要推荐");
        } else if (support.isSse()) {
            support.setRecommendedProtocol("SSE");
            support.setReason("WebSocket不可用，SSE作为降级选择");
        } else {
            support.setRecommendedProtocol("Long-Polling");
            support.setReason("实时协议不可用，使用长轮询兜底");
        }
    }

    /**
     * 创建默认浏览器信息
     */
    private BrowserInfo createDefaultBrowserInfo() {
        BrowserInfo info = new BrowserInfo();
        info.setType(BrowserType.UNKNOWN);
        info.setVersion("unknown");
        info.setOs("Unknown");
        info.setMobile(false);
        info.setTablet(false);
        return info;
    }

    /**
     * 创建默认协议支持
     */
    private ProtocolSupport createDefaultProtocolSupport() {
        ProtocolSupport support = new ProtocolSupport();
        support.setWebSocket(true);
        support.setSse(true);
        support.setMqtt(true);
        support.setWebTransport(false);
        support.setRecommendedProtocol("WebSocket");
        support.setReason("未知浏览器，使用保守策略");
        return support;
    }

    /**
     * 清除缓存
     */
    public void clearCache() {
        browserInfoCache.clear();
        protocolSupportCache.clear();
        log.info("[BrowserDetector] 缓存已清除");
    }

    /**
     * 获取缓存统计
     */
    public Map<String, Object> getCacheStats() {
        return Map.of(
                "browserInfoCacheSize", browserInfoCache.size(),
                "protocolSupportCacheSize", protocolSupportCache.size()
        );
    }
}