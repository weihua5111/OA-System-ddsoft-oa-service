package org.flowengine.workflow.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.portal.persistence.SearchHistoryPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 搜索历史Mapper接口
 */
@Mapper
public interface SearchHistoryMapper extends BaseMapper<SearchHistoryPO> {

    /**
     * 查询用户搜索历史（最近N条，按时间倒序）
     */
    @Select("""
        SELECT * FROM fe_search_history
        WHERE user_id = #{userId}
        ORDER BY create_time DESC
        LIMIT #{limit}
        """)
    List<SearchHistoryPO> selectByUserId(@Param("userId") String userId, @Param("limit") int limit);

    /**
     * 查询用户搜索历史（去重关键词，按时间倒序）
     */
    @Select("""
        SELECT DISTINCT ON (keyword) * FROM fe_search_history
        WHERE user_id = #{userId}
        ORDER BY keyword, create_time DESC
        LIMIT #{limit}
        """)
    List<SearchHistoryPO> selectDistinctByUserId(@Param("userId") String userId, @Param("limit") int limit);

    /**
     * 检查关键词是否已存在
     */
    @Select("SELECT COUNT(*) FROM fe_search_history WHERE user_id = #{userId} AND keyword = #{keyword}")
    int countByUserIdAndKeyword(@Param("userId") String userId, @Param("keyword") String keyword);

    /**
     * 删除用户指定关键词的历史记录
     */
    @Delete("DELETE FROM fe_search_history WHERE user_id = #{userId} AND keyword = #{keyword}")
    int deleteByUserIdAndKeyword(@Param("userId") String userId, @Param("keyword") String keyword);

    /**
     * 清空用户所有搜索历史
     */
    @Delete("DELETE FROM fe_search_history WHERE user_id = #{userId}")
    int deleteAllByUserId(@Param("userId") String userId);

    /**
     * 更新关键词的点击次数
     */
    @Update("UPDATE fe_search_history SET click_count = click_count + 1 WHERE user_id = #{userId} AND keyword = #{keyword}")
    int incrementClickCount(@Param("userId") String userId, @Param("keyword") String keyword);

    /**
     * 清理过期历史记录（保留最近N条）
     */
    @Delete("""
        DELETE FROM fe_search_history
        WHERE user_id = #{userId}
        AND id NOT IN (
            SELECT id FROM fe_search_history
            WHERE user_id = #{userId}
            ORDER BY create_time DESC
            LIMIT #{keepCount}
        )
        """)
    int deleteOldRecords(@Param("userId") String userId, @Param("keepCount") int keepCount);
}
