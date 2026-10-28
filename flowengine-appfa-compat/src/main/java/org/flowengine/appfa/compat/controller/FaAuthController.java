package org.flowengine.appfa.compat.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.mapper.SysUserMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa移动端认证链路（自 srjeeping LoginApiController / UserController.saveUserInfo/v2 1:1 迁移）。
 * 路径对齐：appfa 的 vite 代理把 /api/* 与 /admin/* 统一加 /fa 前缀转发到本控制器。
 * 返回体用 FaResult 复刻旧后台 {code:"0",data:{tokenValue...}}，与 PC 端 /api/login（SsoAuthController）互不干扰：
 * 那是 PC SSO 语义（返回 saToken/ssoToken），本端点是移动端语义（返回 tokenValue + 用户概要），共享同一套 sa-token 会话。
 * tokenValue 即 sa-token JWT 串，appfa 之后以 Authorization: Bearer <tokenValue> 回访，SecurityConfig 拦截器天然识别。
 * <p>
 * 20261028-安全整改（BUG-006，审计 P0）：取消类级 @SaIgnore，改为逐方法标注。
 * 登录三入口（login/getLoginSms/smsLogin）本就命中 security.excludes 且必须匿名，标注 @SaIgnore 双保险；
 * getUserInfo/refreshToken/saveUserInfoV2 保持方法级 @SaIgnore 仅为兼容旧后台 110104/040000 响应语义
 * （appfa 拦截器对该码不清 token），安全边界改由方法内强校验承担：只能查询/修改当前登录用户本人。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa")
public class FaAuthController {

    /** 短信验证码 Redis 前缀与 TTL，对齐旧后台 USER_SMS_LOGIN_KEY / 180s */
    private static final String SMS_CODE_PREFIX = "fa:sms:code:";
    private static final Duration SMS_CODE_TTL = Duration.ofSeconds(180);
    // 旧后台移动端 token 续期口径 30 天；与 PC 的 2 小时会话区分开
    private static final long MOBILE_TOKEN_TIMEOUT = 30 * 24 * 3600L;

    private final SysUserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;

    /**
     * 密码登录：POST /fa/api/login，form 或 JSON 双兼容（旧 getParam 行为）。
     * appfa 用手机号或登录名作为 username 提交。
     */
    @SaIgnore
    @PostMapping({"/api/login", "/admin/login"})
    public FaResult login(@RequestBody(required = false) Map<String, Object> jsonBody,
                          HttpServletRequest request) {
        String username = param(jsonBody, request, "username");
        String password = param(jsonBody, request, "password");
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return FaResult.fail("110101", "用户名或密码不能为空");
        }

        SysUser user = selectOne(SysUser::getUserName, username);
        if (user == null) {
            user = selectOne(SysUser::getPhonenumber, username);
        }
        if (user == null || user.getPassword() == null
            || !cn.hutool.crypto.digest.BCrypt.checkpw(password, user.getPassword())) {
            // 旧后台 110103=账号或密码错误
            return FaResult.fail("110103", "账号或密码错误");
        }
        if ("1".equals(user.getStatus())) {
            return FaResult.fail("110105", "账号已停用");
        }
        return loginSuccess(user);
    }

    /** 获取短信验证码：GET /fa/api/getLoginSms?mobile= （登录入口，保持匿名） */
    @SaIgnore
    @GetMapping("/api/getLoginSms")
    public FaResult getLoginSms(@RequestParam(required = false) String mobile,
                                HttpServletRequest request) {
        String phone = mobile != null ? mobile : param(null, request, "mobile");
        if (phone == null || !phone.matches("1\\d{10}")) {
            return FaResult.fail("110901", "手机号格式不正确");
        }
        String code = String.valueOf(cn.hutool.core.util.RandomUtil.randomInt(100000, 1000000));
        RedisUtils.setCacheObject(SMS_CODE_PREFIX + phone, code, SMS_CODE_TTL);
        // 20261028-安全整改（BUG-001，审计 P0）：验证码不再随响应回显。
        // 原实现把 debugCode 直接放进响应体，攻击者可匿名取码并用 smsLogin 接管任意已注册手机号（已实测复现）。
        // oa-service 的 sms4j 渠道未配置时，开发/联调凭服务端日志中的验证码完成短信链路验证；
        // 接入正式短信通道（sms4j.configs 配置 + 发送实现）后删除日志中的 code 输出即可。
        log.info("[FaAuth] 短信通道未接入，开发模式验证码 phone={} code={}", phone, code);
        return FaResult.ok().message("验证码已发送");
    }

    /** 短信验证码登录：GET /fa/api/smsLogin?mobile=&smsCode=（appfa 用 GET+query 调，登录入口，保持匿名） */
    @SaIgnore
    @GetMapping("/api/smsLogin")
    public FaResult smsLogin(@RequestParam(required = false) String mobile,
                             @RequestParam(required = false) String smsCode,
                             HttpServletRequest request) {
        String phone = mobile != null ? mobile : param(null, request, "mobile");
        String code = smsCode != null ? smsCode : param(null, request, "smsCode");
        if (phone == null || code == null) {
            return FaResult.fail("110901", "手机号或验证码缺失");
        }
        String cached = RedisUtils.getCacheObject(SMS_CODE_PREFIX + phone);
        if (cached == null || !cached.equals(code)) {
            return FaResult.fail("110902", "验证码错误或已过期");
        }
        RedisUtils.deleteObject(SMS_CODE_PREFIX + phone);
        SysUser user = selectOne(SysUser::getPhonenumber, phone);
        if (user == null) {
            return FaResult.fail("110103", "账号不存在");
        }
        return loginSuccess(user);
    }

    /**
     * 获取当前用户信息：GET /fa/api/getUserInfo?userid=
     * 返回旧 User 实体口径（id/loginName/name/photo/mobile/email/office/realname/no…），
     * appfa 的 store/user.js 整体存 userInfo 并在各页消费这些键。
     * <p>
     * 20261028-安全整改（BUG-006，审计 P0）：本接口语义为「当前登录用户本人信息」，
     * 只允许查询本人（userid 缺省或等于当前登录用户）；传他人 userid 一律拒绝，
     * 堵住匿名/低权用户遍历读取全员 PII（已实测复现）。查看同事资料请走带脱敏的通讯录接口。
     */
    @SaIgnore
    @GetMapping("/api/getUserInfo")
    public FaResult getUserInfo(@RequestParam(required = false) String userid,
                                HttpServletRequest request) {
        String userId = FaAuth.currentUserId(request);
        if (userId == null) {
            // 旧 getUserInfo 未登录返回 110104，appfa 拦截器对该码不清 token
            return FaResult.fail("110104", "用户未登录");
        }
        if (userid != null && !userid.isBlank() && !userid.equals(userId)) {
            return FaResult.fail("110104", "无权查看该用户信息");
        }
        Map<String, Object> vo = selectUserVo(userId);
        if (vo == null) {
            return FaResult.fail("110104", "用户不存在");
        }
        return FaResult.ok(vo);
    }

    /** Token 续期：GET/POST /fa/api/refreshToken —— 有效则重置会话 TTL，对齐旧后台 30 天口径 */
    @SaIgnore
    @RequestMapping(value = "/api/refreshToken", method = {RequestMethod.GET, RequestMethod.POST})
    public FaResult refreshToken(HttpServletRequest request) {
        String userId = FaAuth.currentUserId(request);
        if (userId == null) {
            return FaResult.notLogin("登录已过期");
        }
        try {
            // 等价旧后台 redis expire 重置：sa-token renewTimeout 重设当前 token 的过期时间
            StpUtil.renewTimeout(MOBILE_TOKEN_TIMEOUT);
        } catch (Exception e) {
            log.debug("[FaAuth] refreshToken TTL 重置跳过: {}", e.getMessage());
        }
        return FaResult.ok().message("Token续期成功").field("tokenTime", MOBILE_TOKEN_TIMEOUT);
    }

    /**
     * saveUserInfo/v2：POST /fa/admin/sys/user/saveUserInfo/v2，body=完整 userInfo 对象透传。
     * 20261028-安全整改（BUG-006，审计 P0）：只能修改当前登录用户本人。
     * 原实现 body.id 由客户端任意指定，匿名即可改任意用户资料（已实测复现）；
     * 现强制以登录态为唯一身份源，body.id 必须与当前登录用户一致，否则拒绝。
     */
    @SaIgnore
    @PostMapping("/admin/sys/user/saveUserInfo/v2")
    public FaResult saveUserInfoV2(@RequestBody Map<String, Object> body,
                                   HttpServletRequest request) {
        String userId = FaAuth.currentUserId(request);
        if (userId == null || userId.isBlank()) {
            return FaResult.notLogin("用户未登录");
        }
        Object idVal = body.get("id");
        if (idVal != null && !String.valueOf(idVal).isBlank() && !String.valueOf(idVal).equals(userId)) {
            return FaResult.fail("110000", "只能修改本人资料");
        }
        long uid;
        try {
            uid = Long.parseLong(userId);
        } catch (NumberFormatException e) {
            return FaResult.fail("110000", "用户ID非法");
        }
        SysUser user = userMapper.selectById(uid);
        if (user == null) {
            return FaResult.fail("110000", "用户不存在");
        }
        // 字段映射：旧 User.name→nick_name、mobile→phonenumber；photo/wxqrcode 存 fa_user_profile
        boolean changed = false;
        if (body.get("name") != null) {
            user.setNickName(String.valueOf(body.get("name")));
            changed = true;
        }
        if (body.get("mobile") != null && !String.valueOf(body.get("mobile")).isBlank()) {
            user.setPhonenumber(String.valueOf(body.get("mobile")));
            changed = true;
        }
        if (body.get("email") != null) {
            user.setEmail(String.valueOf(body.get("email")));
            changed = true;
        }
        if (changed) {
            userMapper.updateById(user);
        }

        String photo = str(body.get("photo"));
        String wxqrcode = str(body.get("wxqrcode"));
        boolean profileExists = !jdbcTemplate.queryForList(
            "select user_id from fa_user_profile where user_id = ?", userId).isEmpty();
        if (profileExists) {
            jdbcTemplate.update("update fa_user_profile set photo = ?, wxqrcode = ?, update_date = now() where user_id = ?",
                photo, wxqrcode, userId);
        } else {
            jdbcTemplate.update("insert into fa_user_profile (user_id, photo, wxqrcode, update_date) values (?,?,?,now())",
                userId, photo, wxqrcode);
        }
        return FaResult.ok().message("保存成功");
    }

    // ==================== 私有工具 ====================

    /** form/JSON 双源取参（appfa POST 默认 JSON，旧登录接口历史上是 form，两个都兜住） */
    private static String param(Map<String, Object> json, HttpServletRequest req, String key) {
        if (json != null && json.get(key) != null) {
            return String.valueOf(json.get(key));
        }
        return req.getParameter(key);
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private SysUser selectOne(com.baomidou.mybatisplus.core.toolkit.support.SFunction<SysUser, ?> column, String value) {
        try {
            return userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(column, value).eq(SysUser::getDelFlag, "0").last("limit 1"));
        } catch (Exception e) {
            log.warn("[FaAuth] 查询用户失败 column={} : {}", column, e.getMessage());
            return null;
        }
    }

    /** 登录成功：建 sa-token 会话并返回旧口径 tokenValue */
    private FaResult loginSuccess(SysUser user) {
        LoginUser loginUser = buildLightLoginUser(user);
        SaLoginParameter model = new SaLoginParameter();
        model.setTimeout(MOBILE_TOKEN_TIMEOUT);
        StpUtil.login(loginUser.getLoginId(), model);
        LoginHelper.cacheLoginUser(loginUser);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", String.valueOf(user.getUserId()));
        data.put("loginName", user.getUserName());
        data.put("name", user.getNickName());
        data.put("photo", userPhoto(user.getUserId()));
        data.put("ssoUserId", String.valueOf(user.getUserId()));
        data.put("department", userDeptName(user.getDeptId()));
        data.put("tokenKey", "userAccessToken");
        data.put("tokenValue", StpUtil.getTokenValue());
        data.put("tokenTime", MOBILE_TOKEN_TIMEOUT);
        log.info("[FaAuth] 登录成功 userId={}", user.getUserId());
        return FaResult.ok(data).message("登录成功");
    }

    private LoginUser buildLightLoginUser(SysUser user) {
        LoginUser lu = new LoginUser();
        lu.setTenantId(user.getTenantId() == null ? "000000" : user.getTenantId());
        lu.setUserId(user.getUserId());
        lu.setDeptId(user.getDeptId());
        lu.setUsername(user.getUserName());
        lu.setNickname(user.getNickName());
        lu.setUserType(user.getUserType() == null ? "sys_user" : user.getUserType());
        lu.setMenuPermission(java.util.Set.of());
        lu.setRolePermission(java.util.Set.of());
        return lu;
    }

    /** 旧口径用户VO：appfa 消费的键全部给齐 */
    private Map<String, Object> selectUserVo(String userIdStr) {
        long uid;
        try {
            uid = Long.parseLong(userIdStr);
        } catch (NumberFormatException e) {
            return null;
        }
        SysUser user = userMapper.selectById(uid);
        if (user == null) {
            return null;
        }
        Map<String, Object> vo = new LinkedHashMap<>();
        vo.put("id", String.valueOf(user.getUserId()));
        vo.put("loginName", user.getUserName());
        vo.put("name", user.getNickName());
        vo.put("realname", user.getNickName());
        vo.put("photo", userPhoto(user.getUserId()));
        vo.put("mobile", user.getPhonenumber());
        vo.put("phone", user.getPhonenumber());
        vo.put("email", user.getEmail());
        vo.put("address", user.getAddress());
        vo.put("sex", user.getSex());
        vo.put("no", user.getEmployeeNo());
        vo.put("userType", user.getUserType());
        vo.put("loginFlag", loginFlag(user.getUserId()));
        vo.put("wxqrcode", userWxqrcode(user.getUserId()));
        String deptName = userDeptName(user.getDeptId());
        Map<String, Object> office = new LinkedHashMap<>();
        office.put("id", user.getDeptId() == null ? null : String.valueOf(user.getDeptId()));
        office.put("name", deptName);
        vo.put("office", office);
        vo.put("officeName", deptName);
        vo.put("company", null);
        vo.put("position", null);
        return vo;
    }

    private String userPhoto(Long userId) {
        String photo = jdbcTemplate.query(
            "select photo from fa_user_profile where user_id = ?",
            rs -> rs.next() ? rs.getString(1) : null,
            String.valueOf(userId));
        if (photo != null && !photo.isBlank()) {
            return photo;
        }
        // sys_user.avatar 是 oss_id（bigint），旧 photo 是相对路径；经 sys_oss 换成可访问 URL
        Long avatar = jdbcTemplate.query(
            "select avatar from sys_user where user_id = ?",
            rs -> rs.next() && rs.getObject(1) != null ? rs.getLong(1) : null,
            userId);
        if (avatar == null || avatar == 0L) {
            return null;
        }
        return jdbcTemplate.query(
            "select url from sys_oss where oss_id = ?",
            rs -> rs.next() ? rs.getString(1) : null,
            avatar);
    }

    private String userWxqrcode(Long userId) {
        return jdbcTemplate.query(
            "select wxqrcode from fa_user_profile where user_id = ?",
            rs -> rs.next() ? rs.getString(1) : null,
            String.valueOf(userId));
    }

    private String loginFlag(Long userId) {
        String flag = jdbcTemplate.query(
            "select login_flag from fa_user_profile where user_id = ?",
            rs -> rs.next() ? rs.getString(1) : null,
            String.valueOf(userId));
        return flag == null ? "1" : flag;
    }

    private String userDeptName(Long deptId) {
        if (deptId == null) {
            return null;
        }
        return jdbcTemplate.query(
            "select dept_name from sys_dept where dept_id = ?",
            rs -> rs.next() ? rs.getString(1) : null,
            deptId);
    }
}
