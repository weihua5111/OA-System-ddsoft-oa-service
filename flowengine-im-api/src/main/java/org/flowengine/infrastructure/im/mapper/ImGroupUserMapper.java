package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.im.po.ImGroupUserPO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 *
 */
public interface ImGroupUserMapper extends BaseMapper<ImGroupUserPO> {

    List<ImGroupUserPO> selectByGroupId(@Param("groupId") String groupId);

    List<ImGroupUserPO> selectByUserId(@Param("userId") String userId);

    int deleteByGroupAndUser(@Param("groupId") String groupId, @Param("userId") String userId);

    long countByGroupId(@Param("groupId") String groupId);

    int deleteByGroupId(@Param("groupId") String groupId);
}
