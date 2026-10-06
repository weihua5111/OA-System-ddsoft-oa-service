package org.flowengine.common.satoken.config;

import cn.dev33.satoken.listener.SaTokenListener;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.service.UserActionListener;
import org.springframework.boot.LazyInitializationExcludeFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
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
     * Sa-Token 监听器
     * 20260610-陈伟华-新增：注册监听器使 is-listener 配置生效
     */
    @jakarta.annotation.PostConstruct
    public void initSaTokenListener() {
        log.info("FlowEngine Sa-Token 监听器已注册，在线用户功能已启用");
    }

    /**
     * Sa-Token 监听器 Bean
     */
    @Bean
    public SaTokenListener saTokenListener() {
        return new UserActionListener();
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
