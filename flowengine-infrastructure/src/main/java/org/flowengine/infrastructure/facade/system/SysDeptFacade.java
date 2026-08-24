package org.flowengine.infrastructure.facade.system;

import org.flowengine.infrastructure.facade.system.dto.SysDeptDTO;

import java.util.List;
import java.util.Optional;

/**
 * 系统部门防护层
 * <p>
 * 隔离 dromara.system.domain 对核心业务的影响，
 * 提供 FlowEngine 服务所需的最简部门查询接口。
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
public interface SysDeptFacade {

    /**
     * 根据部门ID查询部门
     *
     * @param deptId 部门ID
     * @return 部门信息
     */
    Optional<SysDeptDTO> findById(Long deptId);

    /**
     * 根据部门ID列表查询部门
     *
     * @param deptIds 部门ID列表
     * @return 部门列表
     */
    List<SysDeptDTO> findByIds(List<Long> deptIds);

    /**
     * 查询所有正常状态的部门
     *
     * @return 部门列表
     */
    List<SysDeptDTO> findAllNormal();

    /**
     * 查询部门的子部门列表
     *
     * @param parentId 父部门ID
     * @return 子部门列表
     */
    List<SysDeptDTO> findChildren(Long parentId);

    /**
     * 查询部门树（包含子部门）
     *
     * @param deptId 部门ID
     * @return 部门树
     */
    Optional<SysDeptDTO> findTree(Long deptId);

    /**
     * 检查部门是否存在
     *
     * @param deptId 部门ID
     * @return 是否存在
     */
    boolean existsById(Long deptId);

    /**
     * 检查部门是否正常
     *
     * @param deptId 部门ID
     * @return 是否正常
     */
    boolean isNormal(Long deptId);
}
