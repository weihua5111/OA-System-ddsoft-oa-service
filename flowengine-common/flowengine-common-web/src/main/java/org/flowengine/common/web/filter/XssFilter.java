package org.flowengine.common.web.filter;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.web.config.properties.XssProperties;
import org.springframework.http.HttpMethod;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 防止XSS攻击的过滤器
 *
 * @author 陈伟华
 */
@Slf4j
public class XssFilter implements Filter {
    /**
     * 排除链接
     */
    public List<String> excludes = new ArrayList<>();

    /**
     * XSS 配置属性（供外部手动注入时使用）
     */
    private XssProperties properties;

    /**
     * 手动设置排除URL列表（供外部调用）
     *
     * @param excludeUrls 排除URL列表
     */
    public void setExcludeUrls(List<String> excludeUrls) {
        if (excludeUrls != null) {
            this.excludes.addAll(excludeUrls);
        }
    }

    /**
     * 手动设置XSS配置属性（供外部调用）
     *
     * @param properties XSS配置属性
     */
    public void setProperties(XssProperties properties) {
        this.properties = properties;
    }

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        XssProperties properties = SpringUtils.getBean(XssProperties.class);
        excludes.addAll(properties.getExcludeUrls());
        log.info("XSS Filter initialized with {} exclude URLs", excludes.size());
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
        throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        if (handleExcludeURL(req, resp)) {
            chain.doFilter(request, response);
            return;
        }
        XssHttpServletRequestWrapper xssRequest = new XssHttpServletRequestWrapper((HttpServletRequest) request);
        chain.doFilter(xssRequest, response);
    }

    private boolean handleExcludeURL(HttpServletRequest request, HttpServletResponse response) {
        String url = request.getServletPath();
        String method = request.getMethod();
        // GET DELETE 不过滤
        if (method == null || HttpMethod.GET.matches(method) || HttpMethod.DELETE.matches(method)) {
            return true;
        }
        return StringUtils.matches(url, excludes);
    }

    @Override
    public void destroy() {

    }
}
