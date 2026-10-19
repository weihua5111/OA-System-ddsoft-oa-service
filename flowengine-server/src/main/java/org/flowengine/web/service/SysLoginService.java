package org.flowengine.web.service;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.Opt;
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import me.zhyd.oauth.model.AuthUser;
import org.flowengine.common.core.constant.CacheConstants;
import org.flowengine.common.core.constant.Constants;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.core.domain.dto.PostDTO;
import org.flowengine.common.core.domain.dto.RoleDTO;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.enums.LoginType;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.core.exception.user.UserException;
import org.flowengine.common.core.utils.DateUtils;
import org.flowengine.common.core.utils.MapstructUtils;
import org.flowengine.common.core.utils.MessageUtils;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.log.event.LogininforEvent;
import org.flowengine.common.mybatis.helper.DataPermissionHelper;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.exception.TenantException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.domain.bo.SysSocialBo;
import org.flowengine.system.domain.vo.*;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.ISysTenantService;
import org.flowengine.system.service.ISysPermissionService;
import org.flowengine.system.service.ISysSocialService;
import org.flowengine.system.service.ISysRoleService;
import org.flowengine.system.service.ISysDeptService;
import org.flowengine.system.service.ISysPostService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.function.Supplier;

/**
 * 登录校验方法
 *
 * @author 陈伟华
 */
@RequiredArgsConstructor
@Slf4j
@Service
@Lazy(false)  // 关键登录Service，立即初始化确保前端连接时立即可用
public class SysLoginService {

    @Value("${user.password.maxRetryCount}")
    private Integer maxRetryCount;

    @Value("${user.password.lockTime}")
    private Integer lockTime;

    private final ISysTenantService tenantService;
    private final ISysPermissionService permissionService;
    private final ISysSocialService sysSocialService;
    private final ISysRoleService roleService;
    private final ISysDeptService deptService;
    private final ISysPostService postService;
    private final SysUserMapper userMapper;


    /**
     * 绑定第三方用户
     *
     * @param authUserData 授权响应实体
     */
    public void socialRegister(AuthUser authUserData) {
        String authId = authUserData.getSource() + authUserData.getUuid();
        // 20260323-陈伟华-优化：使用 MapStruct 替代 Hutool BeanUtil.toBean()，编译期生成代码性能更优
        SysSocialBo bo = MapstructUtils.convert(authUserData, SysSocialBo.class);
        // 20260323-陈伟华-优化：使用 MapStruct 替代 Hutool BeanUtil.copyProperties()，编译期生成代码性能更优
        MapstructUtils.convert(authUserData.getToken(), bo);
        Long userId = LoginHelper.getUserId();
        bo.setUserId(userId);
        bo.setAuthId(authId);
        bo.setOpenId(authUserData.getUuid());
        bo.setUserName(authUserData.getUsername());
        bo.setNickName(authUserData.getNickname());
        List<SysSocialVo> checkList = sysSocialService.selectByAuthId(authId);
        if (CollUtil.isNotEmpty(checkList)) {
            throw new ServiceException("此三方账号已经被绑定!");
        }
        // 查询是否已经绑定用户
        SysSocialBo params = new SysSocialBo();
        params.setUserId(userId);
        params.setSource(bo.getSource());
        List<SysSocialVo> list = sysSocialService.queryList(params);
        if (CollUtil.isEmpty(list)) {
            // 没有绑定用户, 新增用户信息
            sysSocialService.insertByBo(bo);
        } else {
            // 更新用户信息
            bo.setId(list.get(0).getId());
            sysSocialService.updateByBo(bo);
            // 如果要绑定的平台账号已经被绑定过了 是否抛异常自行决断
            // throw new ServiceException("此平台账号已经被绑定!");
        }
    }


    /**
     * 退出登录
     */
    public void logout() {
        try {
            LoginUser loginUser = LoginHelper.getLoginUser();
            if (ObjectUtil.isNull(loginUser)) {
                return;
            }
            if (TenantHelper.isEnable() && org.flowengine.common.satoken.utils.LoginHelper.isSuperAdmin()) {
                // 超级管理员 登出清除动态租户
                TenantHelper.clearDynamic();
            }
            recordLogininfor(loginUser.getTenantId(), loginUser.getUsername(), Constants.LOGOUT, MessageUtils.message("user.logout.success"));
        } catch (NotLoginException ignored) {
        } finally {
            try {
                StpUtil.logout();
            } catch (NotLoginException ignored) {
            }
        }
    }

    /**
     * 记录登录信息
     *
     * @param tenantId 租户ID
     * @param username 用户名
     * @param status   状态
     * @param message  消息内容
     */
    public void recordLogininfor(String tenantId, String username, String status, String message) {
        LogininforEvent logininforEvent = new LogininforEvent();
        logininforEvent.setTenantId(tenantId);
        logininforEvent.setUsername(username);
        logininforEvent.setStatus(status);
        logininforEvent.setMessage(message);
        logininforEvent.setRequest(ServletUtils.getRequest());
        SpringUtils.context().publishEvent(logininforEvent);
    }

    /**
     * 构建登录用户
     * 20260909-陈伟华-添加权限调试日志
     */
    public LoginUser buildLoginUser(SysUserVo user) {
        LoginUser loginUser = new LoginUser();
        Long userId = user.getUserId();
        loginUser.setTenantId(user.getTenantId());
        loginUser.setUserId(userId);
        loginUser.setDeptId(user.getDeptId());
        loginUser.setUsername(user.getUserName());
        loginUser.setNickname(user.getNickName());
        loginUser.setUserType(user.getUserType());
        loginUser.setMenuPermission(permissionService.getMenuPermission(userId));
        loginUser.setRolePermission(permissionService.getRolePermission(userId));
        loginUser.setDeptName(user.getDeptName());
        loginUser.setDeptCategory(null);
        log.info("[SysLoginService] 构建登录用户 - userId: {}, menuPermission: {}, rolePermission: {}", 
            userId, loginUser.getMenuPermission(), loginUser.getRolePermission());
        List<SysRoleVo> roles = roleService.selectRolesByUserId(userId);
        List<SysPostVo> posts = postService.selectPostsByUserId(userId);
        loginUser.setRoles(new java.util.ArrayList<>(roles.stream().map(r -> {
            RoleDTO dto = new RoleDTO();
            dto.setRoleId(r.getRoleId());
            dto.setRoleName(r.getRoleName());
            dto.setRoleKey(r.getRoleKey());
            dto.setDataScope(r.getDataScope());
            return dto;
        }).toList()));
        loginUser.setPosts(new java.util.ArrayList<>(posts.stream().map(p -> {
            PostDTO dto = new PostDTO();
            dto.setPostId(p.getPostId());
            dto.setPostName(p.getPostName());
            dto.setPostCode(p.getPostCode());
            return dto;
        }).toList()));
        return loginUser;
    }

    /**
     * 记录登录信息
     *
     * @param userId 用户ID
     */
    public void recordLoginInfo(Long userId, String ip) {
        SysUser sysUser = new SysUser();
        sysUser.setUserId(userId);
        sysUser.setLoginIp(ip);
        sysUser.setLoginDate(DateUtils.getNowDate());
        sysUser.setUpdateBy(userId);
        DataPermissionHelper.ignore(() -> {
            userMapper.updateById(sysUser);
            return true;
        });
    }

    /**
     * 登录校验
     *
     * <p>20261018-安全加固（SEC-01-01，账户枚举）：本方法只在用户已加载成功后才会被调用，
     * 因此 retryLimitCount / retryLimitExceed 两条消息天然是「该账号存在」的信号——
     * 攻击者连发 maxRetryCount 次错密即可据「是否提示已锁定」反查账号是否存在，
     * 绕过其余入口已做的文案统一。现统一抛出 user.password.not.match，
     * 而 recordLogininfor 仍写入带次数/时长的原始文案，审计日志的排障能力不受影响。</p>
     *
     * <p>代价：真实用户被锁定后看到的是「用户不存在/密码错误」而非「已锁定 X 分钟」，
     * 需联系管理员解锁。后续可优化为「密码校验通过后才披露锁定状态」，但那是行为改动更大的方案。</p>
     */
    public void checkLogin(LoginType loginType, String tenantId, String username, Supplier<Boolean> supplier) {
        String errorKey = CacheConstants.PWD_ERR_CNT_KEY + username;
        String loginFail = Constants.LOGIN_FAIL;
        // 客户端统一文案；服务端审计日志保留带计数/时长的原始文案
        String clientMessageKey = "user.password.not.match";

        // 获取用户登录错误次数，默认为0 (可自定义限制策略 例如: key + username + ip)
        int errorNumber = ObjectUtil.defaultIfNull(RedisUtils.getCacheObject(errorKey), 0);
        // 锁定时间内登录 则踢出
        if (errorNumber >= maxRetryCount) {
            recordLogininfor(tenantId, username, loginFail, MessageUtils.message(String.valueOf(loginType.getRetryLimitExceed()), maxRetryCount, lockTime));
            throw new UserException(clientMessageKey, username);
        }

        if (supplier.get()) {
            // 错误次数递增
            errorNumber++;
            RedisUtils.setCacheObject(errorKey, errorNumber, Duration.ofMinutes(lockTime));
            // 达到规定错误次数 则锁定登录
            if (errorNumber >= maxRetryCount) {
                recordLogininfor(tenantId, username, loginFail, MessageUtils.message(String.valueOf(loginType.getRetryLimitExceed()), maxRetryCount, lockTime));
                throw new UserException(clientMessageKey, username);
            } else {
                // 未达到规定错误次数
                recordLogininfor(tenantId, username, loginFail, MessageUtils.message(String.valueOf(loginType.getRetryLimitCount()), errorNumber));
                throw new UserException(clientMessageKey, username);
            }
        }

        // 登录成功 清空错误次数
        RedisUtils.deleteObject(errorKey);
    }

    /**
     * 校验租户
     *
     * @param tenantId 租户ID
     */
    public void checkTenant(String tenantId) {
        if (!TenantHelper.isEnable()) {
            return;
        }
        // 20261013-chenweihua：这四处原来写成 new TenantException("tenant.xxx")，
        // 那是**defaultMessage** 构造（code=null）。而 BaseException.getMessage() 的逻辑是
        //     code 非空 → MessageUtils.message(code) 查 i18n；否则直接用 defaultMessage
        // 于是这里把 i18n **key** 塞进了 defaultMessage，code 为 null，i18n 压根不会被查，
        // 结果用户和日志拿到的都是原始 key（"tenant.number.not.blank"）而不是
        // messages.properties 里写好的「租户编号不能为空」。这四处全都中招。
        //
        // 修法：显式走 code 构造 new TenantException(code, args)，让 getMessage() 走 i18n 分支。
        // 用 (Object[]) null 而不是省略第二个参数：省略会命中 defaultMessage 那个重载，
        // 等于什么都没改。
        if (StringUtils.isBlank(tenantId)) {
            throw new TenantException("tenant.number.not.blank", (Object[]) null);
        }
        if (TenantConstants.DEFAULT_TENANT_ID.equals(tenantId)) {
            return;
        }
        SysTenantVo tenant = tenantService.queryByTenantId(tenantId);
        if (ObjectUtil.isNull(tenant)) {
            log.info("登录租户：{} 不存在.", tenantId);
            throw new TenantException("tenant.not.exists", (Object[]) null);
        } else if (SystemConstants.DISABLE.equals(tenant.getStatus())) {
            log.info("登录租户：{} 已被停用.", tenantId);
            throw new TenantException("tenant.blocked", (Object[]) null);
        } else if (ObjectUtil.isNotNull(tenant.getExpireTime())
            && new Date().after(tenant.getExpireTime())) {
            log.info("登录租户：{} 已超过有效期.", tenantId);
            throw new TenantException("tenant.expired", (Object[]) null);
        }
    }

}
