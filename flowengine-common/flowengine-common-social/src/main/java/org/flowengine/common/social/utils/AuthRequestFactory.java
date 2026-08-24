package org.flowengine.common.social.utils;

import me.zhyd.oauth.config.AuthConfig;
import me.zhyd.oauth.request.AuthRequest;
import me.zhyd.oauth.request.AuthGithubRequest;
import me.zhyd.oauth.request.AuthGiteeRequest;
import me.zhyd.oauth.request.AuthOschinaRequest;
import me.zhyd.oauth.request.AuthQqRequest;
import me.zhyd.oauth.request.AuthWeiboRequest;
import org.flowengine.common.social.config.properties.SocialLoginConfigProperties;

/**
 * JustAuth 授权请求工厂
 *
 * @author thiszhc
 */
public class AuthRequestFactory {

    /**
     * 获取授权请求
     */
    public static AuthRequest getAuthRequest(String source, SocialLoginConfigProperties config) {
        AuthConfig authConfig = AuthConfig.builder()
            .clientId(config.getClientId())
            .clientSecret(config.getClientSecret())
            .redirectUri(config.getRedirectUri())
            .ignoreCheckRedirectUri(config.isIgnoreCheckRedirectUri())
            .build();

        return switch (source.toLowerCase()) {
            case "github" -> new AuthGithubRequest(authConfig);
            case "gitee" -> new AuthGiteeRequest(authConfig);
            case "oschina" -> new AuthOschinaRequest(authConfig);
            case "qq" -> new AuthQqRequest(authConfig);
            case "weibo" -> new AuthWeiboRequest(authConfig);
            default -> throw new UnsupportedOperationException("不支持的登录来源: " + source);
        };
    }
}
