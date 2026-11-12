package org.flowengine.web.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.Constants;
import org.flowengine.common.core.constant.GlobalConstants;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.domain.model.SmsLoginBody;
import org.flowengine.common.core.enums.LoginType;
import org.flowengine.common.core.exception.user.CaptchaExpireException;
import org.flowengine.common.core.exception.user.UserException;
import org.flowengine.common.core.utils.MessageUtils;
import org.flowengine.common.core.utils.MapstructUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.core.utils.ValidatorUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.domain.vo.SysClientVo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.web.domain.vo.LoginVo;
import org.flowengine.web.service.IAuthStrategy;
import org.flowengine.web.service.SysLoginService;
import org.springframework.stereotype.Service;

/**
 * SMS authentication strategy
 *
 * @author Michelle.Chung
 */
@Slf4j
@Service("sms" + IAuthStrategy.BASE_NAME)
@RequiredArgsConstructor
public class SmsAuthStrategy implements IAuthStrategy {

    private final SysLoginService loginService;
    private final SysUserMapper userMapper;

    @Override
    public LoginVo login(String body, SysClientVo client) {
        SmsLoginBody loginBody = JsonUtils.parseObject(body, SmsLoginBody.class);
        ValidatorUtils.validate(loginBody);
        String tenantId = loginBody.getTenantId();
        String phonenumber = loginBody.getPhonenumber();
        String smsCode = loginBody.getSmsCode();
        LoginUser loginUser = TenantHelper.dynamic(tenantId, () -> {
            SysUserVo user = loadUserByPhonenumber(phonenumber);
            loginService.checkLogin(LoginType.SMS, tenantId, user.getUserName(), () -> !validateSmsCode(tenantId, phonenumber, smsCode));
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
        model.setExtra(LoginHelper.TENANT_KEY, tenantId);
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

    /**
     * Validate SMS captcha code
     */
    private boolean validateSmsCode(String tenantId, String phonenumber, String smsCode) {
        String key = GlobalConstants.CAPTCHA_CODE_KEY + phonenumber;
        String code = RedisUtils.getCacheObject(key);
        if (StringUtils.isBlank(code)) {
            loginService.recordLogininfor(tenantId, phonenumber, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.expire"));
            throw new CaptchaExpireException();
        }
        boolean matched = code.equals(smsCode);
        if (matched) {
            // 安全加固（20261113 审计 P2-01）：验后即删，防止 TTL 内复用同一验证码重复登录。
            RedisUtils.deleteObject(key);
        }
        return matched;
    }

    /**
     * Mask phone number: 138****1234
     */
    private String maskPhoneNumber(String phone) {
        if (StringUtils.isBlank(phone) || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private SysUserVo loadUserByPhonenumber(String phonenumber) {
        SysUserVo user = userMapper.selectVoOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getPhonenumber, phonenumber));
        // 20261018-安全加固（SEC-01-01，账户枚举）：与 PasswordAuthStrategy 同口径处理。
        // 短信登录原会把「手机号不存在」原样回显，与「验证码错误」形成枚举通道；
        // 日志侧已做脱敏（maskPhoneNumber），响应侧现在同样不再回显。
        if (ObjectUtil.isNull(user)) {
            log.info("Login user: {} not found", maskPhoneNumber(phonenumber));
            throw new UserException("user.password.not.match", phonenumber);
        } else if (SystemConstants.DISABLE.equals(user.getStatus())) {
            log.info("Login user: {} is disabled", maskPhoneNumber(phonenumber));
            throw new UserException("user.password.not.match", phonenumber);
        }
        return user;
    }

}
