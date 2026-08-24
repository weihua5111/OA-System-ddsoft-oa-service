package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CommunityNoticePO;

import java.util.List;
import java.util.Map;

/**
 * 社区通知Mapper
 */
@Mapper
public interface CommunityNoticeMapper extends BaseMapper<CommunityNoticePO> {

    List<Map<String, Object>> selectNoticeListByUser(
            @Param("userId") String userId,
            @Param("isRead") String isRead,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int selectNoticeListCountByUser(
            @Param("userId") String userId,
            @Param("isRead") String isRead);

    int selectUnreadCountByUser(@Param("userId") String userId);

    int batchMarkAsRead(@Param("ids") List<Long> ids);
}
