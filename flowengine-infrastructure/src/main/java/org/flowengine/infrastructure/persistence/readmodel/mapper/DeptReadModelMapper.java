package org.flowengine.infrastructure.persistence.readmodel.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.domain.readmodel.dept.DeptQueryCondition;
import org.flowengine.domain.readmodel.dept.DeptReadModel;

import java.util.List;

/**
 * 部门读模型 MyBatis Mapper
 *
 * @author ChenWeihua
 * @since 2026-04-09
 */
@Mapper
public interface DeptReadModelMapper {

    DeptReadModel selectById(@Param("deptId") Long deptId);

    List<DeptReadModel> selectByIds(@Param("deptIds") List<Long> deptIds);

    List<DeptReadModel> selectByParentId(@Param("parentId") Long parentId);

    DeptReadModel selectByName(@Param("deptName") String deptName);

    List<DeptReadModel> selectByNameLike(@Param("deptName") String deptName);

    List<DeptReadModel> selectByStatus(@Param("status") String status);

    List<DeptReadModel> selectByTenantId(@Param("tenantId") Long tenantId);

    List<DeptReadModel> selectByAncestorsContaining(@Param("deptId") Long deptId);

    List<DeptReadModel> selectFullTree(@Param("tenantId") Long tenantId);

    List<DeptReadModel> selectLeafDepts(@Param("tenantId") Long tenantId);

    List<DeptReadModel> selectAllWithUserCount(@Param("tenantId") Long tenantId);

    List<DeptReadModel> selectList(@Param("condition") DeptQueryCondition condition);

    long count(@Param("condition") DeptQueryCondition condition);
}
