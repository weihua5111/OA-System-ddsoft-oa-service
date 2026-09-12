package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.im.infrastructure.persistence.po.ImConversationReadCursorPO;

/**
 * 会话读游标 Mapper
 * 
 * @author ChenWeihua
 * @date 2026-09-12
 */
public interface ImConversationReadCursorMapper extends BaseMapper<ImConversationReadCursorPO> {

    /**
     * 查询用户的会话读游标
     */
    @Select("SELECT * FROM im_conversation_read_cursor WHERE user_id = #{userId} AND session_id = #{sessionId}")
    ImConversationReadCursorPO selectByUserAndSession(@Param("userId") Long userId, @Param("sessionId") String sessionId);

    /**
     * 更新会话读游标
     */
    @Update("UPDATE im_conversation_read_cursor SET conversation_seq = #{conversationSeq}, msg_id = #{msgId}, last_read_time = NOW(), update_time = NOW() WHERE user_id = #{userId} AND session_id = #{sessionId}")
    int updateCursor(@Param("userId") Long userId, @Param("sessionId") String sessionId, 
                    @Param("conversationSeq") Long conversationSeq, @Param("msgId") String msgId);

    /**
     * 查询用户在会话中的未读消息数量
     */
    @Select("SELECT COUNT(*) FROM im_message WHERE session_id = #{sessionId} AND conversation_seq > (SELECT COALESCE(conversation_seq, 0) FROM im_conversation_read_cursor WHERE user_id = #{userId} AND session_id = #{sessionId}) AND del_flag = '0'")
    long countUnreadMessages(@Param("userId") Long userId, @Param("sessionId") String sessionId);
}
