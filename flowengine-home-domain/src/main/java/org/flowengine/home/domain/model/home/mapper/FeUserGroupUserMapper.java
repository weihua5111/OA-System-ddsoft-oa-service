package org.flowengine.home.domain.model.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 用户分组-用户关联 Mapper
 */
@Mapper
public interface FeUserGroupUserMapper {

    List<Map<String, Object>> selectUsersByGroupId(@Param("groupId") Long groupId, @Param("offset") int offset, @Param("limit") int limit);

    int countByGroupId(@Param("groupId") Long groupId);

    int insertGroupUser(@Param("groupId") Long groupId, @Param("userId") String userId, @Param("createBy") String createBy);

    int deleteGroupUser(@Param("groupId") Long groupId, @Param("userId") String userId);
}
