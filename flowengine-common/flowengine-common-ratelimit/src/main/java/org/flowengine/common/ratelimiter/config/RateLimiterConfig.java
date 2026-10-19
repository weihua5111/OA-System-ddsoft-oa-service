package org.flowengine.common.ratelimiter.config;

import org.flowengine.common.ratelimiter.aspectj.RateLimiterAspect;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConfiguration;

/**
 * @author guangxin
 * @date 2023/1/18
 *
 * <p><b>20261019-限流链路核查：本类自项目初始化起就从未生效过（SEC-21-01）</b><br>
 * 下面的 {@code @ConditionalOnProperty} 没有 {@code matchIfMissing = true}，
 * 而 {@code flowengine.ratelimiter.enabled} 在全仓所有 yml / yaml / properties 中**从未出现过**
 * （{@code git log -S 'ratelimiter' -- '*.yml' '*.yaml' '*.properties'} 只命中初始提交里的那条 autoconfigure 排除行，
 * 而那条排除本身类名写错、同样是空转的）。
 * 条件不成立 ⇒ 整个自动配置被跳过 ⇒ {@link RateLimiterAspect} 这个 Bean 根本没注册。
 *
 * <p>实测佐证（非推断）：运行日志里 {@code GET /auth/code} 有 34 次真实 200 响应，
 * 而本切面每次放行必打的 {@code log.info("限制令牌 => ...")} 在全部日志文件中<b>零命中</b>。
 *
 * <p>受影响的注解共 4 处（全部是死注解）：
 * <ul>
 *   <li>{@code GET /tenant/list} 60s/10000 次/IP</li>
 *   <li>{@code GET /auth/code} 60s/30 次/IP</li>
 *   <li>{@code GET /resource/email/code} 60s/5 次/邮箱</li>
 *   <li>{@code POST /api/login} 60s/20 次/IP</li>
 * </ul>
 *
 * <p><b>为什么本轮没有直接补 {@code matchIfMissing = true}</b>：
 * <ol>
 *   <li>{@code limitType=IP} 的三处取 IP 走 {@code ServletUtils.getClientIP()}，该方法无条件信任 XFF
 *       等客户端可设的头（SEC-21-02 未修）。先打开开关 = 给「登录/验证码已被限流」制造了假象，
 *       攻击者只要每次换一个 {@code X-Forwarded-For} 就能绕过，等于修了 A 弄坏 B。
 *       按账号维度限流（{@code limitType=DEFAULT} + {@code key="#xxx.username"}）不受此影响，可以先做。</li>
 *   <li>{@code POST /api/login} 是 20 次/分钟/IP。仓库里 {@code AuthController#tenantList} 上方留着
 *       一条作者注释，记录了「原阈值 100 次/60 秒在前端 dev HMR 反复触发登录页时被锁」的真实事故。
 *       同一出口 IP 办公的场景下 20 次/分钟同样有把同事一起锁在外面的风险，
 *       这属于生产行为决策，需要运维/业务确认 NAT 出口规模后再定。</li>
 * </ol>
 *
 * <p>另：{@code AdminRateLimiterConfig} 上的同名开关<b>写了</b> {@code matchIfMissing = true}，
 * 两处口径相反，且两处 javadoc 都自称「默认 true」。以本类为准。
 *
 * <p>不要和 resilience4j 那套混淆：全仓 70 处 {@code @RateLimiter} 用的是
 * {@code io.github.resilience4j.ratelimiter.annotation.RateLimiter}，
 * 由 resilience4j 自己的切面拦截，<b>那条链是活的</b>（详见 {@code application.yml} 中对应注释）。
 */
@AutoConfiguration(after = RedisConfiguration.class)
@ConditionalOnProperty(prefix = "flowengine.ratelimiter", name = "enabled", havingValue = "true")
public class RateLimiterConfig {

    /**
     * RuoYi 自研的限流切面。
     *
     * <p><b>20261019：bean 名从 {@code rateLimiterAspect} 改为显式的 {@code flowengineRateLimiterAspect}。</b><br>
     * 原因：resilience4j 侧 {@code AbstractRateLimiterConfigurationOnMissingBean#rateLimiterAspect}
     * 生成的 bean 名**也是** {@code rateLimiterAspect}，而本项目
     * {@code spring.main.allow-bean-definition-overriding: true}
     * ⇒ 同名 bean 定义**不会报错，而是后注册者静默覆盖前者**。
     * 两边都是自动配置（resilience4j 走它 jar 内的 AutoConfiguration.imports），排序回退按类名字母序，
     * {@code io.github.*} 在 {@code org.flowengine.*} 之前 ⇒ 本类的定义会后注册并把 resilience4j 的切面顶掉，
     * 结果是**打开本开关反而让全仓 70 处 resilience4j @RateLimiter 全部失效**。
     * 显式改名后两条链互不干扰，各自注册各自生效。
     *
     * <p>这也解释了 {@code application.yml} 那条排除项的真实动机：作者想避开的就是这个同名冲突，
     * 只是写的类名不对、排除从未生效，此前因为本开关也没开所以冲突一直没被触发。
     * 现在改成靠 bean 名区分，冲突从根上消失。
     */
    @Bean("flowengineRateLimiterAspect")
    public RateLimiterAspect rateLimiterAspect() {
        return new RateLimiterAspect();
    }

}
