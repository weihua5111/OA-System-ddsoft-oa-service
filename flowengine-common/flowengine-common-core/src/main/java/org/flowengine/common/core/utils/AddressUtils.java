package org.flowengine.common.core.utils;

import org.apache.commons.lang3.StringUtils;

/**
 * IP地址工具类
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class AddressUtils {

    private static final String UNKNOWN = "unknown";

    /**
     * 获取客户端真实IP地址
     */
    public static String getIpAddress(jakarta.servlet.http.HttpServletRequest request) {
        if (request == null) {
            return UNKNOWN;
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (StringUtils.isEmpty(ip) || UNKNOWN.equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (StringUtils.isEmpty(ip) || UNKNOWN.equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (StringUtils.isEmpty(ip) || UNKNOWN.equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (StringUtils.isEmpty(ip) || UNKNOWN.equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (StringUtils.isEmpty(ip) || UNKNOWN.equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
            if ("127.0.0.1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip)) {
                ip = getLocalIp();
            }
        }
        if ("unknown".equalsIgnoreCase(ip)) {
            ip = "unknown";
        }
        // 使用代理时，第一个IP为真实IP
        if (ip != null && ip.indexOf(",") > 0) {
            ip = ip.substring(0, ip.indexOf(","));
        }
        return "0:0:0:0:0:0:0:1".equals(ip) ? "127.0.0.1" : ip;
    }

    /**
     * 获取本地IP地址
     */
    public static String getLocalIp() {
        return NetUtils.getLocalhostStr();
    }

    /**
     * 获取IP地址
     */
    public static String getIp(String ipAddress) {
        if (StringUtils.isEmpty(ipAddress)) {
            return UNKNOWN;
        }
        if (!isValidIp(ipAddress)) {
            return UNKNOWN;
        }
        return ipAddress;
    }

    /**
     * 验证IP地址格式
     */
    private static boolean isValidIp(String ip) {
        if (ip == null || ip.isEmpty()) {
            return false;
        }
        String[] parts = ip.split("\\.");
        if (parts.length != 4) {
            return false;
        }
        try {
            for (String part : parts) {
                int value = Integer.parseInt(part);
                if (value < 0 || value > 255) {
                    return false;
                }
            }
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * 检查是否为内网IP
     */
    public static boolean isInnerIp(String ip) {
        return NetUtils.isInnerIP(ip);
    }

    /**
     * 获取IP地址位置信息（简化版本）
     */
    public static String getRealAddressByIP(String ip) {
        if (StringUtils.isEmpty(ip) || isInnerIp(ip)) {
            return "内网IP";
        }
        return "未知地区";
    }
}
