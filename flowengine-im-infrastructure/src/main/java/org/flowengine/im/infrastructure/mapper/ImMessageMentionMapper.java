package org.flowengine.im.infrastructure.mapper;

import org.apache.ibatis.annotations.*;
import org.flowengine.im.infrastructure.persistence.po.ImMessageMentionPO;

import java.util.List;

/**
 * 20261106-chenweihua：IM 消息@提及明细 Mapper（表 im_message_mention）。
 */
@Mapper
public interface ImMessageMentionMapper {

    /**
     * 批量落提及行。
     * <p>
     * ON CONFLICT DO NOTHING：重发消息（同一 msgId）时不产生重复行，也不覆盖已有的已读状态——
     * 若用 DO UPDATE 会把用户已读过的提及重新点成未读。
     */
    @Insert("""
            <script>
            INSERT INTO im_message_mention(id, message_id, session_id, group_id, chat_type, user_id,
                from_user_id, from_user_name, mention_type, is_read, create_time)
            VALUES
            <foreach collection="list" item="m" separator=",">
                (#{m.id}, #{m.messageId}, #{m.sessionId}, #{m.groupId}, #{m.chatType}, #{m.userId},
                 #{m.fromUserId}, #{m.fromUserName}, #{m.mentionType}, '0', #{m.createTime})
            </foreach>
            ON CONFLICT (message_id, user_id) DO NOTHING
            </script>
            """)
    int batchInsert(@Param("list") List<ImMessageMentionPO> mentions);

    /**
     * 分页取「提及我的消息」。
     * 走 uk/idx_im_msg_mention_user_read：(user_id, is_read, create_time DESC) 与排序方向一致。
     */
    @Select("""
            <script>
            SELECT id, message_id AS messageId, session_id AS sessionId, group_id AS groupId,
                   chat_type AS chatType, user_id AS userId, from_user_id AS fromUserId,
                   from_user_name AS fromUserName, mention_type AS mentionType,
                   is_read AS isRead, read_time AS readTime, create_time AS createTime
            FROM im_message_mention
            WHERE user_id = #{userId}
              AND del_flag = '0'
              <if test="onlyUnread"> AND is_read = '0' </if>
            ORDER BY create_time DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<ImMessageMentionPO> selectByUser(@Param("userId") Long userId,
                                          @Param("onlyUnread") boolean onlyUnread,
                                          @Param("offset") int offset,
                                          @Param("limit") int limit);

    @Select("""
            <script>
            SELECT COUNT(1) FROM im_message_mention
            WHERE user_id = #{userId}
              AND del_flag = '0'
              <if test="onlyUnread"> AND is_read = '0' </if>
            </script>
            """)
    long countByUser(@Param("userId") Long userId, @Param("onlyUnread") boolean onlyUnread);

    /**
     * 会话内提及置已读：进入会话即调用，与 im_session.mention_unread 归零成套出现。
     */
    @Update("""
            UPDATE im_message_mention
            SET is_read = '1', read_time = NOW(), update_time = NOW()
            WHERE user_id = #{userId} AND session_id = #{sessionId}::varchar
              AND is_read = '0' AND del_flag = '0'
            """)
    int markReadBySession(@Param("userId") Long userId, @Param("sessionId") String sessionId);

    /**
     * 消息被删除时同步移除它带来的提及行（逻辑删除，del_flag 与框架配置的 logic-delete-value 一致）。
     * <p>留着就是一朵点不开的「有人@我」：@我列表按 message_id 跳消息，消息已经不可见了。
     */
    @Update("""
            UPDATE im_message_mention
            SET del_flag = '1', update_time = NOW()
            WHERE message_id = #{messageId} AND del_flag = '0'
            """)
    int softDeleteByMessage(@Param("messageId") String messageId);

    /**
     * 删除前先取出这条消息上仍处于未读的提及（谁 + 哪个会话）。
     * 删完要按会话重算 mention_unread，否则红点会比实际未提及多。
     */
    @Select("""
            SELECT DISTINCT user_id AS userId, session_id AS sessionId, group_id AS groupId
            FROM im_message_mention
            WHERE message_id = #{messageId} AND is_read = '0' AND del_flag = '0'
            """)
    List<ImMessageMentionPO> selectUnreadTargetsOfMessage(@Param("messageId") String messageId);

    /** 某人在某会话内仍未读的提及条数（重算 mention_unread 的唯一口径） */
    @Select("""
            SELECT COUNT(1) FROM im_message_mention
            WHERE user_id = #{userId} AND session_id = #{sessionId}
              AND is_read = '0' AND del_flag = '0'
            """)
    int countUnreadBySession(@Param("userId") Long userId, @Param("sessionId") String sessionId);
}
