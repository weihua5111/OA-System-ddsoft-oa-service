package org.flowengine.search.infrastructure.search.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.search.infrastructure.search.persistence.FeSearchSharePO;

import java.util.List;

/**
 * 搜索分享Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface FeSearchShareMapper extends BaseMapper<FeSearchSharePO> {

    /**
     * 查询分享给我的列表
     */
    List<FeSearchSharePO> selectSharedToMe(@Param("userId") String userId, @Param("limit") int limit);

    /**
     * 查询我分享的列表
     */
    List<FeSearchSharePO> selectMyShares(@Param("userId") String userId, @Param("limit") int limit);

    /**
     * 统计未读分享数量
     */
    int countUnread(@Param("userId") String userId);

    /**
     * 标记为已读
     */
    @Update("UPDATE fe_search_share SET read_status = '1', read_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id} AND receive_user_id = #{userId}")
    int markAsRead(@Param("id") String id, @Param("userId") String userId);

    /**
     * 批量标记为已读
     */
    @Update("UPDATE fe_search_share SET read_status = '1', read_time = CURRENT_TIMESTAMP " +
            "WHERE receive_user_id = #{userId} AND read_status = '0'")
    int markAllAsRead(@Param("userId") String userId);
}
