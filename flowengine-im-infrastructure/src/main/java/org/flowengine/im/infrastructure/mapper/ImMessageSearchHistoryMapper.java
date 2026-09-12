package org.flowengine.im.infrastructure.mapper;

import org.apache.ibatis.annotations.*;
import org.flowengine.im.infrastructure.persistence.po.ImMessageSearchHistoryPO;

import java.util.List;

/**
 * P1-5: 搜索历史 Mapper
 */
@Mapper
public interface ImMessageSearchHistoryMapper {

    @Insert("""
            INSERT INTO im_message_search_history(id, user_id, keyword, search_count, last_search_time, create_time)
            VALUES (#{id}, #{userId}, #{keyword}, #{searchCount}, #{lastSearchTime}, #{createTime})
            ON CONFLICT (user_id, keyword) DO UPDATE
              SET search_count = im_message_search_history.search_count + 1,
                  last_search_time = EXCLUDED.last_search_time
            """)
    int upsert(ImMessageSearchHistoryPO po);

    @Select("""
            SELECT id, user_id AS userId, keyword, search_count AS searchCount,
                   last_search_time AS lastSearchTime, create_time AS createTime
            FROM im_message_search_history
            WHERE user_id = #{userId}
            ORDER BY last_search_time DESC
            LIMIT #{limit}
            """)
    List<ImMessageSearchHistoryPO> selectByUserId(@Param("userId") String userId, @Param("limit") int limit);

    @Select("""
            SELECT keyword
            FROM im_message_search_history
            WHERE user_id = #{userId}
              AND (#{prefix} IS NULL OR #{prefix} = '' OR lower(keyword) LIKE lower(#{prefix}) || '%')
            ORDER BY search_count DESC, last_search_time DESC
            LIMIT #{limit}
            """)
    List<String> suggestKeywords(@Param("userId") String userId,
                                 @Param("prefix") String prefix,
                                 @Param("limit") int limit);

    @Delete("DELETE FROM im_message_search_history WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") String userId);
}
