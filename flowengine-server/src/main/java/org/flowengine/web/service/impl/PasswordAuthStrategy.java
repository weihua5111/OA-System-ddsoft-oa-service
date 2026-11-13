package org.flowengine.web.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.Constants;
import org.flowengine.common.core.constant.GlobalConstants;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.domain.model.PasswordLoginBody;
import org.flowengine.common.core.enums.LoginType;
import org.flowengine.common.core.exception.user.CaptchaException;
import org.flowengine.common.core.exception.user.CaptchaExpireException;
import org.flowengine.common.core.exception.user.UserException;
import org.flowengine.common.core.utils.ip.AddressUtils;
import org.flowengine.common.core.utils.MessageUtils;
import org.flowengine.common.core.utils.MapstructUtils;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.core.utils.ValidatorUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.web.config.properties.CaptchaProperties;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.domain.vo.SysClientVo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.web.domain.vo.LoginVo;
import org.flowengine.web.service.IAuthStrategy;
import org.flowengine.web.service.SysLoginService;
import org.springframework.stereotype.Service;

/**
 * Password authentication strategy
 *
 * @author Michelle.Chung
 */
@Slf4j
@Service("password" + IAuthStrategy.BASE_NAME)
@RequiredArgsConstructor
public class PasswordAuthStrategy implements IAuthStrategy {

    private final CaptchaProperties captchaProperties;
    private final SysLoginService loginService;
    private final SysUserMapper userMapper;

    @Override
    public LoginVo login(String body, SysClientVo client) {
        PasswordLoginBody loginBody = JsonUtils.parseObject(body, PasswordLoginBody.class);
        ValidatorUtils.validate(loginBody);
        String tenantId = loginBody.getTenantId();
        String username = loginBody.getUsername();
        String password = loginBody.getPassword();
        String code = loginBody.getCode();
        String uuid = loginBody.getUuid();

        boolean captchaEnabled = captchaProperties.isEnable();
        if (captchaEnabled) {
            validateCaptcha(tenantId, username, code, uuid);
        }
        LoginUser loginUser = TenantHelper.dynamic(tenantId, () -> {
            SysUserVo user = loadUserByUsername(username);
            loginService.checkLogin(LoginType.PASSWORD, tenantId, username, () -> !BCrypt.checkpw(password, user.getPassword()));
            return loginService.buildLoginUser(user);
        });

        // 获取客户端信息
        String clientKey = client.getClientKey();
        String deviceType = client.getDeviceType();
        String ipaddr = ServletUtils.getClientIP();
        String loginLocation = AddressUtils.getRealAddressByIP(ipaddr);

        // 设置登录用户信息
        loginUser.setClientKey(clientKey);
        // clientid 走 clientId：前端 clientid 头与查询参数送的是 32 位 hex，
        // 写进 token extra 后要参与 PlusWebSocketInterceptor 的一致性校验
        loginUser.setClientId(client.getClientId());
        loginUser.setDeviceType(deviceType);
        loginUser.setIpaddr(ipaddr);
        loginUser.setLoginLocation(loginLocation);

        // 设置浏览器和操作系统信息
        String browser = loginBody.getBrowser();
        String os = loginBody.getOs();
        if (browser != null && !browser.isEmpty()) {
            loginUser.setBrowser(browser);
        } else {
            loginUser.setBrowser("Chrome"); // 默认值
        }
        if (os != null && !os.isEmpty()) {
            loginUser.setOs(os);
        } else {
            loginUser.setOs("Windows"); // 默认值
        }

        SaLoginParameter model = new SaLoginParameter();
        model.setDeviceType(deviceType);
        model.setTimeout(client.getTimeout());
        model.setActiveTimeout(client.getActiveTimeout());
        model.setExtra(LoginHelper.TENANT_KEY, loginUser.getTenantId());
        model.setExtra(LoginHelper.CLIENT_KEY, client.getClientId());
        model.setExtra(LoginHelper.BROWSER_KEY, loginUser.getBrowser());
        model.setExtra(LoginHelper.OS_KEY, loginUser.getOs());
        model.setExtra(LoginHelper.IPADDR_KEY, ipaddr);
        model.setExtra(LoginHelper.LOGIN_LOCATION_KEY, loginLocation);
        // 20261113：deviceType 已在上方 model.setDeviceType() 走 sa-token 原生字段；
        // 1.46 起它是 JWT 保留字，不能再 setExtra，否则抛 SaJwtException。
        // 20261002-chenweihua：补 userId extra（必须在 StpUtil.login 之前设置才会写入 token），
        // 与 LoginHelper.login() 口径一致，否则 rebuildLoginUserFromExtra() 取不到 userId 返回 null
        model.setExtra(LoginHelper.USER_KEY, loginUser.getUserId());
        // 20261002-chenweihua：补 username/nickname extra，使会话重建的字段完整度与 LoginHelper.login() 对齐
        model.setExtra(LoginHelper.USER_NAME_KEY, loginUser.getUsername());
        // 20261104-chenweihua：上面这条注释写了 nickname，实际只落了 username，昵称一直缺。
        // LoginHelper.getNickName() 读的就是这个 extra，缺失时全站 30+ 处「操作人姓名」
        // （合同任务评论人、工单申请人、变更申请/审批人等）都会写成空。
        // 必须在 StpUtil.login 之前设置才会写进 token；Redis 会话缓存那条兜底路径
        // 只在缓存还没过期时才有效，缓存失效后靠 extra 重建，两处都得给全。
        model.setExtra(LoginHelper.NICK_NAME_KEY, loginUser.getNickname());
        model.setExtra(LoginHelper.DEPT_KEY, loginUser.getDeptId());
        model.setExtra(LoginHelper.DEPT_NAME_KEY, loginUser.getDeptName());
        StpUtil.login(loginUser.getLoginId(), model);
        // 20261002-chenweihua：会话写入统一走 LoginHelper.cacheLoginUser，TTL 对齐 token，消除永不过期的僵尸会话键
        LoginHelper.cacheLoginUser(loginUser);

        LoginVo loginVo = new LoginVo();
        loginVo.setAccessToken(StpUtil.getTokenValue());
        loginVo.setExpireIn(StpUtil.getTokenTimeout());
        loginVo.setClientId(client.getClientId());
        loginVo.setTenantId(loginUser.getTenantId());
        return loginVo;
    }

    /**
     * Validate captcha
     *
     * @param username username
     * @param code     captcha code
     * @param uuid     unique identifier
     */
    private void validateCaptcha(String tenantId, String username, String code, String uuid) {
        String verifyKey = GlobalConstants.CAPTCHA_CODE_KEY + StringUtils.blankToDefault(uuid, "");
        String captcha = RedisUtils.getCacheObject(verifyKey);
        RedisUtils.deleteObject(verifyKey);
        if (captcha == null) {
            loginService.recordLogininfor(tenantId, username, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.expire"));
            throw new CaptchaExpireException();
        }
        if (!StringUtils.equalsIgnoreCase(code, captcha)) {
            loginService.recordLogininfor(tenantId, username, Constants.LOGIN_FAIL, MessageUtils.message("user.jcaptcha.error"));
            throw new CaptchaException();
        }
    }

    private SysUserVo loadUserByUsername(String username) {
        SysUserVo user = userMapper
            .selectVoOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserName, username));
        // 20261018-安全加固（SEC-01-01，账户枚举）：
        // 原实现「用户不存在」抛 user.not.exists（文案还回显传入的账号），
        // 「密码错误」走另一条文案，两条不同响应即可批量筛出有效用户名；
        // 且 user.blocked 只对已存在的账号抛出，本身也是第三条枚举通道。
        // 此处把 not-exists / blocked 统一为 user.password.not.match，
        // 响应体不再回显账号；登录日志仍记录真实原因，server 侧可观测性不受影响。
        if (ObjectUtil.isNull(user)) {
            log.info("Login user: {} not found", username);
            throw new UserException("user.password.not.match", username);
        } else if (SystemConstants.DISABLE.equals(user.getStatus())) {
            log.info("Login user: {} is disabled", username);
            throw new UserException("user.password.not.match", username);
        }
        return user;
    }

}
