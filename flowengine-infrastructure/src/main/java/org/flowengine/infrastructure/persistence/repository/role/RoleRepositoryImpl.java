package org.flowengine.infrastructure.persistence.repository.role;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.role.aggregate.Role;
import org.flowengine.domain.model.role.value.DataScope;
import org.flowengine.domain.model.role.value.RoleStatus;
import org.flowengine.domain.repository.role.RoleRepository;
import org.flowengine.system.domain.SysRole;
import org.flowengine.system.domain.vo.SysRoleVo;
import org.flowengine.system.mapper.SysRoleMapper;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 角色仓储实现
 * <p>
 * 使用 MyBatis-Plus 实现存储功能，完成 Domain 模型与 DO 的相互转换
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class RoleRepositoryImpl implements RoleRepository {

    private final SysRoleMapper roleMapper;

    @Override
    public Optional<Role> findById(Long roleId) {
        SysRole sysRole = roleMapper.selectById(roleId);
        return Optional.ofNullable(toDomain(sysRole));
    }

    @Override
    public Role save(Role role) {
        SysRole sysRole = toEntity(role);
        if (role.getId() != null) {
            roleMapper.updateById(sysRole);
            log.info("[RoleRepository] update: roleId={}, roleName={}", role.getId(), role.getRoleName());
        } else {
            roleMapper.insert(sysRole);
            log.info("[RoleRepository] insert: roleId={}, roleName={}", sysRole.getRoleId(), role.getRoleName());
        }
        return findById(sysRole.getRoleId()).orElse(role);
    }

    @Override
    public void deleteById(Long roleId) {
        roleMapper.deleteById(roleId);
        log.info("[RoleRepository] delete: roleId={}", roleId);
    }

    @Override
    public List<Role> findByTenantId(String tenantId) {
        List<SysRole> list = roleMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getTenantId, tenantId)
                .eq(SysRole::getDelFlag, "0")
                .orderByAsc(SysRole::getRoleSort)
        );
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public boolean existsByRoleKey(String roleKey, Long excludeRoleId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysRole>()
            .eq(SysRole::getRoleKey, roleKey)
            .eq(SysRole::getDelFlag, "0");
        if (excludeRoleId != null) {
            wrapper.ne(SysRole::getRoleId, excludeRoleId);
        }
        return roleMapper.selectCount(wrapper) > 0;
    }

    @Override
    public boolean existsByRoleName(String roleName, Long excludeRoleId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysRole>()
            .eq(SysRole::getRoleName, roleName)
            .eq(SysRole::getDelFlag, "0");
        if (excludeRoleId != null) {
            wrapper.ne(SysRole::getRoleId, excludeRoleId);
        }
        return roleMapper.selectCount(wrapper) > 0;
    }

    @Override
    public Optional<Role> findByRoleKey(String roleKey) {
        SysRole sysRole = roleMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleKey, roleKey)
                .eq(SysRole::getDelFlag, "0")
        );
        return Optional.ofNullable(toDomain(sysRole));
    }

    @Override
    public List<Role> findAll() {
        List<SysRole> list = roleMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getDelFlag, "0")
                .orderByAsc(SysRole::getRoleSort)
        );
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<Role> findByUserId(Long userId) {
        List<SysRoleVo> voList = roleMapper.selectRolesByUserId(userId);
        return voList.stream().map(this::voToDomain).collect(Collectors.toList());
    }

    /**
     * DO -> Domain 转换
     */
    private Role toDomain(SysRole sysRole) {
        if (sysRole == null) return null;
        Role role = new Role();
        role.setId(sysRole.getRoleId());
        role.setTenantId(sysRole.getTenantId());
        role.setRoleName(sysRole.getRoleName());
        role.setRoleKey(sysRole.getRoleKey());
        role.setRoleSort(sysRole.getRoleSort());
        // sysRole 的 menuCheckStrictly 和 deptCheckStrictly 是 Integer (0/1)
        role.setMenuCheckStrictly(Boolean.TRUE.equals(sysRole.getMenuCheckStrictly()));
        role.setDeptCheckStrictly(Boolean.TRUE.equals(sysRole.getDeptCheckStrictly()));
        role.setRemark(sysRole.getRemark());
        role.setStatus(sysRole.getStatus() != null && "0".equals(sysRole.getStatus()) ? RoleStatus.NORMAL : RoleStatus.DISABLED);
        // fromCode 自身已对空值与未知码返回 null，不必再在外层判空
        role.setDataScope(DataScope.fromCode(sysRole.getDataScope()));
        role.setMenuIds(new HashSet<>());
        role.setDeptIds(new HashSet<>());
        return role;
    }

    /**
     * VO -> Domain 转换（用于 findByUserId）
     */
    private Role voToDomain(SysRoleVo vo) {
        if (vo == null) return null;
        Role role = new Role();
        role.setId(vo.getRoleId());
        role.setRoleName(vo.getRoleName());
        role.setRoleKey(vo.getRoleKey());
        role.setRoleSort(vo.getRoleSort());
        role.setStatus(vo.getStatus() != null && "0".equals(vo.getStatus()) ? RoleStatus.NORMAL : RoleStatus.DISABLED);
        role.setMenuIds(new HashSet<>());
        role.setDeptIds(new HashSet<>());
        return role;
    }

    /**
     * Domain -> DO 转换
     */
    private SysRole toEntity(Role role) {
        SysRole sysRole = new SysRole();
        if (role.getId() != null) {
            sysRole.setRoleId(role.getId());
        }
        sysRole.setTenantId(role.getTenantId());
        sysRole.setRoleName(role.getRoleName());
        sysRole.setRoleKey(role.getRoleKey());
        sysRole.setRoleSort(role.getRoleSort());
        sysRole.setMenuCheckStrictly(Boolean.TRUE.equals(role.getMenuCheckStrictly()));
        sysRole.setDeptCheckStrictly(Boolean.TRUE.equals(role.getDeptCheckStrictly()));
        sysRole.setRemark(role.getRemark());
        if (role.getStatus() != null) {
            sysRole.setStatus(role.getStatus() == RoleStatus.NORMAL ? "0" : "1");
        }
        if (role.getDataScope() != null) {
            sysRole.setDataScope(role.getDataScope().getCode());
        }
        return sysRole;
    }
}
