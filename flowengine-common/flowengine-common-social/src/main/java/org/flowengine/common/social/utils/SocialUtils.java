package org.flowengine.common.social.utils;

import me.zhyd.oauth.model.AuthCallback;
import me.zhyd.oauth.model.AuthResponse;
import me.zhyd.oauth.model.AuthUser;
import me.zhyd.oauth.request.AuthRequest;
import org.flowengine.common.social.config.properties.SocialLoginConfigProperties;
import org.flowengine.common.social.config.properties.SocialProperties;

/**
 * 社交工具类
 *
 * @author thiszhc
 */
public class SocialUtils {

    /**
     * 获取授权地址
     */
    public static String getAuthorizeUrl(String state, String source, SocialProperties socialProperties) {
        SocialLoginConfigProperties config = socialProperties.getType().get(source);
        if (config == null) {
            throw new UnsupportedOperationException("不支持的登录来源: " + source);
        }
        AuthRequest authRequest = AuthRequestFactory.getAuthRequest(source, config);
        return authRequest.authorize(state);
    }

    /**
     * 获取AuthRequest
     */
    public static AuthRequest getAuthRequest(String source, SocialProperties socialProperties) {
        SocialLoginConfigProperties config = socialProperties.getType().get(source);
        if (config == null) {
            throw new UnsupportedOperationException("不支持的登录来源: " + source);
        }
        return AuthRequestFactory.getAuthRequest(source, config);
    }

    /**
     * 登录授权
     */
    public static AuthResponse<AuthUser> loginAuth(String source, String code, String state,
                                                   SocialProperties socialProperties) {
        AuthRequest authRequest = getAuthRequest(source, socialProperties);
        AuthCallback callback = new AuthCallback();
        callback.setCode(code);
        callback.setState(state);
        return authRequest.login(callback);
    }
}
