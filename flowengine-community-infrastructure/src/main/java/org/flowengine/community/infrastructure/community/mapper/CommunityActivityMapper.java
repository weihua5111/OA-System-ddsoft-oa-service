package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityActivityPO;

import java.util.List;
import java.util.Map;

/**
 * 社区活动Mapper
 */
@Mapper
public interface CommunityActivityMapper extends BaseMapper<CommunityActivityPO> {

    List<Map<String, Object>> selectActivityList(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectActivityListCount(
            @Param("keyword") String keyword,
            @Param("status") String status);

    List<Map<String, Object>> selectByUserId(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectCountByUserId(@Param("userId") String userId);

    /**
     * 原子递增报名人数
     */
    int incrementParticipants(@Param("activityId") String activityId);
}
