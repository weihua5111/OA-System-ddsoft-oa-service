package org.flowengine.home.domain.model.home.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.entity.FeUserGroupUserPO;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-用户分组关联 Mapper接口
 */
@Mapper
public interface FeUserGroupUserMapper extends BaseMapper<FeUserGroupUserPO> {

    /**
     * 20260328-陈伟华-根据分组ID查询用户列表
     */
    List<Map<String, Object>> selectUsersByGroupId(@Param("groupId") Long groupId,
                                                     @Param("offset") int offset,
                                                     @Param("limit") int limit);

    /**
     * 20260328-陈伟华-统计分组用户数量
     */
    int countByGroupId(@Param("groupId") Long groupId);

    /**
     * 20260328-陈伟华-添加用户到分组
     */
    int insertGroupUser(@Param("groupId") Long groupId, @Param("userId") String userId, @Param("createBy") String createBy);

    /**
     * 20260328-陈伟华-从分组移除用户
     */
    int deleteGroupUser(@Param("groupId") Long groupId, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-检查用户是否在分组中
     */
    int checkUserInGroup(@Param("groupId") Long groupId, @Param("userId") String userId);
}
