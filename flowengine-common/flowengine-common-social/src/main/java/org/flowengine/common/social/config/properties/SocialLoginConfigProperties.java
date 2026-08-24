package org.flowengine.common.social.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 社交登录配置属性
 *
 * @author thiszhc
 */
@ConfigurationProperties(prefix = "justauth.type")
public class SocialLoginConfigProperties {

    private String clientId;
    private String clientSecret;
    private String redirectUri;
    private String proxy;
    private List<String> scope;
    private boolean ignoreCheckRedirectUri = false;

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public void setClientSecret(String clientSecret) {
        this.clientSecret = clientSecret;
    }

    public String getRedirectUri() {
        return redirectUri;
    }

    public void setRedirectUri(String redirectUri) {
        this.redirectUri = redirectUri;
    }

    public String getProxy() {
        return proxy;
    }

    public void setProxy(String proxy) {
        this.proxy = proxy;
    }

    public List<String> getScope() {
        return scope;
    }

    public void setScope(List<String> scope) {
        this.scope = scope;
    }

    public boolean isIgnoreCheckRedirectUri() {
        return ignoreCheckRedirectUri;
    }

    public void setIgnoreCheckRedirectUri(boolean ignoreCheckRedirectUri) {
        this.ignoreCheckRedirectUri = ignoreCheckRedirectUri;
    }
}
