package org.flowengine.home.domain.model.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.entity.FeUserGroupPO;

import java.util.List;
import java.util.Map;

/**
 * 用户分组 Mapper
 */
@Mapper
public interface FeUserGroupMapper {

    List<FeUserGroupPO> selectByUserId(@Param("userId") String userId);

    FeUserGroupPO selectById(@Param("groupId") Long groupId);

    int insertGroup(FeUserGroupPO group);

    int updateGroup(FeUserGroupPO group);

    int deleteGroup(@Param("groupId") Long groupId, @Param("userId") String userId);
}
