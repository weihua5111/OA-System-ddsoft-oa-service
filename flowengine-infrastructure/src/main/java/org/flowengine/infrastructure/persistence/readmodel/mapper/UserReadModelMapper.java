package org.flowengine.infrastructure.persistence.readmodel.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.domain.readmodel.user.UserQueryCondition;
import org.flowengine.domain.readmodel.user.UserReadModel;

import java.util.List;

/**
 * 用户读模型 MyBatis Mapper
 *
 * @author ChenWeihua
 * @since 2026-04-09
 */
@Mapper
public interface UserReadModelMapper {

    UserReadModel selectById(@Param("userId") Long userId);

    List<UserReadModel> selectByIds(@Param("userIds") List<Long> userIds);

    UserReadModel selectByUserName(@Param("userName") String userName);

    UserReadModel selectByPhone(@Param("phonenumber") String phonenumber);

    UserReadModel selectByEmail(@Param("email") String email);

    List<UserReadModel> selectByDeptId(@Param("deptId") Long deptId);

    List<UserReadModel> selectByDeptIds(@Param("deptIds") List<Long> deptIds);

    List<UserReadModel> selectByStatus(@Param("status") String status);

    List<UserReadModel> selectByRoleId(@Param("roleId") Long roleId);

    List<UserReadModel> selectByRoleIds(@Param("roleIds") List<Long> roleIds);

    List<UserReadModel> selectByTenantId(@Param("tenantId") Long tenantId);

    List<UserReadModel> selectByDeptIdAndDescendants(@Param("deptId") Long deptId);

    List<UserReadModel> selectPage(@Param("condition") UserQueryCondition condition);

    List<UserReadModel> selectList(@Param("condition") UserQueryCondition condition);

    long countByDeptId(@Param("deptId") Long deptId);

    long count(@Param("condition") UserQueryCondition condition);
}
