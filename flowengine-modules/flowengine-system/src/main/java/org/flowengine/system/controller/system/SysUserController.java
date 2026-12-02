package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.lang.tree.Tree;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.digest.BCrypt;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.utils.StreamUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.excel.core.ExcelResult;
import org.flowengine.common.excel.utils.ExcelUtil;
import org.flowengine.common.idempotent.annotation.RepeatSubmit;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.mybatis.helper.DataPermissionHelper;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.system.domain.bo.SysDeptBo;
import org.flowengine.system.domain.bo.SysPostBo;
import org.flowengine.system.domain.bo.SysRoleBo;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.domain.bo.SysUserResetPwdBo;
import org.flowengine.system.domain.bo.SysUserSettingsBo;
import org.flowengine.system.domain.bo.SysUserStatusBo;
import org.flowengine.system.domain.SysUser;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.system.domain.vo.*;
import org.flowengine.system.listener.SysUserImportListener;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.*;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 用户信息
 *
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/system/user")
public class SysUserController extends BaseController {

    @Autowired
    private ISysUserService userService;
    @Autowired
    private ISysRoleService roleService;
    @Autowired
    private ISysPostService postService;
    @Autowired
    private ISysDeptService deptService;
    @Autowired
    private ISysTenantService tenantService;
    @Autowired
    private SysUserMapper userMapper;

    /**
     * 获取用户列表
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/list")
    public TableDataInfo<SysUserVo> list(SysUserBo user, PageQuery pageQuery) {
        return userService.selectPageUserList(user, pageQuery);
    }

    /**
     * 导出用户列表
     */
    @Log(title = "用户管理", businessType = BusinessType.EXPORT)
    @SaCheckPermission("system:user:export")
    @PostMapping("/export")
    public void export(SysUserBo user, HttpServletResponse response) {
        List<SysUserExportVo> list = userService.selectUserExportList(user);
        ExcelUtil.exportExcel(list, "用户数据", SysUserExportVo.class, response);
    }

    /**
     * 导入数据
     *
     * @param file          导入文件
     * @param updateSupport 是否更新已存在数据
     */
    @Log(title = "用户管理", businessType = BusinessType.IMPORT)
    @SaCheckPermission("system:user:import")
    @PostMapping(value = "/importData", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<Void> importData(@RequestPart("file") MultipartFile file, boolean updateSupport) throws Exception {
        ExcelResult<SysUserImportVo> result = ExcelUtil.importExcel(file.getInputStream(), SysUserImportVo.class, new SysUserImportListener(updateSupport));
        return R.ok(result.getAnalysis());
    }

    /**
     * 获取导入模板
     */
    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response) {
        ExcelUtil.exportExcel(new ArrayList<>(), "用户数据", SysUserImportVo.class, response);
    }

    /**
     * 获取用户信息
     *
     * @return 用户信息
     */
    @GetMapping("/getInfo")
    public R<UserInfoVo> getInfo() {
        UserInfoVo userInfoVo = new UserInfoVo();
        LoginUser loginUser = LoginHelper.getLoginUser();
        if (loginUser == null) {
            return R.fail("无法获取当前登录用户信息，请重新登录");
        }
        if (TenantHelper.isEnable() && LoginHelper.isSuperAdmin()) {
            TenantHelper.clearDynamic();
        }

        // 20261202-chenweihua：deptName 依赖 @Translation（Jackson2 注解）序列化翻译，HTTP 响应走 Jackson3 时不生效，
        // 导致 getInfo 返回的 deptName 恒为 null；此处按 deptId 显式补齐，供表单宏控件「当前用户部门」等场景取用
        SysUserVo user = DataPermissionHelper.ignore(() -> {
            SysUserVo u = userService.selectUserById(loginUser.getUserId());
            if (ObjectUtil.isNotNull(u) && ObjectUtil.isNotNull(u.getDeptId())) {
                SysDeptVo dept = deptService.selectDeptById(u.getDeptId());
                if (ObjectUtil.isNotNull(dept)) {
                    u.setDeptName(dept.getDeptName());
                }
            }
            return u;
        });
        if (ObjectUtil.isNull(user)) {
            return R.fail("没有权限访问用户数据!");
        }
        userInfoVo.setUser(user);
        userInfoVo.setPermissions(loginUser.getMenuPermission());
        userInfoVo.setRoles(loginUser.getRolePermission());
        return R.ok(userInfoVo);
    }

    /**
     * 根据用户编号获取详细信息
     *
     * @param userId 用户ID
     */
    @SaCheckPermission("system:user:query")
    // 修复：路径必须约束成纯数字（\\d+）。
    //
    // 原来的 @GetMapping({"/", "/{userId}"}) 里 userId 没有正则约束，Spring 会拿
    // /system/user/ 下任意**单段路径去匹配它。于是凡是前端调了一个后端
    // 并不存在、但恰好挂在 /system/user/ 下的 GET 端点，就会掉进这个方法，
    // 然后拿 "info" / "settings" 这种字符串去转 Long → MethodArgumentTypeMismatchException
    // → GlobalExceptionHandler 打 ERROR「请求参数类型不匹配'/system/user/info'」。
    //
    // 现象上这非常误导：日志像是"后端接口参数有问题"，实际是端点根本不存在
    // （oa-web 的 service/api/project.ts fetchUserInfo 调 GET /system/user/info?userid=x，
    //   该端点后端从来没有；oa-web 自己用的是 /system/user/getInfo）。
    // 约束成 \\d+ 之后，这类请求会正常走到 NoHandlerFound → 404（已是 INFO 级），
    // 而不是伪装成 500 级参数错误，同时 /system/user/123 这类真实调用不受影响。
    @GetMapping(value = {"/", "/{userId:\\d+}"})
    public R<SysUserInfoVo> getInfo(@PathVariable(value = "userId", required = false) Long userId) {
        SysUserInfoVo userInfoVo = new SysUserInfoVo();
        if (ObjectUtil.isNotNull(userId)) {
            userService.checkUserDataScope(userId);
            SysUserVo sysUser = userService.selectUserById(userId);
            userInfoVo.setUser(sysUser);
            userInfoVo.setRoleIds(roleService.selectRoleListByUserId(userId));
            Long deptId = sysUser.getDeptId();
            if (ObjectUtil.isNotNull(deptId)) {
                SysPostBo postBo = new SysPostBo();
                postBo.setDeptId(deptId);
                userInfoVo.setPosts(postService.selectPostList(postBo));
                userInfoVo.setPostIds(postService.selectPostListByUserId(userId));
            }
        }
        SysRoleBo roleBo = new SysRoleBo();
        roleBo.setStatus(SystemConstants.NORMAL);
        List<SysRoleVo> roles = roleService.selectRoleList(roleBo);
        userInfoVo.setRoles(LoginHelper.isSuperAdmin(userId) ? roles : StreamUtils.filter(roles, r -> !r.isSuperAdmin()));
        return R.ok(userInfoVo);
    }

    /**
     * 新增用户
     */
    @SaCheckPermission("system:user:add")
    @Log(title = "用户管理", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody SysUserBo user) {
        deptService.checkDeptDataScope(user.getDeptId());
        if (!userService.checkUserNameUnique(user)) {
            return R.fail("新增用户'" + user.getUserName() + "'失败，登录账号已存在");
        } else if (StringUtils.isNotEmpty(user.getPhonenumber()) && !userService.checkPhoneUnique(user)) {
            return R.fail("新增用户'" + user.getUserName() + "'失败，手机号码已存在");
        } else if (StringUtils.isNotEmpty(user.getEmail()) && !userService.checkEmailUnique(user)) {
            return R.fail("新增用户'" + user.getUserName() + "'失败，邮箱账号已存在");
        }
        if (TenantHelper.isEnable()) {
            if (!tenantService.checkAccountBalance(TenantHelper.getTenantId())) {
                return R.fail("当前租户下用户名额不足，请联系管理员");
            }
        }
        user.setPassword(BCrypt.hashpw(user.getPassword()));
        return toAjax(userService.insertUser(user));
    }

    /**
     * 修改用户
     */
    @SaCheckPermission("system:user:edit")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated @RequestBody SysUserBo user) {
        userService.checkUserAllowed(user.getUserId());
        userService.checkUserDataScope(user.getUserId());
        deptService.checkDeptDataScope(user.getDeptId());
        if (!userService.checkUserNameUnique(user)) {
            return R.fail("修改用户'" + user.getUserName() + "'失败，登录账号已存在");
        } else if (StringUtils.isNotEmpty(user.getPhonenumber()) && !userService.checkPhoneUnique(user)) {
            return R.fail("修改用户'" + user.getUserName() + "'失败，手机号码已存在");
        } else if (StringUtils.isNotEmpty(user.getEmail()) && !userService.checkEmailUnique(user)) {
            return R.fail("修改用户'" + user.getUserName() + "'失败，邮箱账号已存在");
        }
        return toAjax(userService.updateUser(user));
    }

    /**
     * 删除用户
     *
     * @param userIds 角色ID串
     */
    @SaCheckPermission("system:user:remove")
    @Log(title = "用户管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{userIds}")
    public R<Void> remove(@PathVariable Long[] userIds) {
        if (ArrayUtil.contains(userIds, LoginHelper.getUserId())) {
            return R.fail("当前用户不能删除");
        }
        return toAjax(userService.deleteUserByIds(userIds));
    }

    /**
     * 根据用户ID串批量获取用户基础信息
     *
     * @param userIds 用户ID串
     * @param deptId  部门ID
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/optionselect")
    public R<List<SysUserVo>> optionselect(@RequestParam(required = false) Long[] userIds,
                                           @RequestParam(required = false) Long deptId) {
        return R.ok(userService.selectUserByIds(ArrayUtil.isEmpty(userIds) ? null : List.of(userIds), deptId));
    }

    /**
     * 重置密码
     *
     * 改用专用 bo：补 @Validated 时误复用了 SysUserBo，本接口只传 userId/password，
     * 会被 userName/nickName 的 @NotBlank 判为非法。
     */
    // @ApiEncrypt 已摘除（审计 E4 加密链路退役，传输安全交 TLS）
    @SaCheckPermission("system:user:resetPwd")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping("/resetPwd")
    public R<Void> resetPwd(@Validated @RequestBody SysUserResetPwdBo bo) {
        userService.checkUserAllowed(bo.getUserId());
        userService.checkUserDataScope(bo.getUserId());
        return toAjax(userService.resetUserPwd(bo.getUserId(), BCrypt.hashpw(bo.getPassword())));
    }

    /**
     * 状态修改
     *
     * 改用专用 bo：补 @Validated 时误复用了 SysUserBo，本接口只传 userId/status，
     * 会被 userName/nickName 的 @NotBlank 判为非法。
     */
    @SaCheckPermission("system:user:edit")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping("/changeStatus")
    public R<Void> changeStatus(@Validated @RequestBody SysUserStatusBo bo) {
        userService.checkUserAllowed(bo.getUserId());
        userService.checkUserDataScope(bo.getUserId());
        return toAjax(userService.updateUserStatus(bo.getUserId(), bo.getStatus()));
    }

    /**
     * 根据用户编号获取授权角色
     *
     * @param userId 用户ID
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/authRole/{userId}")
    public R<SysUserInfoVo> authRole(@PathVariable Long userId) {
        userService.checkUserDataScope(userId);
        SysUserVo user = userService.selectUserById(userId);
        List<SysRoleVo> roles = roleService.selectRolesAuthByUserId(userId);
        SysUserInfoVo userInfoVo = new SysUserInfoVo();
        userInfoVo.setUser(user);
        userInfoVo.setRoles(LoginHelper.isSuperAdmin(userId) ? roles : StreamUtils.filter(roles, r -> !r.isSuperAdmin()));
        return R.ok(userInfoVo);
    }

    /**
     * 用户授权角色
     *
     * @param userId  用户Id
     * @param roleIds 角色ID串
     */
    @SaCheckPermission("system:user:edit")
    @Log(title = "用户管理", businessType = BusinessType.GRANT)
    @RepeatSubmit()
    @PutMapping("/authRole")
    public R<Void> insertAuthRole(Long userId, Long[] roleIds) {
        userService.checkUserDataScope(userId);
        userService.insertUserAuth(userId, roleIds);
        return R.ok();
    }

    /**
     * 获取部门树列表
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/deptTree")
    public R<List<Tree<Long>>> deptTree(SysDeptBo dept) {
        return R.ok(deptService.selectDeptTreeList(dept));
    }

    /**
     * 获取用户简要信息（前端 {@code GET /system/user/info} 的契约端点）
     *
     * <p> 新增。前端 {@code oa-web/src/service/api/project.ts} 的
     * {@code fetchUserInfo} 一直调用本端点并传 {@code ?userid=xxx}，但后端从未实现过，
     * 请求被 {@link #getInfo} 的路径变量吞掉后报「请求参数类型不匹配」（详见该方法注释）。
     * 路径收紧为 {@code \d+} 后必须补上本端点，否则前端调用只会变成 404。
     *
     * <p><b>参数名为什么是 {@code userid} 而不是 {@code userId}</b>：前端传的就是
     * {@code params: { userid: userId }}（全小写），沿用同一拼写可免去改前端。
     *
     * <p><b>缺省行为</b>：不传 {@code userid} 时返回当前登录用户，
     * 与 {@code GET /getInfo} 的语义一致（"我是谁"），而不是报错。
     *
     * <p><b>数据权限</b>：显式查他人时沿用 {@code checkUserDataScope}，
     * 与 {@link #getInfo} 查指定用户的口径保持一致，避免这里开一个越权读的口子。
     */
    @GetMapping("/info")
    public R<SysUserBriefVo> getUserBriefInfo(@RequestParam(required = false) Long userid) {
        Long targetUserId = userid != null ? userid : LoginHelper.getUserId();
        if (userid != null) {
            userService.checkUserDataScope(targetUserId);
        }

        SysUserVo sysUser = userService.selectUserById(targetUserId);
        if (ObjectUtil.isNull(sysUser)) {
            return R.fail("用户不存在");
        }

        SysUserBriefVo vo = new SysUserBriefVo();
        vo.setId(sysUser.getUserId());
        vo.setName(sysUser.getNickName());
        vo.setNickName(sysUser.getNickName());
        vo.setAvatar(sysUser.getAvatar());
        vo.setDeptName(sysUser.getDeptName());
        vo.setPostName(userService.selectUserPostGroup(targetUserId));
        vo.setPhone(sysUser.getPhonenumber());
        vo.setEmail(sysUser.getEmail());
        return R.ok(vo);
    }

    /**
     * 获取部门下的所有用户信息
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/list/dept/{deptId}")
    public R<List<SysUserVo>> listByDept(@PathVariable @NotNull Long deptId) {
        return R.ok(userService.selectUserListByDept(deptId));
    }

    /**
     * 根据用户ID列表批量查询用户信息（不回显到列表，仅供前端回填选中人员使用）
     *
     * 用途：编辑部门时，负责人/副负责人/部门文员可能是其他部门的用户，
     *      用 listByDept(本部门ID) 查不到那些用户 → 前端回填显示 ID 而不是名字。
     *      这个接口按 ID 直接查询，不受部门限制。
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/list/byIds")
    public R<List<SysUserVo>> listByIds(@RequestParam List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return R.ok(java.util.Collections.emptyList());
        }
        return R.ok(userService.listByIds(userIds));
    }

    /**
     * 按部门分组获取用户数据（兼容oa-jees…系统前端）
     * GET /system/user/deptUserData?type=$dept&name=xxx
     *
     * <p>：本接口直接 {@code userMapper.selectList(wrapper)} 返回
     * {@link SysUser} 领域实体，而 {@code SysUser.password} 上只有 {@code @TableField}
     * 的写入策略、没有 {@code @JsonIgnore}，于是每个用户的 BCrypt 密码哈希都会随响应下发。
     * 凡是持有 {@code system:user:list} 权限的账号都能一次性拉走全量用户口令哈希，
     * 拿到后可离线爆破（BCrypt 成本高，但不是不可行）。</p>
     *
     * <p>为什么置空是安全的：{@code SysUser.password} 自身声明了
     * {@code updateStrategy = FieldStrategy.NOT_EMPTY}（见实体类第 73-78 行），
     * 即后续任何更新请求回传空密码时该列都不会被写库，不存在「读出来再原样写回去」
     * 把口令抹成空的风险。</p>
     *
     * <p>为什么不在 {@code SysUser.password} 上加 {@code @JsonIgnore}（那样更彻底）：
     * {@code SysUser} 同时是 {@code LoginUser.user} 的载体，存在被 JSON 序列化后
     * 回读、再拿其中的 password 做校验的路径（如登录态缓存）。加注解会连带让那条路径
     * 拿不到密码而登录失败。控制器层置空把影响面锁死在本接口，代价最小、可证安全。</p>
     *
     * <p>顺带记录（未处理，待确认）：同一响应还带出 {@code idCard}（身份证号）、
     * {@code email}、{@code phonenumber}、{@code loginIp} 等全量 PII，
     * 而调用方只是「选人组件」。属产品口径问题，未擅自收敛。</p>
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/deptUserData")
    public R<List<SysUser>> deptUserData(
            @RequestParam(required = false, defaultValue = "$dept") String type,
            @RequestParam(required = false) String name,
            @RequestParam(required = false, defaultValue = "9999") Integer pageSize) {
        LambdaQueryWrapper<SysUser> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(SysUser::getStatus, "0");
        if (name != null && !name.isEmpty()) {
            wrapper.and(w -> w.like(SysUser::getUserName, name).or().like(SysUser::getNickName, name));
        }
        wrapper.orderByAsc(SysUser::getDeptId, SysUser::getUserId);
        List<SysUser> users = userMapper.selectList(wrapper);
        // 隐藏密码哈希（与 DatabaseConnController 同一口径：保留键、置空值）
        if (users != null) {
            users.forEach(user -> user.setPassword(null));
        }
        return R.ok(users);
    }

    /**
     * 读取当前用户的语言与主题设置
     *
     * 与下面的 PUT /settings 成对补齐读接口。
     * 背景：客户端登录初始化时会 GET /system/user/settings 读自己的设置，
     * 而此前只有 PUT 映射，Spring 只能回 405（日志里表现为
     * GlobalExceptionHandler 打 ERROR「请求地址'/system/user/settings',不支持'GET'请求」）。
     *
     * 权限口径与写入接口一致：userId 一律从登录态取，不接受前端传参，只能读自己的设置；
     * 也不需要 system:user:edit 之类的管理端权限，否则普通角色读自己的主题会 403。
     */
    @SaCheckLogin
    @GetMapping("/settings")
    public R<SysUserSettingsVo> getUserSettings() {
        Long userId = LoginHelper.getUserId();
        SysUserSettingsVo settings = userService.selectUserSettings(userId);
        if (settings == null) {
            return R.fail("无法获取当前用户设置，请重新登录");
        }
        return R.ok(settings);
    }

    /**
     * 更新用户语言和主题设置
     *
     * @RepeatSubmit：本接口是幂等写操作（把 userId 的 locale/themeSettings
     * 覆盖为给定值，重复执行结果一致，多次写入无害）。原防重导致多标签页同时刷新时，
     * 每个标签 beforeunload 都会并发提交相同参数，撞上 5s SETNX 窗口被误判为"不允许重复提交"。
     * 主题设置保存类接口不应套用表单防重，防重误用于此只会伤害正常操作。真正防重应由前端节流承担。
     *
     * 本接口强制 userId=当前用户，只能改自己的 locale/theme，
     * 与 GET /getInfo 一致。原先 @SaCheckPermission("system:user:edit") 把个人设置绑到
     * 管理端「编辑用户」权限上，普通角色保存主题/语言会稳定 403。
     *
     * 改用专用 bo：补 @Validated 时误复用了 SysUserBo，导致只传 locale/themeSettings
     * 的请求被 userName/nickName 的 @NotBlank 判为非法。
     */
    @SaCheckLogin
    @Log(title = "用户设置", businessType = BusinessType.UPDATE)
    @PutMapping("/settings")
    public R<Void> updateUserSettings(@Validated @RequestBody SysUserSettingsBo bo) {
        Long userId = LoginHelper.getUserId();
        log.info("更新用户设置: userId={}, locale={}, themeSettings={}", userId, bo.getLocale(), bo.getThemeSettings());
        int rows = userService.updateUserSettings(userId, bo);
        log.info("更新结果: rows={}", rows);
        return toAjax(rows);
    }

}
