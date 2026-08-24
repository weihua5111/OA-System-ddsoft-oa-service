package org.flowengine.common.satoken.config;

import cn.dev33.satoken.listener.SaTokenListener;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.service.UserActionListener;
import org.springframework.boot.autoconfigure.AutoConfiguration;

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
    @org.springframework.context.annotation.Bean
    public SaTokenListener saTokenListener() {
        return new UserActionListener();
    }
}
