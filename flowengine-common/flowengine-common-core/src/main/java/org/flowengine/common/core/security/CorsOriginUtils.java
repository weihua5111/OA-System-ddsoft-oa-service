package org.flowengine.common.core.security;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * CORS 来源白名单判定工具。
 *
 * <p>系统的跨域授权分散在 MVC 的 CORS 映射、安全头过滤器和加密响应包装器三处，
 * 若各自实现一套匹配逻辑，很容易出现「一处收紧、另一处仍放通」的缺口。
 * 这里收敛成唯一策略源：三处都调用 {@link #resolve} 决定是否下发跨域授权。
 *
 * <p>只支持精确匹配，不支持 {@code *.example.com} 这类通配。通配来源会把授权范围
 * 扩大到同一域名下所有未受控的子站，OWASP 与主流网关均建议显式枚举；
 * 且精确匹配可用哈希集合 O(1) 命中，不必在请求路径上跑正则。
 */
public final class CorsOriginUtils {

    private CorsOriginUtils() {
    }

    /**
     * 解析逗号分隔的来源白名单。
     *
     * @param csv 配置项原始值，允许为空（表示部署方尚未配置白名单）
     * @return 归一化后的来源集合；未配置时返回空集合
     */
    public static Set<String> parse(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        Set<String> allowed = new HashSet<>();
        for (String item : csv.split(",")) {
            String origin = normalize(item);
            if (!origin.isEmpty()) {
                allowed.add(origin);
            }
        }
        return allowed;
    }

    /**
     * 判定请求来源是否可授予跨域授权。
     *
     * @param allowed {@link #parse} 得到的白名单
     * @param origin  请求头 Origin，同源请求为 null
     * @return 命中白名单时返回该来源原文（供回显），否则返回 null 表示不下发跨域授权
     */
    public static String resolve(Set<String> allowed, String origin) {
        if (origin == null || origin.isBlank() || allowed == null || allowed.isEmpty()) {
            return null;
        }
        return allowed.contains(normalize(origin)) ? origin : null;
    }

    /** 去掉头尾空白与结尾斜杠并统一小写，避免大小写或尾斜杠差异导致白名单失效。 */
    private static String normalize(String origin) {
        String value = origin.trim();
        if (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        // 小写化必须使用固定 Locale，否则在 tr/az 区域下 I/i 映射不同会漏判
        return value.toLowerCase(Locale.ROOT);
    }
}
