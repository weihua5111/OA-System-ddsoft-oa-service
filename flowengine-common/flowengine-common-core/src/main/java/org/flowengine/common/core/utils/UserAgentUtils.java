package org.flowengine.common.core.utils;

import cn.hutool.http.useragent.UserAgent;
import cn.hutool.http.useragent.UserAgentUtil;
import jakarta.servlet.http.HttpServletRequest;

/**
 * User-Agent 解析辅助
 * <p>
 * hutool 的 {@link UserAgentUtil#parse(String)} 在请求没带 User-Agent（缺失或空白）时直接返回
 * null，解析出的对象里浏览器、操作系统子项也可能缺失。浏览器与操作系统只是登录链路里的
 * 辅助统计信息，客户端用什么方式调用（脚本、SDK、非 Web 线程）不该让在线用户记录和登录日志
 * 整体失败，因此统一在这里做空值兜底。
 *
 * @author 陈伟华
 */
public class UserAgentUtils {

    /**
     * 无法识别时的占位文案
     */
    public static final String UNKNOWN = "Unknown";

    private UserAgentUtils() {
    }

    /**
     * 解析请求头中的 User-Agent
     *
     * @param request 当前请求，允许为 null（非 Web 线程调用）
     * @return 解析结果；请求缺失或未携带 User-Agent 时返回 null，调用方无需再判空
     */
    public static UserAgent parse(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        return UserAgentUtil.parse(request.getHeader("User-Agent"));
    }

    /**
     * 获取浏览器名称
     */
    public static String getBrowserName(UserAgent userAgent) {
        if (userAgent == null || userAgent.getBrowser() == null) {
            return UNKNOWN;
        }
        return blankToUnknown(userAgent.getBrowser().getName());
    }

    /**
     * 获取操作系统名称
     */
    public static String getOsName(UserAgent userAgent) {
        if (userAgent == null || userAgent.getOs() == null) {
            return UNKNOWN;
        }
        return blankToUnknown(userAgent.getOs().getName());
    }

    private static String blankToUnknown(String name) {
        return name == null || name.isBlank() ? UNKNOWN : name;
    }
}
