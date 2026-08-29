package org.flowengine.infrastructure.service.system;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.domain.vo.SysRoleVo;
import org.flowengine.system.service.ISysRoleService;
import org.flowengine.domain.service.ISysRoleDomainService;
import org.flowengine.domain.service.dto.SysRoleDTO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 系统角色领域服务实现
 *
 * @author 陈伟华
 * @date 2026-04-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysRoleDomainServiceImpl implements ISysRoleDomainService {

    private final ISysRoleService roleService;

    @Override
    public Set<String> selectRolePermissionByUserId(Long userId) {
        return roleService.selectRolePermissionByUserId(userId);
    }

    @Override
    public List<SysRoleDTO> findRolesByUserId(Long userId) {
        List<SysRoleVo> voList = roleService.selectRolesByUserId(userId);
        return voList.stream().map(this::toDTO).toList();
    }

    @Override
    public Optional<SysRoleDTO> findById(Long roleId) {
        SysRoleVo vo = roleService.selectRoleById(roleId);
        return Optional.ofNullable(vo).map(this::toDTO);
    }

    @Override
    public List<SysRoleDTO> findByIds(List<Long> roleIds) {
        List<SysRoleVo> voList = roleService.selectRoleByIds(roleIds);
        return voList.stream().map(this::toDTO).toList();
    }

    private SysRoleDTO toDTO(SysRoleVo vo) {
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