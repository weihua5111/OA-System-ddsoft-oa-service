package org.flowengine.infrastructure.service.system;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.domain.vo.SysDeptVo;
import org.flowengine.system.service.ISysDeptService;
import org.flowengine.domain.service.ISysDeptDomainService;
import org.flowengine.domain.service.dto.SysDeptDTO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * 系统部门领域服务实现
 *
 * @author 陈伟华
 * @date 2026-04-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysDeptDomainServiceImpl implements ISysDeptDomainService {

    private final ISysDeptService deptService;

    @Override
    public Optional<SysDeptDTO> findById(Long deptId) {
        SysDeptVo vo = deptService.selectDeptById(deptId);
        return Optional.ofNullable(vo).map(this::toDTO);
    }

    @Override
    public List<SysDeptDTO> findByIds(List<Long> deptIds) {
        // 使用 selectDeptList 查询，然后过滤
        List<SysDeptVo> voList = deptService.selectDeptList(null);
        if (voList == null) {
            return List.of();
        }
        return voList.stream()
            .filter(vo -> deptIds.contains(vo.getDeptId()))
            .map(this::toDTO)
            .toList();
    }

    @Override
    public List<SysDeptDTO> findAllNormal() {
        List<SysDeptVo> voList = deptService.selectDeptList(null);
        if (voList == null) {
            return List.of();
        }
        return voList.stream().map(this::toDTO).toList();
    }

    private SysDeptDTO toDTO(SysDeptVo vo) {
        SysDeptDTO dto = new SysDeptDTO();
        dto.setDeptId(vo.getDeptId());
        dto.setParentId(vo.getParentId());
        dto.setDeptName(vo.getDeptName());
        dto.setDeptCategory(vo.getDeptCategory());
        dto.setAncestors(vo.getAncestors());
        dto.setStatus(vo.getStatus());
        return dto;
    }
}