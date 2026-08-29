package org.flowengine.common.satoken.config;

import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.jwt.StpLogicJwtForMixin;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import org.flowengine.common.core.factory.YmlPropertySourceFactory;
import org.flowengine.common.satoken.core.dao.PlusSaTokenDao;
import org.flowengine.common.satoken.core.service.SaPermissionImpl;
import org.flowengine.common.satoken.handler.SaTokenExceptionHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.PropertySource;

/**
 * sa-token 配置
 *
 * @author 陈伟华
 */
@AutoConfiguration
@PropertySource(value = "classpath:common-satoken.yml", factory = YmlPropertySourceFactory.class)
public class SaTokenConfig {

    /**
     * Sa-Token 整合 jwt (混合模式)
     * 20260507-陈伟华-修复：StpLogicJwtForSimple 不存储 extra，改用 StpLogicJwtForMixin
     * - JWT 存储基础验证信息（loginId）
     * - Redis 存储额外数据（extra: userId, userName 等）
     */
    @Bean
    public StpLogic getStpLogicJwt() {
        return new StpLogicJwtForMixin();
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
