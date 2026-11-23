package org.flowengine.common.satoken.config;

import cn.dev33.satoken.listener.SaTokenListener;
import cn.dev33.satoken.strategy.SaStrategy;
import cn.dev33.satoken.util.SaFoxUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.service.UserActionListener;
import org.springframework.boot.LazyInitializationExcludeFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;
import org.springframework.util.PatternMatchUtils;

import java.util.Arrays;

/**
 * Sa-Token 配置
 * <p>
 * 注册 Sa-Token 监听器，记录在线用户信息
 *
 * @author 陈伟华
 */
@Slf4j
@AutoConfiguration
public class FlowEngineSaTokenConfig {

    /**
     * Sa-Token 监听器 Bean（20260610-陈伟华-新增：注册监听器使 is-listener 配置生效）
     * <p>
     * 20261123-chenweihua：必须 @Lazy(false)（application.yml 全局开启 lazy-initialization）。
     * 更关键的是：超管通配符覆写必须放在本方法体内执行，绝不能依赖 @PostConstruct——
     * 下方 saTokenLazyInitExcludeFilter 是 LazyInitializationExcludeFilter，Spring Boot 的
     * LazyInitializationBeanFactoryPostProcessor 在 BeanFactoryPostProcessor 阶段就会提前
     * 实例化它，连带本配置类在「BeanPostProcessor 注册之前」就被创建（jmap 直方图证实：
     * 配置类与监听器 Bean 均有实例，但 @PostConstruct 的日志从未输出）。此时
     * CommonAnnotationBeanPostProcessor 尚未注册，@PostConstruct 永远不会被回调，
     * 这就是此前类级/Bean 级 @Lazy(false) 两版修复都不生效的真正根因。
     * 而本 @Bean 方法因 @Lazy(false) 在 preInstantiateSingletons 阶段必然被执行
     * （jmap 证实 UserActionListener 实例已创建），把覆写放这里保证启动期一定生效。
     */
    @Bean
    @Lazy(false)
    public SaTokenListener saTokenListener() {
        // 超管 "*:*:*" 通配符兼容覆写（详见方法注释），先于任何鉴权请求完成
        initSuperAdminWildcardCompat();
        log.info("FlowEngine Sa-Token 监听器已注册，在线用户功能已启用");
        return new UserActionListener();
    }

    /**
     * 20261123-超管权限通配符兼容。
     * <p>
     * sa-token 默认 hasElement 对 "*:*:*" 做逐字符通配匹配：模式里的两个字面冒号必须在
     * 目标权限码中一一对应出现，因此只能匹配 system:user:list 这类三段码，永远匹配不上
     * carousel:manage、info:read 这类两段码——超管（权限集合仅 "*:*:*"）访问这些接口
     * 会被误判 403（轮播保存失败即此因）。约定上 "*:*:*" 语义就是「全部权限」，
     * 这里将其视为全量放行；其余模式仍走框架默认匹配，非超管行为完全不变。
     * 匹配发生在每次鉴权时（不依赖登录态缓存），重启后端后已有会话立即生效，无需重新登录。
     * <p>
     * 由 saTokenListener() 方法体直接调用（不能用 @PostConstruct，原因见该方法注释）。
     */
    private void initSuperAdminWildcardCompat() {
        SaStrategy.instance.hasElement = (list, element) -> {
            if (list == null || list.isEmpty()) {
                return false;
            }
            // 1. 精确匹配（框架默认行为）
            if (list.contains(element)) {
                return true;
            }
            // 2. 超管「全部权限」通配符（口径同 SysPermissionServiceImpl 给超管写入的 "*:*:*"）：
            //    不受冒号段数限制，全量放行
            if (list.contains("*:*:*")) {
                return true;
            }
            // 3. 其余通配模式（如 system:user:*）保持框架默认逐字符匹配
            for (String patt : list) {
                if (SaFoxUtil.vagueMatch(patt, element)) {
                    return true;
                }
            }
            return false;
        };
        log.info("FlowEngine 超管权限通配符兼容已启用（*:*:* 全量放行）");
    }

    /**
     * 复刻被 Spring Boot 4 移除的懒加载排除规则。
     * <p>
     * spring.main.lazy-initialization-exclude-patterns 在 Boot 4 已不存在（配置元数据里只剩
     * spring.main.lazy-initialization），原先靠它排除懒加载的组件会全部退化为延迟加载。
     * sa-token 的注入器 SaBeanInject 不被任何 Bean 引用，一旦延迟就永远不会被创建，
     * SaManager 因此拿不到容器里的 SaTokenConfig、SaTokenDao、StpInterface 与监听器，
     * 运行期退化为框架内置默认值（实测 token 名仍是 satoken、cookie 鉴权被重新打开，
     * 于是前端 Authorization: Bearer 全部 401）。这里改用 Boot 4 保留的编程式 API 等价实现。
     */
    @Bean
    public LazyInitializationExcludeFilter saTokenLazyInitExcludeFilter() {
        String[] patterns = {
                "*saBeanInject", "*SaBeanInject",
                "*saBeanRegister", "*SaBeanRegister",
                "*SaTokenConfig", "*getStpLogicJwt"
        };
        return (beanName, beanDefinition, beanType) ->
                Arrays.stream(patterns).anyMatch(pattern -> PatternMatchUtils.simpleMatch(pattern, beanName));
    }
}
