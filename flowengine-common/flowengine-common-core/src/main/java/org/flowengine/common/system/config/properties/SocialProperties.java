package org.flowengine.common.system.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Social 登录配置属性（存根实现）
 *
 * <p>此类为 FlowEngine 系统的 Social 配置属性桩实现，仅用于编译兼容性。
 * 实际的 Social 配置由 ruoyi-common-social 模块提供，本类不注册为 Spring Bean。
 *
 * @author thiszhc
 */
@Data
@ConfigurationProperties(prefix = "justauth")
public class SocialProperties {

    /**
     * 授权类型
     */
    private Map<String, SocialLoginConfigProperties> type;

    /**
     * 社交登录配置
     */
    @Data
    public static class SocialLoginConfigProperties {
        /**
         * 客户端ID
         */
        private String clientId;

        /**
         * 客户端密钥
         */
        private String clientSecret;

        /**
         * 回调地址
         */
        private String redirectUri;

        /**
         * 代理地址
         */
        private String proxy;

        /**
         * 是否启用
         */
        private Boolean enabled = true;
    }
}
