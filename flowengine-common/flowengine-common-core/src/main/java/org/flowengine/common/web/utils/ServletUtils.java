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
 * @author 陈伟华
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
     */
    public static String getClientIP() {
        HttpServletRequest request = getRequest();
        if (request == null) {
            return null;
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
            ip = request.getRemoteAddr();
        }
        // 多个代理的情况，取第一个IP
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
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
