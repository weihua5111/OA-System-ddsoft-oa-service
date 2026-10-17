package org.flowengine.im.infrastructure.mapper;

import org.apache.ibatis.annotations.*;
import org.flowengine.im.infrastructure.persistence.po.ImMessageFavoritePO;

import java.util.List;

/**
 * P1-6: 消息收藏 Mapper
 */
@Mapper
public interface ImMessageFavoriteMapper {

    @Insert("""
            INSERT INTO im_message_favorite(
              id, user_id, msg_id, session_id, session_type, session_name,
              content, content_type, sender_id, sender_name, sender_avatar,
              remark, favorite_time, create_time
            ) VALUES (
              #{id}, #{userId}, #{msgId}, #{sessionId}, #{sessionType}, #{sessionName},
              #{content}, #{contentType}, #{senderId}, #{senderName}, #{senderAvatar},
              #{remark}, #{favoriteTime}, #{createTime}
            )
            ON CONFLICT (user_id, msg_id) DO NOTHING
            """)
    int insert(ImMessageFavoritePO po);

    @Delete("DELETE FROM im_message_favorite WHERE id = #{id} AND user_id = #{userId}")
    int deleteByIdAndUserId(@Param("id") String id, @Param("userId") String userId);

    @Delete("DELETE FROM im_message_favorite WHERE user_id = #{userId} AND msg_id = #{msgId}")
    int deleteByUserIdAndMsgId(@Param("userId") String userId, @Param("msgId") String msgId);

    @Select("""
            SELECT id, user_id AS userId, msg_id AS msgId, session_id AS sessionId,
                   session_type AS sessionType, session_name AS sessionName,
                   content, content_type AS contentType, sender_id AS senderId,
                   sender_name AS senderName, sender_avatar AS senderAvatar,
                   remark, favorite_time AS favoriteTime, create_time AS createTime
            FROM im_message_favorite
            WHERE user_id = #{userId}
            -- 20261017-chenweihua：补 id DESC 作为 tiebreaker。
            -- favorite_time 取自应用层 LocalDateTime.now()，同用户在同一时刻的两条收藏时间戳可能相同，
            -- 排序不确定时若这组并列行正好被 OFFSET 切在两页之间，就会出现重复或漏行。
            -- 排序键唯一化后分页才是确定的；id 为自增主键，天然唯一。
            ORDER BY favorite_time DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<ImMessageFavoritePO> selectByUserId(@Param("userId") String userId,
                                             @Param("limit") int limit,
                                             // 20261017-chenweihua：int 改 long。PG 的 OFFSET 是 bigint，
                                             // 上层 (page-1)*pageSize 用 int 算会回绕成负数，而 OFFSET 不接受负值。
                                             @Param("offset") long offset);

    @Select("""
            SELECT id, user_id AS userId, msg_id AS msgId, session_id AS sessionId,
                   session_type AS sessionType, session_name AS sessionName,
                   content, content_type AS contentType, sender_id AS senderId,
                   sender_name AS senderName, sender_avatar AS senderAvatar,
                   remark, favorite_time AS favoriteTime, create_time AS createTime
            FROM im_message_favorite
            WHERE user_id = #{userId} AND msg_id = #{msgId}
            LIMIT 1
            """)
    ImMessageFavoritePO selectByUserIdAndMsgId(@Param("userId") String userId, @Param("msgId") String msgId);

    @Select("SELECT COUNT(1) FROM im_message_favorite WHERE user_id = #{userId} AND msg_id = #{msgId}")
    int countByUserIdAndMsgId(@Param("userId") String userId, @Param("msgId") String msgId);

    /**
     * 20261017-chenweihua：分页控件需要总条数，之前 selectByUserId 只带 LIMIT/OFFSET，
     * 前端拿不到 total 就只能自己猜还有没有下一页。这里单独补一个 count，
     * 避免为了一个数字把整表拉出来在内存里 count。
     */
    @Select("SELECT COUNT(1) FROM im_message_favorite WHERE user_id = #{userId}")
    long countByUserId(@Param("userId") String userId);
}
