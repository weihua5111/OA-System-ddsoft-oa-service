package org.flowengine.common.web.filter;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.web.config.properties.XssConstants;
import org.flowengine.common.web.config.properties.XssProperties;
import org.springframework.http.HttpMethod;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 防止 XSS 攻击的过滤器（增强版）
 *
 * <p>功能特性：
 * <ul>
 *   <li>支持 STRICT / NORMAL / RICH_TEXT 三种清理模式</li>
 *   <li>自动识别 JSON 请求体并进行处理</li>
 *   <li>可配置排除路径（跳过静态资源等）</li>
 *   <li>GET/DELETE 请求自动跳过（参数在 URL 中，已在服务端处理）</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class XssFilter implements Filter {

    public List<String> excludes = new ArrayList<>();
    private XssProperties properties;

    public void setExcludeUrls(List<String> excludeUrls) {
        if (excludeUrls != null) {
            this.excludes.addAll(excludeUrls);
        }
    }

    public void setProperties(XssProperties properties) {
        this.properties = properties;
    }

    @Override
    public void init(FilterConfig filterConfig) {
        ServletContext context = filterConfig.getServletContext();
        // 从 Spring 容器获取 XssProperties
        this.properties = (XssProperties) context.getAttribute(XssProperties.class.getName());
        if (properties != null) {
            excludes.addAll(properties.getExcludeUrls());
        }
        log.info("XSS Filter initialized with {} exclude URLs", excludes.size());
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
        throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        if (shouldSkip(req)) {
            chain.doFilter(request, response);
            return;
        }

        String mode = properties != null ? properties.getMode() : XssConstants.XSS_MODE_NORMAL;
        XssHttpServletRequestWrapper xssRequest = new XssHttpServletRequestWrapper((HttpServletRequest) request, mode);
        chain.doFilter(xssRequest, response);
    }

    /**
     * 判断是否应该跳过 XSS 过滤
     */
    private boolean shouldSkip(HttpServletRequest request) {
        String url = request.getServletPath();
        String method = request.getMethod();

        // GET、DELETE 跳过（参数在 URL 中，服务端已处理）
        if (method == null || HttpMethod.GET.matches(method) || HttpMethod.DELETE.matches(method)) {
            return true;
        }

        // 排除路径匹配
        if (excludes.isEmpty()) {
            return false;
        }
        for (String pattern : excludes) {
            if (pattern != null) {
                if (pattern.equals(url)) {
                    return true;
                }
                if (pattern.contains("*")) {
                    String regex = pattern.replace(".", "\\.").replace("*", ".*");
                    if (url.matches(regex)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public void destroy() {
        // 清理资源
    }
}
