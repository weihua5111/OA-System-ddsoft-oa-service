package org.flowengine.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.slf4j.MDC;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 租户写操作守卫（F-04 的 fail-closed 落地）。
 *
 * <p><b>要解决什么</b>：{@code PlusTenantLineHandler#getTenantId()} 在拿不到租户上下文时
 * 会回落到 {@code tenant.default-tenant-id}（默认 {@code 000000}）。这条兜底是为了让
 * 「异步线程、定时任务、开放接口」的写入不至于因为 {@code tenant_code = NULL} 而查不出来，
 * 但它同时意味着：一次本该被拒绝的写操作，会静默地写进默认租户。
 * 多租户部署下，这类数据既不属于发起方、又会污染主租户的数据视图，且没有任何报错。
 *
 * <p><b>为什么不在 {@code getTenantId()} 里直接抛异常</b>：那个方法拿不到「当前语句是读还是写」
 * 的信息（MyBatis-Plus 的 {@code TenantLineHandler} 只暴露表名），一旦无差别抛异常，
 * 定时任务与启动期初始化会全部失败。所以判定放在 HTTP 入口这一层：
 * 只有「带写方法的 HTTP 请求」才需要租户上下文，异步链路天然不受影响。
 *
 * <p><b>为什么不直接默认 enforce</b>：本项目大量历史数据与部分内部调用（服务端代调、
 * 集成回调）可能没有携带租户维度，一刀切会直接打断线上写入。故提供三档：
 * <ul>
 *   <li>{@code off}：完全关闭；</li>
 *   <li>{@code log}（默认）：只打 WARN，把「哪些写请求没有租户上下文」暴露出来，
 *       用于上线前摸底；</li>
 *   <li>{@code enforce}：直接返回 403，不再落库。</li>
 * </ul>
 * 与 {@code flowengine.auth.enforce-clientid} 采用同一套「默认观察 + 启动期提示」的推进方式。
 *
 * <p><b>推进步骤</b>：
 * <ol>
 *   <li>部署 {@code log} 模式，观察 1~2 天 {@code [TenantWriteGuard]} 日志；</li>
 *   <li>把日志里出现的、确认合法的调用方补上租户上下文（或加入 {@code exclude-paths}）；</li>
 *   <li>置 {@code enforce}，并把该项写进生产配置基线。</li>
 * </ol>
 *
 * <p><b>为什么「未登录」要放行而不是在这里拒止</b>：本类是 Servlet Filter，而
 * {@code StpUtil.checkLogin()} 挂在 {@code SaInterceptor}（HandlerInterceptor）上，
 * Spring MVC 的拦截器永远晚于全部过滤器执行。令牌缺失/过期时租户上下文必然为空，
 * 若不加区分就直接 403，本类会抢在登录校验前面把「该出 401」的请求判成越权，
 * 前端「401 → 静默换发 → 原样重试」的自愈链路被打断，线上表现为每次进页面固定弹
 * 「无权限访问（403）：当前请求缺少租户上下文」。因此本守卫只对「确实已登录却拿不到租户」
 * 的写请求拒止，越权语义照旧 fail-closed，认证语义交回认证层。
 *
 */
@Slf4j
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class TenantWriteGuardFilter extends OncePerRequestFilter {

    /** 视为「写操作」的 HTTP 方法。GET/HEAD/OPTIONS 不在此列。 */
    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "DELETE", "PATCH");

    /** 免检路径：登录/注册/单点/回调/静态资源等「本就没有租户」的入口。 */
    private static final String DEFAULT_EXCLUDE_PATHS =
            "/auth/**,/sso/**,/login,/register,/logout,/actuator/**,/files/**,/guest/**,/profile/**,/error";

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Value("${tenant.write-guard.mode:log}")
    private String mode;

    @Value("${tenant.write-guard.exclude-paths:" + DEFAULT_EXCLUDE_PATHS + "}")
    private String excludePathsRaw;

    @jakarta.annotation.PostConstruct
    public void warnIfNotEnforced() {
        if (!"enforce".equalsIgnoreCase(mode)) {
            log.warn("[TenantWriteGuard] tenant.write-guard.mode={}：无租户上下文的写操作尚未 fail-closed，"
                    + "当前只记录日志（F-04 纵深防御项）。摸底完成后请置 enforce。", mode);
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String tenantId = null;
        try {
            tenantId = TenantHelper.getTenantId();
        } catch (Exception | LinkageError ignore) {
            // 无租户上下文时保持为空，由守卫逻辑判定
        }
        if (StringUtils.isNotBlank(tenantId)) {
            MDC.put("tenantId", tenantId);
        }
        try {
            if (!"off".equalsIgnoreCase(mode) && shouldGuard(request)) {
                String reason = "[TenantWriteGuard] 写操作缺少租户上下文，已拒绝落库: {} {}";
                if ("enforce".equalsIgnoreCase(mode)) {
                    log.warn(reason, request.getMethod(), request.getRequestURI());
                    writeForbidden(response);
                    return;
                }
                log.warn(reason + "（当前为 log 模式，仅告警）", request.getMethod(), request.getRequestURI());
            }
            chain.doFilter(request, response);
        } finally {
            MDC.remove("tenantId");
        }
    }

    /**
     * 是否需要守卫：租户功能开启 + 写方法 + 不在免检清单 + 已登录却拿不到租户上下文。
     * 未登录的写请求不在此拒止，由登录校验统一出 401，避免抢答打断前端的静默续期重试。
     */
    private boolean shouldGuard(HttpServletRequest request) {
        if (!WRITE_METHODS.contains(request.getMethod())) {
            return false;
        }
        if (isExcluded(request.getRequestURI())) {
            return false;
        }
        try {
            if (!TenantHelper.isEnable()) {
                return false;
            }
            // 有租户上下文 → 正常放行（常规写请求只付这一次取值成本，不做额外的登录态探测）
            if (StringUtils.isNotBlank(TenantHelper.getTenantId())) {
                return false;
            }
            /*
             * 租户为空时先分清真缺失与假缺失。本类是 Servlet Filter，而登录校验
             * StpUtil.checkLogin() 挂在 SaInterceptor（HandlerInterceptor）上，Spring MVC 的
             * 拦截器永远晚于全部过滤器执行。若不区分就直接 403，「access token 已过期」这种
             * 请求也会被本类抢答成越权，前端「401 → 静默换发 → 原样重试」的自愈链路被打断，
             * 现网表现为每次进页面固定弹一条「无权限访问（403）：当前请求缺少租户上下文」。
             * 故：无登录态一律放行，交给登录层出标准 401（续期后重试自然带上租户）；
             * 只有「确实已登录却拿不到租户」才是本守卫要拦的越权写入，继续 fail-closed。
             */
            if (!LoginHelper.isLogin()) {
                log.debug("[TenantWriteGuard] 无登录态，交由登录校验返回 401，不由本守卫拒止: {} {}",
                        request.getMethod(), request.getRequestURI());
                return false;
            }
            return true;
        } catch (Exception | LinkageError e) {
            // 取不到上下文（Sa-Token 尚未初始化、非 Web 上下文等）时不阻断业务，
            // 这类情况由 TenantLineHandler 的兜底逻辑兜住，并由本类日志暴露。
            log.debug("[TenantWriteGuard] 读取租户上下文失败，跳过守卫: {}", e.getMessage());
            return false;
        }
    }

    private boolean isExcluded(String uri) {
        if (StringUtils.isBlank(uri)) {
            return false;
        }
        List<String> patterns = Arrays.stream(excludePathsRaw.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList();
        for (String pattern : patterns) {
            if (pathMatcher.match(pattern, uri)) {
                return true;
            }
        }
        return false;
    }

    private void writeForbidden(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":403,\"msg\":\"当前请求缺少租户上下文，写操作已被拒绝\"}");
    }
}

