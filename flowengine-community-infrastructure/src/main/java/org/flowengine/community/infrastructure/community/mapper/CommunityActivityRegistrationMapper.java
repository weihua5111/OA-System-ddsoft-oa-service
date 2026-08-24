package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityActivityRegistrationPO;

import java.util.List;

/**
 * 活动报名Mapper
 */
@Mapper
public interface CommunityActivityRegistrationMapper extends BaseMapper<CommunityActivityRegistrationPO> {

    List<CommunityActivityRegistrationPO> selectByActivityId(@Param("activityId") Long activityId);

    List<CommunityActivityRegistrationPO> selectByUserId(@Param("userId") String userId);

    CommunityActivityRegistrationPO selectByActivityIdAndUserId(
            @Param("activityId") Long activityId,
            @Param("userId") String userId);

    int countByActivityId(@Param("activityId") Long activityId);
}
