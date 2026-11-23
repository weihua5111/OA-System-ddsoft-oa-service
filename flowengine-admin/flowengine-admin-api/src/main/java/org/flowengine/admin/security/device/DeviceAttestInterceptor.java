package org.flowengine.admin.security.device;

import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.DeviceAttestService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 官方客户端准入拦截器（20261121-chenweihua）。
 *
 * <p>刻意不使用 security.excludes 做白名单——历史教训 F-01：前缀式排除会让
 * SaInterceptor 整条不执行。这里用独立的 protected/excluded path 列表，
 * 命中 excluded 或 exemptClientIds 才放行，其余在 enforce=true 时验签失败直接 403。
 */
@Slf4j
@RequiredArgsConstructor
public class DeviceAttestInterceptor implements HandlerInterceptor {

    private final DeviceAttestService deviceAttestService;
    private final DeviceAttestProperties properties;
    private final org.springframework.util.AntPathMatcher pathMatcher =
        new org.springframework.util.AntPathMatcher();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
        throws IOException {
        if (!properties.isEnabled()) return true;

        String path = request.getRequestURI();
        if (matches(request, path, properties.getExcludedPathPatterns())) return true;
        if (!matches(request, path, properties.getProtectedPathPatterns())) return true;
        if (isExemptClient(request)) return true;

        DeviceAttestService.VerifyResult result = deviceAttestService.verify(request);
        if (result.ok()) return true;

        if (!properties.isEnforce()) {
            log.warn("[DeviceAttest] 观察模式放行（enforce=false）reason={} uri={}", result.reason(), path);
            return true;
        }

        log.warn("[DeviceAttest] 拒绝请求 reason={} uri={}", result.reason(), path);
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        // 20261121-chenweihua: 返回机器可识别的专用标记（code=4031 + deviceAttest=true），
        // 让 oa-web 响应拦截器把它与普通权限 403 区分开，弹一次性友好引导而不是逐条
        // 「无权限访问（403）：GET /fe/...」技术文案。具体 reason 只留服务端日志，不暴露给用户。
        response.getWriter().write(
            "{\"code\":4031,\"deviceAttest\":true,"
                + "\"msg\":\"当前系统仅允许通过官方桌面客户端访问，请使用官方客户端登录。\"}");
        return false;
    }

    /** 路径匹配：同时看原始 URI 与 Spring 已解析出的匹配模式 */
    private boolean matches(HttpServletRequest request, String path, List<String> patterns) {
        if (patterns == null || patterns.isEmpty()) return false;
        Object raw = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        String candidate = raw instanceof String s && !s.isEmpty() ? s : path;
        for (String pattern : patterns) {
            if (pathMatcher.match(pattern, path) || pathMatcher.match(pattern, candidate)) {
                return true;
            }
        }
        return false;
    }

    /** 先信请求头 clientid，再读 token extra；appfa 独立 clientId 命中后直接豁免 */
    private boolean isExemptClient(HttpServletRequest request) {
        List<String> exempt = properties.getExemptClientIds();
        if (exempt == null || exempt.isEmpty()) return false;
        String headerClientId = request.getHeader(LoginHelper.CLIENT_KEY);
        if (headerClientId != null && exempt.contains(headerClientId)) return true;
        try {
            Object extra = StpUtil.getExtra(LoginHelper.CLIENT_KEY);
            return extra != null && exempt.contains(extra.toString());
        } catch (Exception e) {
            // 未登录/无 extra 上下文时按正常流程验签，不豁免
            return false;
        }
    }
}
