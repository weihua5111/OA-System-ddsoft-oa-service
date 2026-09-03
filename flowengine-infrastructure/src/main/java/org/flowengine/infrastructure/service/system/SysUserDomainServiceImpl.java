package org.flowengine.infrastructure.service.system;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.service.ISysUserService;
import org.flowengine.domain.service.ISysUserDomainService;
import org.flowengine.domain.service.dto.SysRoleDTO;
import org.flowengine.domain.service.dto.SysUserDTO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * 系统用户领域服务实现
 * <p>
 * 委托 flowengine-domain 中定义的 ISysUserService 接口实现功能，
 * 将 SysUserVo 转换为领域层的 DTO。
 *
 * @author 陈伟华
 * @date 2026-04-08
 * @note 20260412-修复 P0-4：移除对 flowengine-system 的依赖，改为依赖 flowengine-domain 的接口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserDomainServiceImpl implements ISysUserDomainService {

    private final ISysUserService userService;

    @Override
    public Optional<SysUserDTO> findByUserName(String userName) {
        SysUserVo vo = userService.selectUserByUserName(userName);
        return Optional.ofNullable(vo).map(this::toDTO);
    }

    @Override
    public Optional<SysUserDTO> findById(Long userId) {
        SysUserVo vo = userService.selectUserById(userId);
        return Optional.ofNullable(vo).map(this::toDTO);
    }

    @Override
    public List<SysUserDTO> findByDeptId(Long deptId) {
        List<SysUserVo> voList = userService.selectUserListByDept(deptId);
        return voList.stream().map(this::toDTO).toList();
    }

    @Override
    public List<Long> findRoleIdsByUserId(Long userId) {
        SysUserVo vo = userService.selectUserById(userId);
        if (vo == null || vo.getRoleIds() == null) {
            return List.of();
        }
        return List.of(vo.getRoleIds());
    }

    @Override
    public List<SysRoleDTO> findRolesByUserId(Long userId) {
        // 通过 findById 获取角色信息
        return findById(userId)
            .map(dto -> dto.getRoles())
            .orElse(List.of());
    }

    // ==================== 私有转换方法 ====================

    private SysUserDTO toDTO(SysUserVo vo) {
        SysUserDTO dto = new SysUserDTO();
        dto.setUserId(vo.getUserId());
        dto.setTenantId(vo.getTenantId());
        dto.setDeptId(vo.getDeptId());
        dto.setUserName(vo.getUserName());
        dto.setNickName(vo.getNickName());
        dto.setUserType(vo.getUserType());
        dto.setEmail(vo.getEmail());
        dto.setPhonenumber(vo.getPhonenumber());
        dto.setSex(vo.getSex());
        dto.setPassword(vo.getPassword());
        dto.setStatus(vo.getStatus());
        dto.setDeptName(vo.getDeptName());
        if (vo.getRoles() != null) {
            dto.setRoles(vo.getRoles().stream().map(this::toRoleDTO).toList());
        }
        return dto;
    }

    private SysRoleDTO toRoleDTO(org.flowengine.system.domain.vo.SysRoleVo vo) {
        SysRoleDTO dto = new SysRoleDTO();
        dto.setRoleId(vo.getRoleId());
        dto.setRoleName(vo.getRoleName());
        dto.setRoleKey(vo.getRoleKey());
        dto.setRoleSort(vo.getRoleSort());
        dto.setDataScope(vo.getDataScope());
        dto.setStatus(vo.getStatus());
        return dto;
    }
}