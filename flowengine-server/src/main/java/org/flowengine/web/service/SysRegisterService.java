package org.flowengine.web.service;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.constant.Constants;
import org.flowengine.common.core.constant.GlobalConstants;
import org.flowengine.common.core.domain.model.RegisterBody;
import org.flowengine.common.core.enums.UserType;
import org.flowengine.common.core.exception.user.CaptchaException;
import org.flowengine.common.core.exception.user.CaptchaExpireException;
import org.flowengine.common.core.exception.user.UserException;
import org.flowengine.common.core.utils.MessageUtils;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.log.event.LogininforEvent;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.web.config.properties.CaptchaProperties;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.ISysUserService;
import org.springframework.stereotype.Service;

/**
 * Registration validation service
 *
 * @author 陈伟华
 */
@RequiredArgsConstructor
@Service
public class SysRegisterService {

    private final ISysUserService userService;
    private final SysUserMapper userMapper;
    private final CaptchaProperties captchaProperties;

    /**
     * Register
     */
    public void register(RegisterBody registerBody) {
        String tenantId = registerBody.getTenantId();
        String username = registerBody.getUsername();
        String password = registerBody.getPassword();
        String userType = UserType.getUserType(registerBody.getUserType()).getUserType();

        boolean captchaEnabled = captchaProperties.getEnable();
        if (captchaEnabled) {
            validateCaptcha(tenantId, username, registerBody.getCode(), registerBody.getUuid());
        }
        SysUserBo sysUser = new SysUserBo();
        sysUser.setUserName(username);
        sysUser.setNickName(username);
        sysUser.setPassword(BCrypt.hashpw(password));
        sysUser.setUserType(userType);

        boolean exist = TenantHelper.dynamic(tenantId, () -> {
            return userMapper.exists(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUserName, sysUser.getUserName()));
        });
        if (exist) {
            throw new UserException("user.register.save.error", username);
        }
        boolean regFlag = userService.registerUser(sysUser, tenantId);
        if (!regFlag) {
            throw new UserException("user.register.error");
        }
        recordLogininfor(tenantId, username, Constants.REGISTER, MessageUtils.message("user.register.success"));
    }

    /**
     * Validate captcha
     *
     * @param username username
     * @param code     captcha code
     * @param uuid     unique identifier
     */
    public void validateCaptcha(String tenantId, String username, String code, String uuid) {
        String verifyKey = GlobalConstants.CAPTCHA_CODE_KEY + StringUtils.blankToDefault(uuid, "");
        String captcha = RedisUtils.getCacheObject(verifyKey);
        RedisUtils.deleteObject(verifyKey);
        if (captcha == null) {
            recordLogininfor(tenantId, username, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.expire"));
            throw new CaptchaExpireException();
        }
        if (!StringUtils.equalsIgnoreCase(code, captcha)) {
            recordLogininfor(tenantId, username, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.error"));
            throw new CaptchaException();
        }
    }

    /**
     * Record login info
     *
     * @param tenantId tenant ID
     * @param username username
     * @param status   status
     * @param message  message
     */
    private void recordLogininfor(String tenantId, String username, String status, String message) {
        LogininforEvent logininforEvent = new LogininforEvent();
        logininforEvent.setTenantId(tenantId);
        logininforEvent.setUsername(username);
        logininforEvent.setStatus(status);
        logininforEvent.setMessage(message);
        logininforEvent.setRequest(ServletUtils.getRequest());
        SpringUtils.context().publishEvent(logininforEvent);
    }

}
