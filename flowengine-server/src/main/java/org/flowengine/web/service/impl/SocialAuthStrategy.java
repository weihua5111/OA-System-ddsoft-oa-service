package org.flowengine.web.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.zhyd.oauth.model.AuthResponse;
import me.zhyd.oauth.model.AuthUser;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.domain.model.SocialLoginBody;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.exception.user.UserException;
import org.flowengine.common.core.utils.StreamUtils;
import org.flowengine.common.core.utils.ValidatorUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.social.config.properties.SocialProperties;
import org.flowengine.common.social.utils.SocialUtils;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.vo.SysClientVo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.domain.vo.SysSocialVo;
import org.flowengine.system.service.ISysSocialService;
import org.flowengine.web.domain.vo.LoginVo;
import org.flowengine.web.service.IAuthStrategy;
import org.flowengine.web.service.SysLoginService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Social authentication strategy
 *
 * @author thiszhc is 涓変笁
 */
@Slf4j
@Service("social" + IAuthStrategy.BASE_NAME)
@RequiredArgsConstructor
public class SocialAuthStrategy implements IAuthStrategy {

    private final SocialProperties socialProperties;
    private final ISysSocialService sysSocialService;
    private final SysUserMapper userMapper;
    private final SysLoginService loginService;

    /**
     * Login - Social auth login
     *
     * @param body   login info
     * @param client client info
     */
    @Override
    public LoginVo login(String body, SysClientVo client) {
        SocialLoginBody loginBody = JsonUtils.parseObject(body, SocialLoginBody.class);
        ValidatorUtils.validate(loginBody);
        AuthResponse<AuthUser> response = SocialUtils.loginAuth(
                loginBody.getSource(), loginBody.getSocialCode(),
                loginBody.getSocialState(), socialProperties);
        if (!response.ok()) {
            throw new ServiceException(response.getMsg());
        }
        AuthUser authUserData = response.getData();

        List<SysSocialVo> list = sysSocialService.selectByAuthId(authUserData.getSource() + authUserData.getUuid());
        if (CollUtil.isEmpty(list)) {
            throw new ServiceException("Please bind your social account first before logging in");
        }
        SysSocialVo social;
        if (TenantHelper.isEnable()) {
            Optional<SysSocialVo> opt = StreamUtils.findAny(list, x -> x.getTenantId().equals(loginBody.getTenantId()));
            if (opt.isEmpty()) {
                throw new ServiceException("You do not have permission to login to this tenant");
            }
            social = opt.get();
        } else {
            social = list.get(0);
        }
        LoginUser loginUser = TenantHelper.dynamic(social.getTenantId(), () -> {
            SysUserVo user = loadUser(social.getUserId());
            return loginService.buildLoginUser(user);
        });
        loginUser.setClientKey(client.getClientKey());
        // clientid 走 clientId：前端 clientid 头与查询参数送的是 32 位 hex，
        // 写进 token extra 后要参与 PlusWebSocketInterceptor 的一致性校验
        loginUser.setClientId(client.getClientId());
        loginUser.setDeviceType(client.getDeviceType());
        SaLoginParameter model = new SaLoginParameter();
        model.setDeviceType(client.getDeviceType());
        model.setTimeout(client.getTimeout());
        model.setActiveTimeout(client.getActiveTimeout());
        model.setExtra(LoginHelper.TENANT_KEY, social.getTenantId());
        model.setExtra(LoginHelper.CLIENT_KEY, client.getClientId());
        // 20261002-chenweihua：补齐 userId/username/dept extra（须在 StpUtil.login 前设置），
        // 与 LoginHelper.login() 口径一致，否则会话重建取不到 userId 导致权限为空
        model.setExtra(LoginHelper.USER_KEY, loginUser.getUserId());
        model.setExtra(LoginHelper.USER_NAME_KEY, loginUser.getUsername());
        model.setExtra(LoginHelper.DEPT_KEY, loginUser.getDeptId());
        model.setExtra(LoginHelper.DEPT_NAME_KEY, loginUser.getDeptName());
        StpUtil.login(loginUser.getLoginId(), model);
        // 20261002-chenweihua：会话写入统一走 LoginHelper.cacheLoginUser，TTL 对齐 token
        LoginHelper.cacheLoginUser(loginUser);

        LoginVo loginVo = new LoginVo();
        loginVo.setAccessToken(StpUtil.getTokenValue());
        loginVo.setExpireIn(StpUtil.getTokenTimeout());
        loginVo.setClientId(client.getClientId());
        loginVo.setTenantId(loginUser.getTenantId());
        return loginVo;
    }

    private SysUserVo loadUser(Long userId) {
        SysUserVo user = userMapper.selectVoById(userId);
        // 20261018-安全加固（SEC-01-01，账户枚举）：与 PasswordAuthStrategy 同口径处理。
        // 第三方登录的 userId 来自外部授权源，账号不存在与已停用同样合并为统一文案。
        if (ObjectUtil.isNull(user)) {
            log.info("Login user: {} not found", "");
            throw new UserException("user.password.not.match", "");
        } else if (SystemConstants.DISABLE.equals(user.getStatus())) {
            log.info("Login user: {} is disabled", "");
            throw new UserException("user.password.not.match", "");
        }
        return user;
    }

}
