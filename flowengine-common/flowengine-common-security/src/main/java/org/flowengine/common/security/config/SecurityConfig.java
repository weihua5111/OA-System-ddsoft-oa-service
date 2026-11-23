package org.flowengine.common.security.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.filter.SaServletFilter;
import cn.dev33.satoken.httpauth.basic.SaHttpBasicUtil;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import cn.dev33.satoken.util.SaTokenConsts;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.HttpStatus;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.service.UserPresenceService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.satoken.whitelist.LoginEntryWhitelist;
import org.flowengine.common.security.config.properties.SecurityProperties;
import org.flowengine.common.security.handler.AllUrlHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 权限安全配置
 *
 * @author 陈伟华
 */

@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(SecurityProperties.class)
@RequiredArgsConstructor
@ConditionalOnClass(WebMvcConfigurer.class)
public class SecurityConfig implements WebMvcConfigurer {

    private final SecurityProperties securityProperties;
    /** 20261022-用户级统一空闲时钟：鉴权通过后校验并续签（见 UserPresenceService） */
    private final UserPresenceService userPresenceService;
    @Value("${sse.path:/sse}")
    private String ssePath;

    /**
     * 是否强制校验「请求携带的 clientid 与 token 内的是否一致」。
     *
     * <p>2026-10-05-chenweihua 新增开关。这条校验此前因 try 块范围写错而被自己的
     * catch 吞掉，从未真正生效；修正异常边界后它会开始拒绝「带了合法 token 但没带
     * clientid」的请求，属于收紧动作。为避免一次性打断现有部署（服务端代调、
     * 第三方按旧协议只带 Authorization 等场景），默认关闭，由部署方显式开启。</p>
     *
     * <p>注意：WebSocket 握手走 {@code PlusWebSocketInterceptor}，那里的校验不受本开关影响。</p>
     */
    @Value("${flowengine.auth.enforce-clientid:false}")
    private boolean enforceClientId;

    /**
     * 20261013-chenweihua：自定义登录入口的动态免登录白名单（可选 Bean）。
     *
     * <p>由按需引入的特性模块提供（如 Studio 把预览页配成登录页时，放行预览页要拉的
     * 只读接口）。common 层不假设任何实现存在：没有实现时字段为 null，
     * 拦截器行为与加上本开关前完全一致。刻意用字段注入而非构造器：本类是
     * {@code @AutoConfiguration}，可选依赖进构造器会强迫所有部署方都带上实现模块。</p>
     */
    @Autowired(required = false)
    private LoginEntryWhitelist loginEntryWhitelist;

    /**
     * R3-002：开关默认关闭时在启动期打一条 WARN，让部署方知道 clientid 绑定校验未启用。
     * 不把默认值改成 true：未带 clientid 的存量服务端代调/旧协议调用方会全部 403，
     * 需前端/网关同步改造后由部署方显式置 {@code flowengine.auth.enforce-clientid=true}。
     */
    @jakarta.annotation.PostConstruct
    public void warnEnforceClientIdDisabled() {
        if (!enforceClientId) {
            log.warn("[SecurityConfig] flowengine.auth.enforce-clientid=false：请求 clientid 与 token 内 clientid 的一致性校验未启用（纵深防御项）；"
                + "存量未携带 clientid 的调用方完成改造后，显式置 true 启用该校验。");
        }
    }

    /**
     * 注册sa-token的拦截器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 注册路由拦截器，自定义验证规则
        registry.addInterceptor(new SaInterceptor(handler -> {
                AllUrlHandler allUrlHandler = SpringUtils.getBean(AllUrlHandler.class);
                // 登录验证 -- 排除多个路径
                SaRouter
                    // 获取所有的
                    .match(allUrlHandler.getUrls())
                    // 对未排除的路径进行检查
                    .check(() -> {
                        HttpServletRequest request = ServletUtils.getRequest();
                        HttpServletResponse response = ServletUtils.getResponse();
                        response.setContentType(SaTokenConsts.CONTENT_TYPE_APPLICATION_JSON);
                        // 20261013-chenweihua：未登录时先问「自定义登录入口」动态白名单。
                        // 管理员把登录风格配成「全自定义」并指向某个站内页面（典型：Studio 预览页）
                        // 时，该页面要拉的只读接口对匿名用户必须可达，否则用户被送到一个 401 白屏页。
                        // 已登录请求不走这一问（isLogin 为真直接跳过），行为与原来完全一致。
                        if (!StpUtil.isLogin() && loginEntryWhitelist != null && loginEntryWhitelist.allows(request)) {
                            return;
                        }
                        // 检查是否登录 是否有token
                        StpUtil.checkLogin();

                        // 检查 header 与 param 里的 clientid 与 token 里的是否一致。
                        // 2026-10-05-chenweihua 修正两处：
                        // 1) 原来 try 块把「比较并抛异常」也包了进去，catch(Exception) 会把
                        //    刚抛出的 NotLoginException 一并吞掉（它是 RuntimeException），
                        //    这条校验因此从未真正生效，属于假防线；现在 try 只包 extra 读取。
                        // 2) 不再把 token 传给 NotLoginException：它会被拼进 message，
                        //    而 message 会进日志与错误响应，等于泄露完整 access token。
                        // 校验本身受 enforceClientId 开关控制（默认关闭），
                        // 避免修正后立刻打断尚未携带 clientid 的存量调用方。
                        if (enforceClientId) {
                            String headerCid = request.getHeader(LoginHelper.CLIENT_KEY);
                            String paramCid = ServletUtils.getParameter(LoginHelper.CLIENT_KEY);
                            String clientId;
                            try {
                                Object clientIdExtra = StpUtil.getExtra(LoginHelper.CLIENT_KEY);
                                clientId = clientIdExtra == null ? null : clientIdExtra.toString();
                            } catch (Exception e) {
                                // extra 功能不可用时跳过客户端ID验证，避免影响正常请求
                                log.trace("[SecurityConfig] 获取token extra失败，跳过客户端ID验证: {}", e.getMessage());
                                clientId = null;
                            }
                            if (clientId != null && !StringUtils.equalsAny(clientId, headerCid, paramCid)) {
                                // token 无效
                                throw NotLoginException.newInstance(StpUtil.getLoginType(),
                                    "-100", "客户端ID与Token不匹配",
                                    null);
                            }
                        }

                        // 20261022-chenweihua-用户级统一空闲时钟：框架的 active-timeout 按 token
                        // 各算各的，桌面/webview/浏览器各持一张 token，任一端的活跃操作不能续签
                        // 另一端的空闲窗口，用户「一直在用却被判过期」。这里在鉴权通过后改由后台
                        // 统一计算：同一账号所有设备共享一条活跃时间线，窗口由
                        // flowengine.auth.idle-timeout 配置（默认 30 天；sa-token.active-timeout
                        // 默认 -1 关闭框架侧计时）。异常按 NotLoginException 抛，与既有 401 →
                        // 静默续期链路自然衔接。
                        userPresenceService.checkAndRenew();

                    });
            })).addPathPatterns("/**")
            // 排除不需要拦截的路径
            .excludePathPatterns(securityProperties.getExcludes())
            .excludePathPatterns(ssePath)
            // 20261121-chenweihua：显式置 0，让登录校验先于设备准入（order=1）执行，
            // 未登录请求得到 401 而不是设备验签 403，前端静默续期链路才不会被打断。
            .order(0);
    }

    /**
     * 对 actuator 健康检查接口 做账号密码鉴权
     */
    @Bean
    public SaServletFilter getSaServletFilter() {
        String username = SpringUtils.getProperty("spring.boot.admin.client.username");
        String password = SpringUtils.getProperty("spring.boot.admin.client.password");
        return new SaServletFilter()
            .addInclude("/actuator", "/actuator/**")
            .setAuth(obj -> {
                SaHttpBasicUtil.check(username + ":" + password);
            })
            .setError(e -> {
                HttpServletResponse response = ServletUtils.getResponse();
                response.setContentType(SaTokenConsts.CONTENT_TYPE_APPLICATION_JSON);
                return SaResult.error(e.getMessage()).setCode(HttpStatus.UNAUTHORIZED);
            });
    }

}