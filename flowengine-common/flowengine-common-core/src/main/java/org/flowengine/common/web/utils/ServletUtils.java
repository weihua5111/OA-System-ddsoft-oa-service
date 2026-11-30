package org.flowengine.common.web.utils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

/**
 * Servlet 工具类
 *
 */
public class ServletUtils {

    /**
     * 获取 HttpServletRequest 对象
     */
    public static HttpServletRequest getRequest() {
        ServletRequestAttributes attributes = getRequestAttributes();
        return attributes != null ? attributes.getRequest() : null;
    }

    /**
     * 获取 HttpServletResponse 对象
     */
    public static HttpServletResponse getResponse() {
        ServletRequestAttributes attributes = getRequestAttributes();
        return attributes != null ? attributes.getResponse() : null;
    }

    /**
     * 获取 HttpSession 对象
     */
    public static HttpSession getSession() {
        HttpServletRequest request = getRequest();
        return request != null ? request.getSession() : null;
    }

    /**
     * 获取请求属性
     */
    public static ServletRequestAttributes getRequestAttributes() {
        return (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
    }

    /**
     * 获取请求参数
     */
    public static String getParameter(String name) {
        HttpServletRequest request = getRequest();
        return request != null ? request.getParameter(name) : null;
    }

    /**
     * 获取请求参数（带默认值）
     */
    public static String getParameter(String name, String defaultValue) {
        String value = getParameter(name);
        return value != null ? value : defaultValue;
    }

    /**
     * 获取请求参数（整数）
     */
    public static Integer getParameterToInt(String name) {
        String value = getParameter(name);
        if (value != null && !value.isEmpty()) {
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * 获取请求参数（整数，带默认值）
     */
    public static Integer getParameterToInt(String name, Integer defaultValue) {
        Integer value = getParameterToInt(name);
        return value != null ? value : defaultValue;
    }

    /**
     * 获取请求参数（长整数）
     */
    public static Long getParameterToLong(String name) {
        String value = getParameter(name);
        if (value != null && !value.isEmpty()) {
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * 获取请求参数（长整数，带默认值）
     */
    public static Long getParameterToLong(String name, Long defaultValue) {
        Long value = getParameterToLong(name);
        return value != null ? value : defaultValue;
    }

    /**
     * 获取请求参数（布尔值）
     */
    public static Boolean getParameterToBoolean(String name) {
        String value = getParameter(name);
        if (value != null && !value.isEmpty()) {
            return Boolean.parseBoolean(value);
        }
        return null;
    }

    /**
     * 获取请求参数（布尔值，带默认值）
     */
    public static Boolean getParameterToBoolean(String name, Boolean defaultValue) {
        Boolean value = getParameterToBoolean(name);
        return value != null ? value : defaultValue;
    }

    /**
     * 获取所有请求参数
     */
    public static Map<String, String> getParams() {
        HttpServletRequest request = getRequest();
        Map<String, String> params = new HashMap<>();
        if (request != null) {
            Enumeration<String> paramNames = request.getParameterNames();
            while (paramNames.hasMoreElements()) {
                String paramName = paramNames.nextElement();
                params.put(paramName, request.getParameter(paramName));
            }
        }
        return params;
    }

    /**
     * 获取请求头
     */
    public static String getHeader(String name) {
        HttpServletRequest request = getRequest();
        return request != null ? request.getHeader(name) : null;
    }

    /**
     * 获取请求方法
     */
    public static String getMethod() {
        HttpServletRequest request = getRequest();
        return request != null ? request.getMethod() : null;
    }

    /**
     * 获取请求URI
     */
    public static String getRequestURI() {
        HttpServletRequest request = getRequest();
        return request != null ? request.getRequestURI() : null;
    }

    /**
     * 获取请求URL
     */
    public static String getRequestURL() {
        HttpServletRequest request = getRequest();
        if (request != null) {
            StringBuffer url = request.getRequestURL();
            return url != null ? url.toString() : null;
        }
        return null;
    }

    /**
     * 获取上下文路径
     */
    public static String getContextPath() {
        HttpServletRequest request = getRequest();
        return request != null ? request.getContextPath() : null;
    }

    /**
     * 获取客户端IP地址
     *
     * <p>仅当请求来自可信代理时才采信 X-Forwarded-For 等转发头，且从右向左取第一个
     * 非可信代理 IP（最右侧由可信代理追加，左侧可被客户端伪造）；非代理直连一律用 remoteAddr。
     * 默认只信任环回地址；反向代理部署须通过 FLOWENGINE_TRUSTED_PROXY_NETS 显式配置网段，
     * 避免同网段任意主机直连时被误判为代理。也可用 {@link #setTrustedProxyChecker} 编程收紧。
     */
    public static String getClientIP() {
        HttpServletRequest request = getRequest();
        if (request == null) {
            return null;
        }
        String remoteAddr = request.getRemoteAddr();
        // 非可信代理直连：忽略一切客户端可设的转发头，直接用 remoteAddr
        if (!isTrustedProxy(remoteAddr)) {
            return remoteAddr;
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            return remoteAddr;
        }
        // 多级代理：从右向左取第一个非可信代理 IP（防客户端伪造左侧 XFF）
        if (ip.contains(",")) {
            String[] parts = ip.split(",");
            for (int i = parts.length - 1; i >= 0; i--) {
                String candidate = parts[i].trim();
                if (!candidate.isEmpty() && !"unknown".equalsIgnoreCase(candidate) && !isTrustedProxy(candidate)) {
                    return candidate;
                }
            }
            return parts[0].trim();
        }
        return ip.trim();
    }

    /**
     * 可信代理判定器。默认仅环回；反向代理通过环境变量显式登记网段，
     * 避免把全部 site-local 地址默认当成代理。
     */
    private static volatile java.util.function.Predicate<String> trustedProxyChecker = buildDefaultTrustedProxyChecker();

    /**
     * 覆盖可信代理判定逻辑（如生产仅信任指定 nginx 网段）。传 null 忽略。
     */
    public static void setTrustedProxyChecker(java.util.function.Predicate<String> checker) {
        if (checker != null) {
            trustedProxyChecker = checker;
        }
    }

    private static boolean isTrustedProxy(String ip) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        try {
            return trustedProxyChecker.test(ip);
        } catch (Exception e) {
            return false;
        }
    }

    private static java.util.function.Predicate<String> buildDefaultTrustedProxyChecker() {
        String configured = System.getProperty("flowengine.trusted-proxy-nets");
        if (configured == null || configured.isBlank()) {
            configured = System.getenv("FLOWENGINE_TRUSTED_PROXY_NETS");
        }
        if (configured == null || configured.isBlank()) {
            return ServletUtils::isLoopbackAddress;
        }
        String[] nets = configured.split(",");
        return ip -> {
            for (String net : nets) {
                if (isInNetwork(ip, net.trim())) {
                    return true;
                }
            }
            // 显式配置后环回地址仍然可信，便于同机反向代理与本地联调
            return isLoopbackAddress(ip);
        };
    }

    private static boolean isLoopbackAddress(String ip) {
        try {
            return java.net.InetAddress.getByName(ip).isLoopbackAddress();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 判断 IP 是否落在 CIDR 网段内；不带掩码时按单地址精确匹配。
     */
    private static boolean isInNetwork(String ip, String network) {
        if (network == null || network.isBlank()) {
            return false;
        }
        try {
            java.net.InetAddress address = java.net.InetAddress.getByName(ip);
            String[] parts = network.split("/");
            java.net.InetAddress base = java.net.InetAddress.getByName(parts[0]);
            byte[] addressBytes = address.getAddress();
            byte[] baseBytes = base.getAddress();
            if (addressBytes.length != baseBytes.length) {
                return false;
            }
            int prefix = parts.length == 1 ? baseBytes.length * 8 : Integer.parseInt(parts[1]);
            if (prefix < 0 || prefix > baseBytes.length * 8) {
                return false;
            }
            for (int bit = 0; bit < prefix; bit++) {
                int mask = 0x80 >>> (bit % 8);
                if ((addressBytes[bit / 8] & mask) != (baseBytes[bit / 8] & mask)) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 判断是否为 AJAX 请求
     */
    public static boolean isAjaxRequest() {
        HttpServletRequest request = getRequest();
        if (request == null) {
            return false;
        }
        String requestedWith = request.getHeader("X-Requested-With");
        return "XMLHttpRequest".equalsIgnoreCase(requestedWith);
    }

    /**
     * 判断是否为 GET 请求
     */
    public static boolean isGetRequest() {
        HttpServletRequest request = getRequest();
        if (request == null) {
            return false;
        }
        return "GET".equalsIgnoreCase(request.getMethod());
    }

    /**
     * 判断是否为 POST 请求
     */
    public static boolean isPostRequest() {
        HttpServletRequest request = getRequest();
        if (request == null) {
            return false;
        }
        return "POST".equalsIgnoreCase(request.getMethod());
    }

    /**
     * 将对象写入响应
     */
    public static void write(Object object) {
        HttpServletResponse response = getResponse();
        if (response != null && object != null) {
            try {
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(object.toString());
            } catch (IOException e) {
                // ignore
            }
        }
    }

    /**
     * 重定向
     */
    public static void redirect(String url) {
        HttpServletResponse response = getResponse();
        if (response != null) {
            try {
                response.sendRedirect(url);
            } catch (IOException e) {
                // ignore
            }
        }
    }

    /**
     * 设置响应属性
     */
    public static void setAttribute(String name, Object value) {
        HttpServletRequest request = getRequest();
        if (request != null) {
            request.setAttribute(name, value);
        }
    }

    /**
     * 获取响应属性
     */
    public static Object getAttribute(String name) {
        HttpServletRequest request = getRequest();
        return request != null ? request.getAttribute(name) : null;
    }

    /**
     * 移除响应属性
     */
    public static void removeAttribute(String name) {
        HttpServletRequest request = getRequest();
        if (request != null) {
            request.removeAttribute(name);
        }
    }

}
