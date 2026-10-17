package org.flowengine.admin.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.SaTokenException;
import cn.dev33.satoken.stp.StpUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;

/**
 * Flowable 官方 REST 端点的登录校验。
 *
 * <p><b>20261017-chenweihua-安全加固（N-48，审计报告 P0）</b>
 *
 * <p><b>漏洞现状</b>：{@code flowable-spring-boot-starter-rest} 会注册自己的 DispatcherServlet
 * （{@code /process-api}、{@code /cmmn-api}、{@code /dmn-api}、{@code /event-registry-api}、{@code /idm-api}）。
 * 而本项目的认证完全依赖 Sa-Token 拦截器，它是靠 {@code WebMvcConfigurer#addInterceptors} 注册的，
 * <b>只作用于主 DispatcherServlet</b>，覆盖不到这些子 servlet；
 * 同时 {@code application.yml} 里 {@code flowable.idm.rest.auth-enabled: false}
 * 又关掉了 Flowable 自带的 Basic 认证。两层防护都没有，等于匿名即可：
 * <ul>
 *   <li>{@code POST /process-api/repository/deployments} 部署任意 BPMN（流程定义内可携带表达式、脚本任务）</li>
 *   <li>{@code POST /process-api/runtime/process-instances} 以任意身份启动流程</li>
 *   <li>{@code DELETE /process-api/runtime/process-instances/{id}} 终止他人流程</li>
 *   <li>{@code GET /idm-api/users} 读取 IDM 用户表</li>
 * </ul>
 *
 * <p><b>为什么用 Servlet Filter，而不是 Spring Security 的 SecurityFilterChain</b>：
 * <ol>
 *   <li><b>过滤器的作用域</b>：Servlet Filter 由 Servlet 容器在 DispatcherServlet 路由<b>之前</b>执行，
 *       对<b>所有</b> servlet 生效（含 Flowable 注入的那 5 个子 servlet）；
 *       而 Spring Security 的 SecurityFilterChain 虽然也是过滤器，但一旦写
 *       {@code anyRequest().authenticated()} 就会出事 —— 本项目禁用了 httpBasic/formLogin，
 *       又没有 Spring Security 侧的认证过滤器，Spring Security 根本不知道 Sa-Token 的登录态，
 *       结果是<b>连已登录用户也会一律 401</b>（前端 oa-web/src/service/api/flowable-rest.ts
 *       正是走统一 request 封装带 Authorization 头调这些端点的）。</li>
 *   <li><b>架构一致性</b>：本项目是「Sa-Token 认证 + 自定义注解鉴权」，Spring Security 仅提供
 *       PasswordEncoder，SecurityConfig 本身就是 {@code anyRequest().permitAll()} 的空壳。
 *       用 Sa-Token 做校验才与既有架构一致，也不引入第二套认证体系。</li>
 * </ol>
 *
 * <p><b>兼容性</b>：过滤器只做 {@code StpUtil.checkLogin()}，与主链路同一个 Sa-Token 会话；
 * 前端携带的 {@code Authorization: Bearer <token>} 头可被正常识别
 * （见 {@code common-satoken.yml} 的 token-name/token-prefix/is-read-header）。
 * 因此登录用户行为不变，仅把匿名访问挡在外面。
 *
 * <p><b>如需放行</b>：确有外部系统需要匿名直连某些 Flowable 端点时，请在下方
 * {@link #FLOWABLE_SERVLET_PATHS} 之外单独加一条带 {@code doFilterInternal} 白名单判断的过滤器，
 * 不要把这里的 checkLogin 去掉。
 *
 * @author chenweihua
 */
@Configuration
public class FlowableRestAuthConfig {

    /**
     * Flowable 8 starter-rest 注册的子 servlet 路径。
     * 来源：本文件类注释与 application.yml 顶部关于 flowable 的说明，二者需保持一致。
     */
    private static final String[] FLOWABLE_SERVLET_PATHS = {
            "/process-api",
            "/cmmn-api",
            "/dmn-api",
            "/event-registry-api",
            "/idm-api"
    };

    /**
     * 注册 Flowable REST 登录校验过滤器。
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

    /**
     * 只做登录校验，不做权限码校验 —— Flowable 的操作权限沿用其自身的流程模型，
     * 这里仅补上此前完全缺失的「必须已登录」这一层。
     *
     * <p>20261017-chenweihua-审计加固：原实现直接 {@code StpUtil.checkLogin()} 且只 catch
     * {@link NotLoginException}，有两个会打成 500 而不是 401 的风险：
     * <ol>
     *   <li>Sa-Token 的 {@code getRequest()} 走 {@code RequestContextHolder}，而该 ThreadLocal
     *       默认由 DispatcherServlet 在<b>过滤器之后</b>才填充。若此处上下文尚未就绪，
     *       抛出的是 {@code NotWebContextException}（它继承 {@code SaTokenException}，<b>不是</b>
     *       {@code NotLoginException}），原 catch 接不住 → 直接 500，且登录用户同样失败。</li>
     *   <li>项目内 {@code TenantHelper#isSaTokenContextReady()} 正是为「上下文未就绪」写的防御，
     *       说明该状态在本项目确实会出现。</li>
     * </ol>
     * 因此这里先自行填充 {@code ServletRequestAttributes}（上下文本就绪时是幂等覆盖），
     * 并把兜底放宽到 {@link SaTokenException}，使过滤器在任何上下文状态下都只产出 401、不产出 500。
     */
    static class FlowableRestAuthFilter implements Filter {

        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            HttpServletRequest req = (HttpServletRequest) request;
            HttpServletResponse resp = (HttpServletResponse) response;
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req, resp));
            try {
                StpUtil.checkLogin();
            } catch (SaTokenException e) {
                // 覆盖 NotLoginException（未登录）与 NotWebContextException（上下文未就绪）两类，
                // 二者对本过滤器而言都意味着「不能确认已登录」，一律 401。
                // 只回固定文案，不回显 e.getMessage()：异常信息里可能带 token 片段
                resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                resp.setContentType("application/json;charset=UTF-8");
                resp.getWriter().write("{\"code\":401,\"msg\":\"未登录或登录状态已失效\"}");
                return;
            } finally {
                RequestContextHolder.resetRequestAttributes();
            }
            chain.doFilter(request, response);
        }
    }
}
