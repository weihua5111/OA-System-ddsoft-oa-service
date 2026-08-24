package org.flowengine.common.core.utils;

/**
 * Net工具类
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class NetUtils {

    private static final String LOCALHOST = "127.0.0.1";
    private static final String UNKNOWN = "unknown";

    /**
     * 判断是否为内网IP
     */
    public static boolean isInnerIP(String ip) {
        if (ip == null || ip.isEmpty() || UNKNOWN.equalsIgnoreCase(ip)) {
            return false;
        }
        // 本机地址
        if (LOCALHOST.equals(ip) || "0:0:0:0:0:0:0:1".equals(ip)) {
            return true;
        }
        // 10.0.0.0 - 10.255.255.255
        if (ip.startsWith("10.")) {
            return true;
        }
        // 172.16.0.0 - 172.31.255.255
        if (ip.startsWith("172.")) {
            String[] parts = ip.split("\\.");
            if (parts.length >= 2) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    return second >= 16 && second <= 31;
                } catch (NumberFormatException e) {
                    return false;
                }
            }
        }
        // 192.168.0.0 - 192.168.255.255
        if (ip.startsWith("192.168.")) {
            return true;
        }
        return false;
    }

    /**
     * 获取本地主机名
     */
    public static String getLocalhostName() {
        try {
            return java.net.InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "unknown";
        }
    }

    /**
     * 获取本地IP地址
     */
    public static String getLocalhostStr() {
        try {
            return java.net.InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    /**
     * 判断端口是否可用
     */
    public static boolean isPortAvailable(String host, int port) {
        try (java.net.Socket socket = new java.net.Socket()) {
            socket.connect(new java.net.InetSocketAddress(host, port), 1000);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 判断URL是否可访问
     */
    public static boolean isUrlAccessible(String urlStr) {
        try {
            java.net.URL url = new java.net.URL(urlStr);
            java.net.HttpURLConnection connection = (java.net.HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(2000);
            connection.setReadTimeout(2000);
            return connection.getResponseCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }
}
