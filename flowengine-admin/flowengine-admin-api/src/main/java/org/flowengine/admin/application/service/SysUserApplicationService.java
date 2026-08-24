package org.flowengine.admin.application.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.RandomUtil;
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
        
        // 生成盐值和加密密码
        String salt = RandomUtil.randomString(6);
        String password = dto.getPassword();
        if (password == null || password.isEmpty()) {
            password = "123456"; // 默认密码
        }
        String encryptedPassword = encryptPassword(password, salt);
        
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
        user.setSalt(salt);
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
        
        String salt = RandomUtil.randomString(6);
        String encryptedPassword = encryptPassword(newPassword, salt);
        
        userMapper.resetPassword(userId, encryptedPassword, salt);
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
        String oldEncryptedPassword = encryptPassword(oldPassword, user.getSalt());
        if (!oldEncryptedPassword.equals(user.getPassword())) {
            throw new IllegalArgumentException("原密码错误");
        }
        
        // 设置新密码
        String salt = RandomUtil.randomString(6);
        String newEncryptedPassword = encryptPassword(newPassword, salt);
        
        userMapper.resetPassword(userId, newEncryptedPassword, salt);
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
     * 密码加密
     */
    private String encryptPassword(String password, String salt) {
        // 使用SHA-256加密
        return cn.hutool.crypto.digest.DigestUtil.sha256Hex(password + salt);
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
