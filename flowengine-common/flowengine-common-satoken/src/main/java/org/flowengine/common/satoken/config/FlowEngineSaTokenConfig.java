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
// 20261123-chenweihua：application.yml 全局开启 spring.main.lazy-initialization，本类此前没有任何
// 启动期被引用的 Bean，整个配置类被延迟实例化（实测从未创建），下方 @PostConstruct 的权限匹配
// 覆写因此从未执行（轮播保存 403 修复不生效的根因）。@Lazy(false) 显式声明非懒加载，
// 与 SaTokenConfig 的 @Lazy(false) Bean 同口径，保证启动即写入覆写。
@Lazy(false)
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
     * 20261123-超管权限通配符兼容。
     * <p>
     * sa-token 默认 hasElement 对 "*:*:*" 做逐字符通配匹配：模式里的两个字面冒号必须在
     * 目标权限码中一一对应出现，因此只能匹配 system:user:list 这类三段码，永远匹配不上
     * carousel:manage、info:read 这类两段码——超管（权限集合仅 "*:*:*"）访问这些接口
     * 会被误判 403（轮播保存失败即此因）。约定上 "*:*:*" 语义就是「全部权限」，
     * 这里将其视为全量放行；其余模式仍走框架默认匹配，非超管行为完全不变。
     * 匹配发生在每次鉴权时（不依赖登录态缓存），重启后端后已有会话立即生效，无需重新登录。
     */
    @jakarta.annotation.PostConstruct
    public void initSuperAdminWildcardCompat() {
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
