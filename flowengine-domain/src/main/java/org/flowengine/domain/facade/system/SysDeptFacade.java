package org.flowengine.domain.facade.system;

import org.flowengine.domain.model.dept.aggregate.Dept;
import java.util.List;
import java.util.Optional;

/**
 * 系统部门 — 防腐层门面接口（ACL）
 * 
 * <p>flowengine-domain 领域层通过此接口安全访问 flowengine-system 的部门数据，
 * 完全隔离外部系统实现细节。
 *
 * @author 陈伟华
 * @since 2026-04-12
 */
public interface SysDeptFacade {

    /**
     * 根据部门ID查询
     */
    Optional<Dept> findById(Long deptId);

    /**
     * 根据父部门ID查询子部门列表
     */
    List<Dept> findByParentId(Long parentId);

    /**
     * 查询所有正常状态的部门
     */
    List<Dept> findAll();

    /**
     * 查询部门及其所有子部门
     */
    List<Dept> findWithDescendants(Long deptId);

    /**
     * 根据部门名称模糊查询
     */
    List<Dept> findByNameLike(String name);

    /**
     * 检查部门名称在同级下是否已存在
     */
    boolean existsByDeptName(String deptName, Long parentId);

    /**
     * 查询正常状态的部门树（仅包含启用的部门）
     */
    List<Dept> findEnabledTree();
}