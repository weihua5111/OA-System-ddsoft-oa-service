package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.WeiboUsersFollowPO;

import java.util.List;

/**
 * 用户关注Mapper
 */
@Mapper
public interface WeiboUsersFollowMapper extends BaseMapper<WeiboUsersFollowPO> {

    WeiboUsersFollowPO selectByUserIdAndFollowUserId(
            @Param("userId") String userId,
            @Param("followUserId") String followUserId);

    List<WeiboUsersFollowPO> selectFollowListByUserId(@Param("userId") String userId);

    List<WeiboUsersFollowPO> selectFansListByUserId(@Param("userId") String userId);

    int countFollowByUserId(@Param("userId") String userId);

    int countFansByUserId(@Param("userId") String userId);
}
