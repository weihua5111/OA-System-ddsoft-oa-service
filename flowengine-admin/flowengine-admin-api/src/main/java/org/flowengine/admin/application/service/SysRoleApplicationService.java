package org.flowengine.admin.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysRoleSaveDTO;
import org.flowengine.admin.domain.entity.SysMenuEntity;
import org.flowengine.admin.domain.entity.SysRoleEntity;
import org.flowengine.admin.infrastructure.mapper.SysMenuMapper;
import org.flowengine.admin.infrastructure.mapper.SysRoleMapper;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统角色应用服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysRoleApplicationService {

    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;

    /**
     * 分页查询角色列表
     */
    public IPage<SysRoleEntity> findPage(String roleName, String roleKey, String status, 
                                    Integer pageNum, Integer pageSize) {
        Page<SysRoleEntity> page = new Page<>(pageNum, pageSize);
        return roleMapper.selectRolePage(page, roleName, roleKey, status);
    }

    /**
     * 查询所有可用角色
     */
    public List<SysRoleEntity> findAllNormal() {
        return roleMapper.selectAllNormalRoles();
    }

    /**
     * 根据ID查询角色
     */
    public SysRoleEntity getById(Long roleId) {
        return roleMapper.selectById(roleId);
    }

    /**
     * 根据用户ID查询角色列表
     */
    public List<SysRoleEntity> findByUserId(Long userId) {
        return roleMapper.selectRolesByUserId(userId);
    }

    /**
     * 根据ID查询角色详情（包含菜单信息）
     */
    public SysRoleEntity getDetail(Long roleId) {
        SysRoleEntity role = roleMapper.selectById(roleId);
        if (role == null) {
            return null;
        }
        
        // 查询角色菜单
        List<SysMenuEntity> menus = menuMapper.selectMenusByRoleId(roleId);
        role.setMenuIds(menus.stream().map(SysMenuEntity::getMenuId).toList());
        
        return role;
    }

    /**
     * 创建角色
     */
    @Transactional(rollbackFor = Exception.class)
    public SysRoleEntity create(SysRoleSaveDTO dto) {
        // 检查角色名称唯一性
        if (roleMapper.checkRoleNameUnique(dto.getRoleName(), 0L) > 0) {
            throw new IllegalArgumentException("角色名称已存在");
        }
        
        // 检查角色权限字符串唯一性
        if (roleMapper.checkRoleKeyUnique(dto.getRoleKey(), 0L) > 0) {
            throw new IllegalArgumentException("角色权限字符串已存在");
        }
        
        SysRoleEntity role = new SysRoleEntity();
        role.setRoleId(System.currentTimeMillis());
        role.setRoleName(dto.getRoleName());
        role.setRoleKey(dto.getRoleKey());
        role.setRoleSort(dto.getRoleSort() != null ? dto.getRoleSort() : 0);
        role.setDataScope(dto.getDataScope() != null ? dto.getDataScope() : "4");
        role.setMenuCheckStrictly(dto.getMenuCheckStrictly() != null ? dto.getMenuCheckStrictly() : "1");
        role.setDeptCheckStrictly(dto.getDeptCheckStrictly() != null ? dto.getDeptCheckStrictly() : "1");
        role.setStatus(dto.getStatus() != null ? dto.getStatus() : "0");
        role.setOfficeId(dto.getOfficeId());
        role.setRoleEnname(dto.getRoleEnname());
        role.setRoleType(dto.getRoleType());
        role.setSysData(dto.getSysData() != null ? dto.getSysData() : "N");
        role.setUseable(dto.getUseable() != null ? dto.getUseable() : "Y");
        role.setDelFlag("0");
        role.setCreateBy("admin");
        role.setCreateTime(LocalDateTime.now());
        role.setRemark(dto.getRemark());
        
        roleMapper.insert(role);
        
        // 保存角色菜单关联
        if (dto.getMenuIds() != null && !dto.getMenuIds().isEmpty()) {
            saveRoleMenus(role.getRoleId(), dto.getMenuIds());
        }
        
        log.info("创建角色成功: roleId={}, roleName={}", role.getRoleId(), role.getRoleName());
        return role;
    }

    /**
     * 更新角色
     */
    @Transactional(rollbackFor = Exception.class)
    public SysRoleEntity update(Long roleId, SysRoleSaveDTO dto) {
        SysRoleEntity role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new IllegalArgumentException("角色不存在");
        }
        
        // 检查角色名称唯一性
        if (roleMapper.checkRoleNameUnique(dto.getRoleName(), roleId) > 0) {
            throw new IllegalArgumentException("角色名称已存在");
        }
        
        // 检查角色权限字符串唯一性
        if (roleMapper.checkRoleKeyUnique(dto.getRoleKey(), roleId) > 0) {
            throw new IllegalArgumentException("角色权限字符串已存在");
        }
        
        role.setRoleName(dto.getRoleName());
        role.setRoleKey(dto.getRoleKey());
        if (dto.getRoleSort() != null) {
            role.setRoleSort(dto.getRoleSort());
        }
        if (dto.getDataScope() != null) {
            role.setDataScope(dto.getDataScope());
        }
        if (dto.getMenuCheckStrictly() != null) {
            role.setMenuCheckStrictly(dto.getMenuCheckStrictly());
        }
        if (dto.getDeptCheckStrictly() != null) {
            role.setDeptCheckStrictly(dto.getDeptCheckStrictly());
        }
        if (dto.getStatus() != null) {
            role.setStatus(dto.getStatus());
        }
        role.setOfficeId(dto.getOfficeId());
        role.setRoleEnname(dto.getRoleEnname());
        role.setRoleType(dto.getRoleType());
        if (dto.getSysData() != null) {
            role.setSysData(dto.getSysData());
        }
        if (dto.getUseable() != null) {
            role.setUseable(dto.getUseable());
        }
        role.setUpdateBy("admin");
        role.setUpdateTime(LocalDateTime.now());
        role.setRemark(dto.getRemark());
        
        roleMapper.updateById(role);
        
        // 更新角色菜单关联
        if (dto.getMenuIds() != null) {
            saveRoleMenus(roleId, dto.getMenuIds());
        }
        
        log.info("更新角色成功: roleId={}, roleName={}", roleId, role.getRoleName());
        return role;
    }

    /**
     * 删除角色
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long roleId) {
        SysRoleEntity role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new IllegalArgumentException("角色不存在");
        }
        
        // 不能删除系统数据
        if ("Y".equals(role.getSysData())) {
            throw new IllegalArgumentException("不能删除系统数据");
        }
        
        // 删除角色菜单关联
        menuMapper.deleteRoleMenus(roleId);
        
        // 逻辑删除角色
        role.setDelFlag("1");
        roleMapper.updateById(role);
        
        log.info("删除角色成功: roleId={}", roleId);
    }

    /**
     * 授权角色（设置菜单权限）
     */
    @Transactional(rollbackFor = Exception.class)
    public void authorize(Long roleId, List<Long> menuIds, List<Long> deptIds) {
        SysRoleEntity role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new IllegalArgumentException("角色不存在");
        }

        // 20261017-chenweihua-安全加固（N-03，审计报告 P0）：补两条护栏。
        // Controller 侧已加 @SaCheckPermission("system:role:edit")，但仅凭该注解仍不够 ——
        // 持有该权限的账号可以改写「任意角色」的菜单/部门数据权限，据此即可横向改写他人角色。
        // ① 禁止改写超级管理员角色：否则任何具备 role:edit 的账号都能给超管重配权限或反向把自己提权。
        if (TenantConstants.SUPER_ADMIN_ROLE_KEY.equals(role.getRoleKey())) {
            throw new IllegalArgumentException("禁止修改超级管理员角色的权限");
        }
        // ② 禁止改写调用者自身所属的角色：防「给自己所属角色加权限」这一自提权路径。
        Long currentUserId = LoginHelper.getUserId();
        if (currentUserId != null) {
            List<Long> ownRoleIds = roleMapper.selectRoleIdsByUserId(currentUserId);
            if (ownRoleIds != null && ownRoleIds.contains(roleId)) {
                throw new IllegalArgumentException("禁止修改自己所属角色的权限");
            }
        }

        // 更新角色菜单关联
        if (menuIds != null) {
            saveRoleMenus(roleId, menuIds);
        }

        // 更新角色部门关联
        if (deptIds != null) {
            saveRoleDepts(roleId, deptIds);
        }

        log.info("授权角色成功: roleId={}, menuCount={}, deptCount={}", roleId,
                menuIds != null ? menuIds.size() : 0, deptIds != null ? deptIds.size() : 0);
    }

    /**
     * 保存角色菜单关联
     */
    private void saveRoleMenus(Long roleId, List<Long> menuIds) {
        menuMapper.deleteRoleMenus(roleId);
        if (!menuIds.isEmpty()) {
            menuMapper.insertRoleMenus(roleId, menuIds);
        }
    }

    /**
     * 保存角色部门关联
     * 
     * 功能待实现：需要注入 RoleDeptService 并实现角色部门关联保存
     * 依赖：roleDeptService.saveRoleDepts(roleId, deptIds)
     */
    private void saveRoleDepts(Long roleId, List<Long> deptIds) {
        log.warn("角色部门关联保存功能待实现: roleId={}, deptIds={}", roleId, deptIds);
    }

    /**
     * 查询角色拥有的菜单权限
     */
    public List<SysMenuEntity> getRoleMenus(Long roleId) {
        return menuMapper.selectMenusByRoleId(roleId);
    }
}
