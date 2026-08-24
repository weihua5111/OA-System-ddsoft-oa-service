package org.flowengine.common.result.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * FlowEngine 统一响应结果配置属性
 *
 * @author 陈伟华
 */
@ConfigurationProperties(prefix = "flowengine.result")
public class CommonBeanConfig {

    private boolean wrapEnabled = true;

    public boolean isWrapEnabled() {
        return wrapEnabled;
    }

    public void setWrapEnabled(boolean wrapEnabled) {
        this.wrapEnabled = wrapEnabled;
    }
}
