package org.flowengine.admin.config;

import cn.dev33.satoken.exception.SaTokenException;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.flowengine.common.core.constant.TenantConstants;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import java.io.IOException;
import java.util.Locale;

/**
 * Flowable 官方 REST 端点的认证与授权护栏。
 *
 * <p><b>背景</b>：{@code flowable-spring-boot-starter-rest} 注册了自己的 DispatcherServlet
 * （{@code /process-api}、{@code /cmmn-api}、{@code /dmn-api}、{@code /event-registry-api}、{@code /idm-api}）。
 * 本项目的 Sa-Token 拦截器只挂在真实 DispatcherServlet 上，覆盖不到这些子 servlet；
 * 同时 {@code flowable.idm.rest.auth-enabled: false} 又关掉了 Flowable 自带的 Basic 认证。
 * 因此此前这些端点存在匿名部署 BPMN（表达式/脚本任务 → RCE）、读取 IDM 用户表等风险。
 *
 * <p><b>20261129 加固（审计报告 P0-01 遗留项）</b>：原来的过滤器只做 {@code checkLogin()}，
 * 且依赖子 servlet 中的 {@code RequestContextHolder}；运行时实测该上下文在子 servlet 中读不到
 * 登录态，出现「有效 token 与匿名都返回 401」的 fail-closed 假象。一旦有人"修好"上下文读取，
 * 权限缺口就会立刻暴露。现在改为：
 * <ol>
 *   <li>直接从请求头读取 {@code Authorization: Bearer <token>}，用
 *       {@code StpUtil.getLoginIdByToken(token)} 解析登录态，不再依赖 servlet 上下文；</li>
 *   <li>所有端点必须已登录；</li>
 *   <li>流程/DMN/CMMN 的<b>模型与部署写操作</b>必须持有 {@code flow:model:deploy} 权限码，
 *       超管角色直接放行；</li>
 *   <li>{@code /idm-api/**} 仅超管可访问。</li>
 * </ol>
 *
 * <p>运行态（流程实例查询、任务办理等）仍保持登录即可访问，避免影响前端既有集成。
 *
 * @author chenweihua
 */
@Configuration
public class FlowableRestAuthConfig {

    /** Flowable 8 starter-rest 注册的子 servlet 路径，与 application.yml 顶部说明保持一致。 */
    private static final String[] FLOWABLE_SERVLET_PATHS = {
            "/process-api",
            "/cmmn-api",
            "/dmn-api",
            "/event-registry-api",
            "/idm-api"
    };

    /** 模型定义/部署类写操作的路径前缀；这些端点可提交带表达式的 BPMN/DMN，必须收权。 */
    private static final String[] DEFINITION_WRITE_PREFIXES = {
            "/process-api/repository/",
            "/cmmn-api/repository/",
            "/dmn-api/repository/",
            "/event-registry-api/repository/"
    };

    private static final String DEPLOY_PERMISSION = "flow:model:deploy";
    private static final String TOKEN_HEADER = "Authorization";
    private static final String TOKEN_PREFIX = "Bearer ";

    /**
     * 注册 Flowable REST 认证过滤器。
     * <p>每个路径同时注册「精确匹配」与「前缀匹配」两种 pattern：Flowable 内部
     * 再分发子路径（如 /process-api/repository/deployments），只注册精确匹配会漏。
     */
    @Bean
    public FilterRegistrationBean<Filter> flowableRestAuthFilter() {
        Filter filter = new FlowableRestAuthFilter();

        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>(filter);
        registration.setName("flowableRestAuthFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        for (String path : FLOWABLE_SERVLET_PATHS) {
            registration.addUrlPatterns(path);
            registration.addUrlPatterns(path + "/*");
        }
        return registration;
    }

    /** 从 Authorization 头解析 token；兼容带/不带 Bearer 前缀两种写法。 */
    static String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(TOKEN_HEADER);
        if (header == null || header.isBlank()) {
            return null;
        }
        String token = header.trim();
        if (token.regionMatches(true, 0, TOKEN_PREFIX, 0, TOKEN_PREFIX.length())) {
            token = token.substring(TOKEN_PREFIX.length()).trim();
        }
        return token.isEmpty() ? null : token;
    }

    /** 是否是对流程/DMN/CMMN 定义与部署的写操作。 */
    static boolean isDefinitionWrite(String requestUri, String method) {
        String upper = method == null ? "" : method.toUpperCase(Locale.ROOT);
        if ("GET".equals(upper) || "HEAD".equals(upper) || "OPTIONS".equals(upper)) {
            return false;
        }
        for (String prefix : DEFINITION_WRITE_PREFIXES) {
            if (requestUri.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    static class FlowableRestAuthFilter implements Filter {

        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            HttpServletRequest req = (HttpServletRequest) request;
            HttpServletResponse resp = (HttpServletResponse) response;

            String token = resolveToken(req);
            Object loginId = null;
            if (token != null) {
                try {
                    loginId = StpUtil.getLoginIdByToken(token);
                } catch (SaTokenException e) {
                    loginId = null;
                }
            }
            if (loginId == null) {
                write(resp, HttpServletResponse.SC_UNAUTHORIZED, "未登录或登录状态已失效");
                return;
            }

            boolean superAdmin = StpUtil.hasRole(loginId, TenantConstants.SUPER_ADMIN_ROLE_KEY);
            String uri = req.getRequestURI();

            // IDM 用户表只允许超管读取/修改
            if (uri.startsWith("/idm-api") && !superAdmin) {
                write(resp, HttpServletResponse.SC_FORBIDDEN, "无权限访问 Flowable IDM 接口");
                return;
            }

            // 定义与部署写操作：必须持有 flow:model:deploy，或为超管
            if (isDefinitionWrite(uri, req.getMethod())
                    && !superAdmin
                    && !StpUtil.hasPermission(loginId, DEPLOY_PERMISSION)) {
                write(resp, HttpServletResponse.SC_FORBIDDEN, "无权限操作 Flowable 模型与部署");
                return;
            }

            chain.doFilter(request, response);
        }

        /** 只回固定文案，不回显异常信息：异常信息里可能带 token 片段。 */
        private static void write(HttpServletResponse resp, int status, String message) throws IOException {
            resp.setStatus(status);
            resp.setContentType("application/json;charset=UTF-8");
            resp.getWriter().write("{\"code\":" + status + ",\"msg\":\"" + message + "\"}");
        }
    }
}
