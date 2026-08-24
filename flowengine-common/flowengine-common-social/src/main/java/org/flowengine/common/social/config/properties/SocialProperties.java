package org.flowengine.common.social.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * Social 配置属性
 *
 * @author thiszhc
 */
@ConfigurationProperties(prefix = "justauth")
public class SocialProperties {

    private Map<String, SocialLoginConfigProperties> type;

    public Map<String, SocialLoginConfigProperties> getType() {
        return type;
    }

    public void setType(Map<String, SocialLoginConfigProperties> type) {
        this.type = type;
    }
}
