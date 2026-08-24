package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.MessagePO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 消息 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MessageMapper extends BaseMapper<MessagePO> {

    /**
     * 查询用户收到的消息列表
     */
    List<Map<String, Object>> selectReceivedMessages(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 查询用户发送的消息列表
     */
    List<Map<String, Object>> selectSentMessages(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 查询会话消息列表
     */
    List<Map<String, Object>> selectConversationMessages(
            @Param("fromUserId") String fromUserId,
            @Param("toUserId") String toUserId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计用户未读消息数
     */
    int selectUnreadCountByUserId(@Param("userId") String userId);

    /**
     * 标记消息为已读
     */
    int markAsRead(@Param("id") Long id, @Param("readTime") LocalDateTime readTime);

    /**
     * 标记会话消息全部已读
     */
    int markConversationAsRead(
            @Param("fromUserId") String fromUserId,
            @Param("toUserId") String toUserId,
            @Param("readTime") LocalDateTime readTime);

    /**
     * 撤回消息
     */
    int recallMessage(@Param("id") Long id, @Param("recallTime") LocalDateTime recallTime);
}
