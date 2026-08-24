package org.flowengine.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;

/**
 * FlowEngine Admin Web 配置类
 *
 * <p>提供后台管理相关的配置，如跨域配置、安全配置等。
 * <p>
 * 配置开关：flowengine.admin.config.enabled（默认true）
 *
 * @author 陈伟华 Team
 */
@AutoConfiguration
public class AdminConfig {

    /**
     * 获取允许的跨域来源
     *
     * @return 允许的跨域来源列表
     */
    public String[] getAllowedOrigins() {
        return new String[]{"http://localhost:3000", "http://localhost:8080"};
    }

    /**
     * 获取允许的请求方法
     *
     * @return 允许的请求方法列表
     */
    public String[] getAllowedMethods() {
        return new String[]{"GET", "POST", "PUT", "DELETE", "OPTIONS"};
    }

    /**
     * 获取允许的请求头
     *
     * @return 允许的请求头列表
     */
    public String[] getAllowedHeaders() {
        return new String[]{"*"};
    }

    /**
     * 是否允许携带凭证
     *
     * @return 是否允许
     */
    public boolean isAllowCredentials() {
        return true;
    }

    /**
     * 跨域预检请求缓存时间（秒）
     *
     * @return 缓存时间
     */
    public long getMaxAge() {
        return 3600L;
    }
}
