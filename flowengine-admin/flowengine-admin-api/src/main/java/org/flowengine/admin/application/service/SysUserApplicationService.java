package org.flowengine.admin.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysUserDetailDTO;
import org.flowengine.admin.application.dto.SysUserPageDTO;
import org.flowengine.admin.application.dto.SysUserSaveDTO;
import org.flowengine.admin.domain.entity.SysDeptEntity;
import org.flowengine.admin.domain.entity.SysRoleEntity;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.admin.infrastructure.mapper.*;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统用户应用服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserApplicationService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysDeptMapper deptMapper;

    /**
     * 20261019-安全整改（SEC-01-10 同类问题）：本类原先自己用
     * {@code DigestUtil.sha256Hex(password + salt)} 存密码，而**全站三条登录链**
     * （PasswordAuthStrategy / SsoAuthController / DesignLoginController）
     * 一律用 {@code BCrypt.checkpw} 校验。两边格式对不上，后果是双向的：
     * <ul>
     *   <li>经本类建号/改密的账号，库里存的是 SHA-256 十六进制，
     *       {@code BCrypt.checkpw} 永远返回 false ⇒ <b>该账号无法登录</b>；</li>
     *   <li>而 {@code changePassword} 用 SHA-256 重算去比对 RuoYi 正常写入的 BCrypt 值，
     *       永远不相等 ⇒ <b>真实用户一调改密接口就报「原密码错误」</b>；</li>
     *   <li>管理员调 {@code PUT /fe/admin/sys/user/{userId}/reset-password}
     *       会把目标的 BCrypt 哈希<b>覆盖成弱哈希并锁死该账号</b>。</li>
     * </ul>
     * 且单轮 SHA-256 本身就不适合做口令哈希（盐只防彩虹表，不拖慢爆破）。
     * 现统一改用容器里的 {@link PasswordEncoder}（BCrypt），与全站其它路径一致。
     */
    private final PasswordEncoder passwordEncoder;

    /**
     * 分页查询用户列表
     */
    public IPage<SysUserEntity> findPage(SysUserPageDTO dto) {
        Page<SysUserEntity> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        IPage<SysUserEntity> result = userMapper.selectUserPage(page, dto.getUserName(), 
                dto.getNickName(), dto.getStatus(), dto.getDeptId());
        
        // 如果有角色ID过滤
        if (dto.getRoleId() != null) {
            List<SysUserEntity> users = userMapper.selectByRoleId(dto.getRoleId());
            Page<SysUserEntity> rolePage = new Page<>(dto.getPageNum(), dto.getPageSize());
            rolePage.setRecords(users);
            return rolePage;
        }
        
        return result;
    }

    /**
     * 根据ID查询用户详情
     */
    public SysUserDetailDTO getDetail(Long userId) {
        SysUserEntity user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        
        SysUserDetailDTO detail = convertToDetail(user);
        
        // 查询用户角色
        List<SysRoleEntity> roles = roleMapper.selectRolesByUserId(userId);
        detail.setRoleList(roles);
        
        // 查询部门名称
        if (user.getDeptId() != null) {
            SysDeptEntity dept = deptMapper.selectById(user.getDeptId());
            if (dept != null) {
                detail.setDeptName(dept.getDeptName());
            }
        }
        
        return detail;
    }

    /**
     * 根据ID查询用户
     */
    public SysUserEntity getById(Long userId) {
        return userMapper.selectById(userId);
    }

    /**
     * 根据登录名查询用户
     */
    public SysUserEntity getByUserName(String userName) {
        return userMapper.selectByUserName(userName);
    }

    /**
     * 根据手机号查询用户
     */
    public SysUserEntity getByPhonenumber(String phonenumber) {
        return userMapper.selectByPhonenumber(phonenumber);
    }

    /**
     * 查询部门下所有用户
     */
    public List<SysUserEntity> findByDeptId(Long deptId) {
        return userMapper.selectByDeptId(deptId);
    }

    /**
     * 查询角色下所有用户
     */
    public List<SysUserEntity> findByRoleId(Long roleId) {
        return userMapper.selectByRoleId(roleId);
    }

    /**
     * 创建用户
     */
    @Transactional(rollbackFor = Exception.class)
    public SysUserEntity create(SysUserSaveDTO dto) {
        // 检查登录名唯一性
        if (userMapper.checkUserNameUnique(dto.getUserName(), 0L) > 0) {
            throw new IllegalArgumentException("登录账号已存在");
        }
        
        // 检查手机号唯一性
        if (dto.getPhonenumber() != null && !dto.getPhonenumber().isEmpty()) {
            if (userMapper.checkPhonenumberUnique(dto.getPhonenumber(), 0L) > 0) {
                throw new IllegalArgumentException("手机号码已存在");
            }
        }
        
        // 检查邮箱唯一性
        if (dto.getEmail() != null && !dto.getEmail().isEmpty()) {
            if (userMapper.checkEmailUnique(dto.getEmail(), 0L) > 0) {
                throw new IllegalArgumentException("邮箱已存在");
            }
        }
        
        String password = dto.getPassword();
        // 20261019-安全加固（SEC-01-06）：原先缺省时回落到硬编码的 "123456"。
        // 该值是公开弱口令，一旦账号泄漏，攻击者可直接用默认口令登录；
        // 而「管理员建号时没填密码」这种场景本身不该被默默兜底成一个可猜的口令。
        // 改为 fail-closed：调用方必须显式给出密码。本控制器挂在 /fe/admin/sys/user，
        // 与前端实际使用的 /system/user 不是同一套接口，收紧不影响既有 UI。
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("密码不能为空，请显式指定初始密码");
        }
        // 20261019-安全整改：原先此处生成 6 位盐再算单轮 SHA-256，
        // 与全站登录使用的 BCrypt 格式不兼容（详见 passwordEncoder 字段注释）。
        String encryptedPassword = passwordEncoder.encode(password);
        
        SysUserEntity user = new SysUserEntity();
        user.setUserId(IdUtil.getSnowflakeNextId());
        user.setUserName(dto.getUserName());
        user.setNickName(dto.getNickName());
        user.setUserType(dto.getUserType());
        user.setEmail(dto.getEmail());
        user.setPhonenumber(dto.getPhonenumber());
        user.setSex(dto.getSex() != null ? dto.getSex() : "0");
        user.setAvatar(dto.getAvatar());
        user.setDeptId(dto.getDeptId());
        user.setCompanyId(dto.getCompanyId());
        user.setNo(dto.getNo());
        user.setPhone(dto.getPhone());
        user.setLeaderId(dto.getLeaderId());
        user.setIdCard(dto.getIdCard());
        user.setEntryDate(dto.getEntryDate());
        user.setBirthday(dto.getBirthday());
        user.setNativePlace(dto.getNativePlace());
        user.setAddress(dto.getAddress());
        user.setWechatId(dto.getWechatId());
        user.setQqId(dto.getQqId());
        user.setEmergencyContact(dto.getEmergencyContact());
        user.setEmergencyPhone(dto.getEmergencyPhone());
        user.setPostId(dto.getPostId());
        user.setSignatureUrl(dto.getSignatureUrl());
        user.setSortNum(dto.getSortNum() != null ? dto.getSortNum() : 0);
        user.setStatus(dto.getStatus() != null ? dto.getStatus() : "0");
        user.setLoginFlag("Y");
        user.setPassword(encryptedPassword);
        // 20261019-安全整改：BCrypt 的盐已内嵌在哈希串里，不再需要独立的 salt 列。
        user.setSalt(null);
        user.setDelFlag("0");
        user.setCreateBy("admin");
        user.setCreateTime(LocalDateTime.now());
        user.setRemark(dto.getRemark());
        
        userMapper.insert(user);
        
        // 保存用户角色关联
        if (dto.getRoleIds() != null && !dto.getRoleIds().isEmpty()) {
            saveUserRoles(user.getUserId(), dto.getRoleIds());
        }
        
        log.info("创建用户成功: userId={}, userName={}", user.getUserId(), user.getUserName());
        return user;
    }

    /**
     * 更新用户
     */
    @Transactional(rollbackFor = Exception.class)
    public SysUserEntity update(Long userId, SysUserSaveDTO dto) {
        SysUserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        
        // 检查登录名唯一性
        if (userMapper.checkUserNameUnique(dto.getUserName(), userId) > 0) {
            throw new IllegalArgumentException("登录账号已存在");
        }
        
        // 检查手机号唯一性
        if (dto.getPhonenumber() != null && !dto.getPhonenumber().isEmpty()) {
            if (userMapper.checkPhonenumberUnique(dto.getPhonenumber(), userId) > 0) {
                throw new IllegalArgumentException("手机号码已存在");
            }
        }
        
        // 检查邮箱唯一性
        if (dto.getEmail() != null && !dto.getEmail().isEmpty()) {
            if (userMapper.checkEmailUnique(dto.getEmail(), userId) > 0) {
                throw new IllegalArgumentException("邮箱已存在");
            }
        }
        
        user.setUserName(dto.getUserName());
        user.setNickName(dto.getNickName());
        user.setUserType(dto.getUserType());
        user.setEmail(dto.getEmail());
        user.setPhonenumber(dto.getPhonenumber());
        user.setSex(dto.getSex());
        user.setAvatar(dto.getAvatar());
        user.setDeptId(dto.getDeptId());
        user.setCompanyId(dto.getCompanyId());
        user.setNo(dto.getNo());
        user.setPhone(dto.getPhone());
        user.setLeaderId(dto.getLeaderId());
        user.setIdCard(dto.getIdCard());
        user.setEntryDate(dto.getEntryDate());
        user.setBirthday(dto.getBirthday());
        user.setNativePlace(dto.getNativePlace());
        user.setAddress(dto.getAddress());
        user.setWechatId(dto.getWechatId());
        user.setQqId(dto.getQqId());
        user.setEmergencyContact(dto.getEmergencyContact());
        user.setEmergencyPhone(dto.getEmergencyPhone());
        user.setPostId(dto.getPostId());
        user.setSignatureUrl(dto.getSignatureUrl());
        if (dto.getSortNum() != null) {
            user.setSortNum(dto.getSortNum());
        }
        if (dto.getStatus() != null) {
            user.setStatus(dto.getStatus());
        }
        user.setUpdateBy("admin");
        user.setUpdateTime(LocalDateTime.now());
        user.setRemark(dto.getRemark());
        
        userMapper.updateById(user);
        
        // 更新用户角色关联
        if (dto.getRoleIds() != null) {
            roleMapper.deleteUserRoles(userId);
            if (!dto.getRoleIds().isEmpty()) {
                saveUserRoles(userId, dto.getRoleIds());
            }
        }
        
        log.info("更新用户成功: userId={}, userName={}", userId, user.getUserName());
        return user;
    }

    /**
     * 删除用户
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId) {
        if (userId == 1L) {
            throw new IllegalArgumentException("不能删除超级管理员");
        }
        
        // 删除用户角色关联
        roleMapper.deleteUserRoles(userId);
        
        // 逻辑删除用户（使用参数化查询防止SQL注入）
        userMapper.deleteByIds(List.of(userId));
        
        log.info("删除用户成功: userId={}", userId);
    }

    /**
     * 批量删除用户
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteBatch(String ids) {
        List<Long> userIds = Arrays.stream(ids.split(","))
                .map(Long::parseLong)
                .filter(id -> id != 1L) // 排除超级管理员
                .collect(Collectors.toList());
        
        if (userIds.isEmpty()) {
            return 0;
        }
        
        // 批量删除用户角色关联
        for (Long userId : userIds) {
            roleMapper.deleteUserRoles(userId);
        }
        
        // 批量逻辑删除用户（使用参数化查询防止SQL注入）
        int count = userMapper.deleteByIds(userIds);
        
        log.info("批量删除用户成功: ids={}, count={}", ids, count);
        return count;
    }

    /**
     * 修改用户状态
     */
    public void changeStatus(Long userId, String status) {
        if (userId == 1L && "1".equals(status)) {
            throw new IllegalArgumentException("不能停用超级管理员");
        }
        
        userMapper.changeStatus(userId, status);
        log.info("修改用户状态成功: userId={}, status={}", userId, status);
    }

    /**
     * 重置用户密码
     */
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long userId, String newPassword) {
        SysUserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        
        // 20261019-安全整改：原先算单轮 SHA-256(password + 6位盐)，与全站登录的 BCrypt
        // 格式不兼容 —— 调这个接口会把目标的 BCrypt 哈希覆盖成弱哈希并直接锁死该账号。
        String encryptedPassword = passwordEncoder.encode(newPassword);

        userMapper.resetPassword(userId, encryptedPassword, null);
        log.info("重置用户密码成功: userId={}", userId);
    }

    /**
     * 修改密码
     */
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        SysUserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        
        // 验证旧密码
        // 20261019-安全整改：原先用 SHA-256 重算去比对，对 RuoYi 正常写入的 BCrypt 值
        // 永远不相等 ⇒ 真实用户一调改密接口就报「原密码错误」。改用 BCrypt 自带的比对。
        // 存量被本类旧逻辑写成 SHA-256 的行，matches 会返回 false（旧逻辑同样无法通过），
        // 只能由管理员走 reset-password 修复；那条路现在也是通的。
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new IllegalArgumentException("原密码错误");
        }

        // 设置新密码
        String newEncryptedPassword = passwordEncoder.encode(newPassword);

        userMapper.resetPassword(userId, newEncryptedPassword, null);
        log.info("修改用户密码成功: userId={}", userId);
    }

    /**
     * 更新用户登录信息
     */
    public void updateLoginInfo(Long userId, String loginIp) {
        userMapper.updateLoginInfo(userId, loginIp, LocalDateTime.now());
    }

    /**
     * 保存用户角色关联
     */
    private void saveUserRoles(Long userId, List<Long> roleIds) {
        roleMapper.deleteUserRoles(userId);
        roleMapper.insertUserRoles(userId, roleIds);
    }

    /**
     * 转换为详情DTO
     */
    private SysUserDetailDTO convertToDetail(SysUserEntity user) {
        SysUserDetailDTO detail = new SysUserDetailDTO();
        detail.setUserId(user.getUserId());
        detail.setUserName(user.getUserName());
        detail.setNickName(user.getNickName());
        detail.setUserType(user.getUserType());
        detail.setDeptId(user.getDeptId());
        detail.setCompanyId(user.getCompanyId());
        detail.setEmail(user.getEmail());
        detail.setPhonenumber(user.getPhonenumber());
        detail.setSex(user.getSex());
        detail.setAvatar(user.getAvatar());
        detail.setStatus(user.getStatus());
        detail.setNo(user.getNo());
        detail.setPhone(user.getPhone());
        detail.setLeaderId(user.getLeaderId());
        detail.setIdCard(user.getIdCard());
        detail.setEntryDate(user.getEntryDate());
        detail.setBirthday(user.getBirthday());
        detail.setNativePlace(user.getNativePlace());
        detail.setAddress(user.getAddress());
        detail.setWechatId(user.getWechatId());
        detail.setQqId(user.getQqId());
        detail.setEmergencyContact(user.getEmergencyContact());
        detail.setEmergencyPhone(user.getEmergencyPhone());
        detail.setPostId(user.getPostId());
        detail.setSignatureUrl(user.getSignatureUrl());
        detail.setSortNum(user.getSortNum());
        detail.setLoginIp(user.getLoginIp());
        detail.setLoginDate(user.getLoginDate());
        detail.setRemark(user.getRemark());
        detail.setCreateTime(user.getCreateTime());
        detail.setUpdateTime(user.getUpdateTime());
        return detail;
    }
}
