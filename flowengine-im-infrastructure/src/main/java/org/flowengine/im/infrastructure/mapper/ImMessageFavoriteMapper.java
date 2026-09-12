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
            ORDER BY favorite_time DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<ImMessageFavoritePO> selectByUserId(@Param("userId") String userId,
                                             @Param("limit") int limit,
                                             @Param("offset") int offset);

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
}
