package org.flowengine.domain.repository.dept;

import org.flowengine.domain.model.dept.aggregate.Dept;

import java.util.List;
import java.util.Optional;

public interface DeptRepository {

    Optional<Dept> findById(Long deptId);

    Dept save(Dept dept);

    void deleteById(Long deptId);

    List<Dept> findByParentId(Long parentId);

    List<Dept> findByTenantId(String tenantId);

    boolean existsById(Long deptId);

    boolean existsByName(String deptName, String tenantId);

    boolean hasChildren(Long deptId);

    boolean isUsedByUsers(Long deptId);

    /**
     * 统计部门总数
     */
    long countAll();
}
