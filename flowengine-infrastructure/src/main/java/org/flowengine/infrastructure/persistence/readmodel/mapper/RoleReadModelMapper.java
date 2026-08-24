package org.flowengine.infrastructure.persistence.readmodel.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.domain.readmodel.role.RoleQueryCondition;
import org.flowengine.domain.readmodel.role.RoleReadModel;

import java.util.List;

/**
 * 角色读模型 MyBatis Mapper
 *
 * @author ChenWeihua
 * @since 2026-04-09
 */
@Mapper
public interface RoleReadModelMapper {

    RoleReadModel selectById(@Param("roleId") Long roleId);

    List<RoleReadModel> selectByIds(@Param("roleIds") List<Long> roleIds);

    List<RoleReadModel> selectByRoleKey(@Param("roleKey") String roleKey);

    List<RoleReadModel> selectByTenantId(@Param("tenantId") Long tenantId);

    List<RoleReadModel> selectByStatus(@Param("status") String status);

    List<RoleReadModel> selectAllWithUserCount(@Param("tenantId") Long tenantId);

    List<RoleReadModel> selectList(@Param("condition") RoleQueryCondition condition);

    long count(@Param("condition") RoleQueryCondition condition);
}
