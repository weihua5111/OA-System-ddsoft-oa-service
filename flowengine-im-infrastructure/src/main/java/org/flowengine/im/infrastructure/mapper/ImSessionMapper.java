package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.im.infrastructure.persistence.po.ImSessionPO;

import java.util.List;

/**
 * IM会话 Mapper
 * 
 * 注意：XML 中已定义 selectById, selectByOwnerId, selectSingleSession, selectGroupSession, insert, update, deleteById, updateLastMessage, resetUnreadCount, incrementUnreadCount
 */
public interface ImSessionMapper extends BaseMapper<ImSessionPO> {

    /**
     * 增加未读消息数（使用 XML 定义）
     */
    void incrementUnreadCount(@Param("sessionId") String sessionId);

    /**
     * 重置未读消息数（使用 XML 定义）
     */
    void resetUnreadCount(@Param("sessionId") String sessionId);

    /**
     * 根据用户ID和目标用户ID查询会话（兼容 varchar 字段类型）
     * 解决 PostgreSQL 类型不匹配问题：character varying = bigint
     */
    @Select("SELECT * FROM im_session WHERE owner_id = #{ownerId}::varchar AND target_user_id = #{targetUserId}::varchar AND del_flag = '0' LIMIT 1")
    ImSessionPO selectByOwnerAndTarget(@Param("ownerId") String ownerId, @Param("targetUserId") String targetUserId);

    /**
     * 根据用户ID和群组ID查询群聊会话（兼容 varchar 字段类型）
     */
    @Select("SELECT * FROM im_session WHERE owner_id = #{ownerId}::varchar AND group_id = #{groupId}::varchar AND session_type = 'group' AND del_flag = '0' LIMIT 1")
    ImSessionPO selectByOwnerAndTargetGroup(@Param("ownerId") String ownerId, @Param("groupId") String groupId);

    /**
     * 根据用户ID查询所有会话（使用 XML 定义）
     */
    List<ImSessionPO> selectByOwnerId(@Param("ownerId") String ownerId);

    /**
     * 批量增加未读消息数（P1-8优化：避免N次upsert）
     */
    void batchIncrementUnreadCount(@Param("sessionIds") List<String> sessionIds);

    /**
     * 按群 + 多个 owner 一次查出已有群会话
     */
    List<ImSessionPO> selectGroupSessionsByOwners(@Param("groupId") String groupId,
                                                  @Param("ownerIds") List<String> ownerIds);

    /**
     * 批量更新最后一条消息（同内容）
     */
    void batchUpdateLastMessage(@Param("sessionIds") List<String> sessionIds,
                                @Param("lastMessageId") String lastMessageId,
                                @Param("lastMessageContent") String lastMessageContent,
                                @Param("lastMessageType") String lastMessageType);
}
