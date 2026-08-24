package org.flowengine.domain.service;

import org.flowengine.domain.service.dto.SysDeptDTO;

import java.util.List;
import java.util.Optional;

/**
 * 部门领域服务接口
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public interface ISysDeptDomainService {

    /**
     * 根据部门ID查询
     */
    Optional<SysDeptDTO> findById(Long deptId);

    /**
     * 根据部门ID列表批量查询
     */
    List<SysDeptDTO> findByIds(List<Long> deptIds);

    /**
     * 查询所有正常状态的部门
     */
    List<SysDeptDTO> findAllNormal();
}
