package org.flowengine.common.satoken.whitelist;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 自定义登录入口的动态免登录白名单 SPI（20261013-chenweihua）
 *
 * <p>【解决什么问题】</p>
 * 管理员在 /svc/login-settings 把登录风格设为「全自定义」并填写一个站内路由后，
 * 未登录用户会被前端路由守卫直接送到该路由。若这个页面自身依赖需要登录的后端接口
 * （典型场景：把 Studio 预览页当登录页用，预览数据走
 * {@code GET /studio/project/{id}/preview-bundle}），接口返回 401，页面白屏 ——
 * 「送到了也打不开」，自定义登录页形同虚设。
 *
 * <p>【协作方式】</p>
 * Sa-Token 拦截器（{@code common-security} 的 {@code SecurityConfig}）在**未登录时**
 * 先询问本接口，命中则放行该请求，否则照常走登录校验。具体「哪些路径可以放行」
 * 只有特性模块知道（Studio 才知道预览页要拉哪些接口），因此做成 SPI：
 * common 只定义契约，实现由按需引入的模块提供；没有任何实现时行为与原来完全一致。
 *
 * <p>【实现方契约】</p>
 * <ol>
 *   <li>只放行只读（GET）请求。写接口一旦免登录，等于把系统数据开放给匿名用户；</li>
 *   <li>未配置自定义登录入口（或配置的不是本模块能认出的页面）时必须返回 false，
 *       绝不能「图省事」按前缀整片放行；</li>
 *   <li>必须容忍「登录设置读不到」（数据库抖动 / 配置损坏）——返回 false，
 *       让用户落到内置登录页，而不是把异常抛进拦截器把整个站拦死；</li>
 *   <li>放行范围应收敛到「配置指到的那个页面」：项目级接口按 ID 精确匹配，
 *       页面级接口（如按 pageId 查事件）必须校验该页属于被配置的项目。</li>
 * </ol>
 *
 * @author chenweihua
 */
public interface LoginEntryWhitelist {

    /**
     * 判断请求是否因「自定义登录入口」而免登录放行。
     * 仅在请求未携带有效登录态时被调用（已登录请求根本不会走到这里）。
     *
     * @param request 当前请求，实现方自行读取 method / uri 判定
     * @return true = 放行（跳过登录校验）；false = 交回默认登录校验
     */
    boolean allows(HttpServletRequest request);
}
