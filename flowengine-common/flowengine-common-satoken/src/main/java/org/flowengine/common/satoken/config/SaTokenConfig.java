package org.flowengine.common.satoken.config;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.jwt.StpLogicJwtForMixin;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.factory.YmlPropertySourceFactory;
import org.flowengine.common.satoken.core.dao.PlusSaTokenDao;
import org.flowengine.common.satoken.core.service.SaPermissionImpl;
import org.flowengine.common.satoken.handler.SaTokenExceptionHandler;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.BindResult;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.Environment;

/**
 * sa-token 配置
 *
 * @author 陈伟华
 */
@Slf4j
@AutoConfiguration
@PropertySource(value = "classpath:common-satoken.yml", factory = YmlPropertySourceFactory.class)
public class SaTokenConfig {

    /**
     * 开发默认 JWT 密钥（仅当配置/环境变量都为空时兜底）。
     * <p>
     * 20261017-chenweihua 安全说明（P0-01）：取值优先级是
     * {@code SA_TOKEN_JWT_SECRET_KEY → SA_TOKEN_JWT_SECRET → sa-token.jwt-secret-key → 本兜底值}，
     * 任何一级命中即停，都不会导致启动失败；需要更强的密钥时设对应环境变量覆盖即可
     * （生成方式见部署安全指南 §1.1）。
     * <p>
     * 需知悉：本兜底值随源码库公开分发，拿到代码的人可用它签发任意 loginId 的 JWT
     * 绕过全部鉴权 —— 这是「默认启动可用」的已知代价，是否需要自行覆盖由使用方决定。
     */
    private static final String DEFAULT_JWT_SECRET =
            "flowengine-dev-secret-key-2026-at-least-32-chars-long";

    /**
     * Sa-Token 整合 jwt (混合模式)
     * 20260507-陈伟华-修复：StpLogicJwtForSimple 不存储 extra，改用 StpLogicJwtForMixin
     * - JWT 存储基础验证信息（loginId）
     * - Redis 存储额外数据（extra: userId, userName 等）
     * <p>
     * 20260917-chenweihua：lazy-initialization 下若 SaBeanInject 未及时把 StpLogic 写入 SaManager，
     * 运行时仍是默认 StpLogic，调用 getExtra 会抛 ApiDisabledException。
     * 创建 Bean 时显式 StpUtil.setStpLogic，并禁止本 Bean 延迟初始化，保证 JWT 模式就绪。
     */
    @Bean
    @Lazy(false)
    public StpLogic getStpLogicJwt(Environment environment) {
        // 创建 JWT StpLogic 前先保证密钥非空，避免登录时报「请配置jwt秘钥」
        applyJwtSecretKey(environment);
        StpLogic logic = new StpLogicJwtForMixin();
        StpUtil.setStpLogic(logic);
        return logic;
    }

    /**
     * 20260917-chenweihua：上下文就绪后再写一次密钥。
     * 原因：环境变量 SA_TOKEN_JWT_SECRET(_KEY) 若被设成空串，Spring 解析
     * ${VAR:default} 时会用空串而不是 default；SaBeanInject 也可能在本配置之后
     * 再次覆盖 SaManager，启动末尾再兜底一次最稳。
     */
    @Bean
    @Lazy(false)
    public ApplicationRunner saTokenJwtSecretInitializer(Environment environment) {
        return args -> applyJwtSecretKey(environment);
    }

    /**
     * 把 application.yml / common-satoken.yml 里的 sa-token 配置显式写进 SaManager。
     * <p>
     * 背景：Spring Boot 4 已移除 spring.main.lazy-initialization-exclude-patterns 配置项，
     * 全局懒加载下 sa-token 自带的组件注入器 SaBeanInject 不会被实例化（它不被任何 Bean 引用），
     * SaManager 会一直停留在框架内置默认配置：token 名是 satoken、前缀为空、cookie 鉴权打开。
     * 于是 yml 里写的 token-name/token-prefix/is-read-cookie 等全部失效，表现为前端发
     * Authorization: Bearer 一律 401「未能读取到有效 token」，而 Satoken 头 / cookie 反而能用。
     * <p>
     * 这里不再依赖第三方注入时机，启动末尾自己绑一次；绑定目标是 SaManager 里的现有实例而非新对象，
     * 避免已经持有 config 引用的组件读到旧值。绑定后重新兜底一次 JWT 密钥，保证密钥非空。
     */
    @Bean
    @Lazy(false)
    public ApplicationRunner saTokenConfigInitializer(Environment environment) {
        return args -> {
            Bindable<cn.dev33.satoken.config.SaTokenConfig> target = Bindable.ofInstance(SaManager.getConfig());
            BindResult<cn.dev33.satoken.config.SaTokenConfig> result = Binder.get(environment).bind("sa-token", target);
            applyJwtSecretKey(environment);
            if (result.isBound()) {
                log.info("[Sa-Token] 运行参数已按配置生效: tokenName={}, tokenPrefix={}, isReadCookie={}",
                        SaManager.getConfig().getTokenName(),
                        SaManager.getConfig().getTokenPrefix(),
                        SaManager.getConfig().getIsReadCookie());
            } else {
                log.warn("[Sa-Token] 未能从配置绑定 sa-token.*，运行参数可能仍是框架默认值");
            }
        };
    }

    /**
     * 把 JWT 密钥写入 SaManager。
     * <p>
     * 取值优先级：{@code SA_TOKEN_JWT_SECRET_KEY → SA_TOKEN_JWT_SECRET →
     * sa-token.jwt-secret-key → {@link #DEFAULT_JWT_SECRET}}，取第一个非空值。
     * 三项全空时用兜底值，保证任何环境都能正常启动；想换成自己的密钥，
     * 设置上述任一环境变量即可（见 {@code docs/20261017-生产部署安全指南.md §1.1}）。
     */
    private static void applyJwtSecretKey(Environment environment) {
        String secret = firstNonBlank(
                environment.getProperty("SA_TOKEN_JWT_SECRET_KEY"),
                environment.getProperty("SA_TOKEN_JWT_SECRET"),
                environment.getProperty("sa-token.jwt-secret-key"),
                DEFAULT_JWT_SECRET
        );
        SaManager.getConfig().setJwtSecretKey(secret);
    }

    /**
     * 取第一个非空值；全为空回落开发默认值。
     */
    private static String firstNonBlank(String... values) {
        if (values == null) {
            return DEFAULT_JWT_SECRET;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return DEFAULT_JWT_SECRET;
    }

    /**
     * 权限接口实现(使用bean注入方便用户替换)
     */
    @Bean
    public StpInterface stpInterface() {
        return new SaPermissionImpl();
    }

    /**
     * 自定义dao层存储
     */
    @Bean
    public SaTokenDao saTokenDao() {
        return new PlusSaTokenDao();
    }

    /**
     * 异常处理器
     */
    @Bean
    public SaTokenExceptionHandler saTokenExceptionHandler() {
        return new SaTokenExceptionHandler();
    }

}
