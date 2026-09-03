package org.flowengine.domain.model.dept.acl;

import org.flowengine.domain.model.dept.aggregate.Dept;

import java.util.List;
import java.util.Optional;

/**
 * 部门防腐层接口（ACL - Anti-Corruption Layer）
 * <p>
 * 定义基础设施层访问外部系统（flowengine-system）时的契约，
 * 隔离外部 DO/VO，领域层仅感知 Dept 聚合根。
 * <p>
 * 该接口由 {@code flowengine-system-infrastructure} 模块实现，
 * 委托 flowengine-system 的 ISysDeptService 获取数据。
 *
 * @author 陈伟华
 */
public interface SysDeptAclService {

    /**
     * 根据部门ID查询
     */
    Optional<Dept> findById(Long deptId);

    /**
     * 根据父部门ID查询子部门列表
     */
    List<Dept> findByParentId(Long parentId);

    /**
     * 查询所有部门
     */
    List<Dept> findAll();

    /**
     * 查询部门及其所有后代部门
     */
    List<Dept> findWithDescendants(Long deptId);

    /**
     * 根据部门名称模糊查询
     */
    List<Dept> findByNameLike(String name);

    /**
     * 检查部门名称是否存在（同级唯一）
     */
    boolean existsByDeptName(String deptName, Long parentId);
}
