package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.im.infrastructure.persistence.po.ImMessagePO;

import java.util.List;

/**
 * 即时通讯消息 Mapper
 * 
 * 注意：XML 中已定义 selectById, selectHistory, selectUnreadByUserId, selectBySourceId, countUnread, updateReadState, withdraw, insert, updateSelective, deleteById, markAsRead, markSessionAsRead
 */
public interface ImMessageMapper extends BaseMapper<ImMessagePO> {

    /**
     * 部分字段更新（撤回 / 已读统计等，使用 XML 定义的 updateSelective）。
     * 必须以 @Param("et") 命名实体参数，与 XML 中的 #{et.xxx} 对应，避免
     * 走 BaseMapper.updateById 时参数包装为 {param1, et} 导致绑定失败。
     */
    int updateSelective(@Param("et") ImMessagePO et);

    @Select("SELECT * FROM im_message WHERE id = #{msgId}")
    ImMessagePO selectByMsgId(@Param("msgId") String msgId);

    /**
     * 按消息ID集合批量查询。
     * <p>
     * 「谁读过这条消息」这类接口一次要查多条消息，逐条 selectByMsgId 会退化成 N+1。
     * 用 {@code <script>} 拼 foreach，参数全部走 {@code #{}} 预编译占位符，不做字符串拼接。
     * </p>
     */
    @Select("""
        <script>
        SELECT * FROM im_message WHERE id IN
        <foreach collection="msgIds" item="id" open="(" separator="," close=")">#{id}</foreach>
        </script>
        """)
    List<ImMessagePO> selectByMsgIds(@Param("msgIds") List<String> msgIds);

    /** 按客户端消息 ID 查重（幂等）；只取未删除的一条 */
    @Select("""
        SELECT * FROM im_message
        WHERE client_msg_id = #{clientMsgId}
          AND del_flag = '0'
        ORDER BY create_time DESC NULLS LAST, send_time DESC NULLS LAST
        LIMIT 1
        """)
    ImMessagePO selectByClientMsgId(@Param("clientMsgId") String clientMsgId);

    /**
     * 按 session_id 查询最近消息（使用 XML 定义）
     */
    List<ImMessagePO> selectBySessionId(@Param("sessionId") String sessionId,
                                        @Param("limit") int limit,
                                        @Param("viewerId") String viewerId);

    /**
     * 查询历史消息（beforeMsgId 之前，时间倒序）
     */
    List<ImMessagePO> selectHistory(@Param("sessionId") String sessionId,
                                   @Param("beforeMsgId") String beforeMsgId,
                                   @Param("limit") int limit,
                                   @Param("viewerId") String viewerId);

    /**
     * 缺口补拉：afterMsgId 之后的新消息（时间正序）
     */
    List<ImMessagePO> selectHistoryAfter(@Param("sessionId") String sessionId,
                                         @Param("afterMsgId") String afterMsgId,
                                         @Param("limit") int limit,
                                         @Param("viewerId") String viewerId);

    /** session_id 查不到时，使用系统数字用户 ID 按双方参与人兜底查询历史消息。 */
    @Select("""
        SELECT * FROM im_message m
        WHERE m.del_flag = '0'
          AND ((m.from_user_id = #{userId} AND m.to_user_id = #{toUserId})
            OR (m.from_user_id = #{toUserId} AND m.to_user_id = #{userId}))
          AND NOT EXISTS (
                SELECT 1 FROM im_session cs
                WHERE cs.del_flag = '0'
                  AND cs.clear_time IS NOT NULL
                  AND cs.owner_id = #{viewerId}
                  AND m.send_time <= cs.clear_time
                  AND (cs.group_id = m.session_id
                       OR m.session_id = cs.owner_id || '_' || cs.target_user_id
                       OR m.session_id = cs.target_user_id || '_' || cs.owner_id)
            )
        ORDER BY send_time ASC, create_time ASC
        LIMIT #{limit}
        """)
    List<ImMessagePO> selectByParticipants(@Param("userId") Long userId,
                                           @Param("toUserId") Long toUserId,
                                           @Param("limit") int limit,
                                           @Param("viewerId") String viewerId);

    /**
     * 查询用户未读消息（使用 XML 定义）
     * <p>
     * userId 必须是 Long。im_message.to_user_id 是 bigint，
     * 按 String 绑定会让 PostgreSQL 报「operator does not exist: bigint = character varying」，
     * 未读类接口因此整条 500（viewerId 不参与 bigint 比较，仍是 String）。
     */
    List<ImMessagePO> selectUnreadByUserId(@Param("userId") Long userId,
                                           @Param("limit") int limit,
                                           @Param("viewerId") String viewerId);

    /**
     * 统计未读消息数量（使用 XML 定义），userId 类型要求同 selectUnreadByUserId
     */
    long countUnread(@Param("userId") Long userId, @Param("viewerId") String viewerId);

    /**
     * 更新已读状态（使用 XML 定义），两个 id 的类型要求同 selectUnreadByUserId
     */
    void updateReadState(@Param("toUserId") Long toUserId, @Param("fromId") Long fromId);

    /**
     * 撤回消息（使用 XML 定义）
     */
    void withdraw(@Param("msgId") String msgId);

    /**
     * 标记消息为已读（使用 XML 定义）
     */
    int markAsRead(@Param("messageId") String messageId);

    /**
     * 标记会话为已读（使用 XML 定义）
     */
    int markSessionAsRead(@Param("sessionId") String sessionId,
                          @Param("userId") Long userId,
                          @Param("chatType") String chatType);

    /**
     * 20261204-chenweihua：按 msgId 精确标记已读（可视即已读，使用 XML 定义）。
     * <p>
     * 只把前端上报的这几条消息从 is_read='0' 改成 '1'，返回值是被真正更新的行数：
     * 调用方据此判断「是否真有新读的消息」，没有新读的就不必再推回执。
     */
    int markMessagesAsRead(@Param("sessionId") String sessionId,
                           @Param("userId") Long userId,
                           @Param("chatType") String chatType,
                           @Param("msgIds") List<String> msgIds);

    /**
     * 20261204-chenweihua：统计会话内还剩多少条未读（别人发来、is_read='0'）。
     * 用于精确回写 im_session.unread_count；ownerId 用于排除「我已清空」水印之前的消息。
     */
    long countUnreadInSession(@Param("sessionId") String sessionId,
                              @Param("userId") Long userId,
                              @Param("ownerId") String ownerId,
                              @Param("chatType") String chatType);



    /** P2-17新增：查询会话的最大序列号 */
    @Select("""
        SELECT MAX(conversation_seq) FROM im_message
        WHERE session_id = #{sessionId} AND del_flag = '0'
        """)
    Long selectMaxConversationSeq(@Param("sessionId") String sessionId);

    /** Sprint C新增：检测序列缺口 */
    @Select("""
        SELECT conversation_seq FROM im_message
        WHERE session_id = #{sessionId}
          AND conversation_seq > #{lastReceivedSeq}
          AND del_flag = '0'
        ORDER BY conversation_seq ASC
        """)
    List<Long> selectSeqAfter(@Param("sessionId") String sessionId, @Param("lastReceivedSeq") Long lastReceivedSeq);

    /** Sprint C新增：根据序列号范围查询消息 */
    @Select("""
        SELECT * FROM im_message
        WHERE session_id = #{sessionId}
          AND conversation_seq >= #{startSeq}
          AND conversation_seq <= #{endSeq}
          AND del_flag = '0'
        ORDER BY conversation_seq ASC
        """)
    List<ImMessagePO> selectBySequenceRange(@Param("sessionId") String sessionId,
                                          @Param("startSeq") Long startSeq,
                                          @Param("endSeq") Long endSeq);

    /** P0-1新增：查询指定时间之前的消息 */
    @Select("""
        SELECT * FROM im_message
        WHERE send_time < #{cutoffTime} AND del_flag = '0'
        ORDER BY send_time ASC, create_time ASC
        """)
    List<ImMessagePO> selectBeforeTime(@Param("cutoffTime") java.time.LocalDateTime cutoffTime);

    /** P0-1新增：根据会话ID查询所有消息（无限制） */
    @Select("""
        SELECT * FROM im_message
        WHERE session_id = #{sessionId} AND del_flag = '0'
        ORDER BY send_time ASC, create_time ASC
        """)
    List<ImMessagePO> selectBySessionIdAll(@Param("sessionId") String sessionId);

    /**
     * 查询群会话中的图片/视频/文件消息，供历史群文件回填。
     * chat_type/group 与 content_type 走 im_message 现有索引；再用 ext_data LIKE 排除无附件地址的脏数据。
     */
    @Select("""
        SELECT * FROM im_message
        WHERE session_id = #{sessionId}
          AND del_flag = '0'
          AND chat_type = 'group'
          AND content_type IN ('1', '2', '4')
          AND ext_data LIKE '%"fileUrl"%'
        ORDER BY send_time ASC, create_time ASC
        """)
    List<ImMessagePO> selectFileMessagesBySessionId(@Param("sessionId") String sessionId);

    /**
     * 分页查询群附件消息（未绑定群文件夹的群直接以聊天记录充当群文件）。
     * <p>keyword 匹配 ext_data（其中包含 fileName/fileUrl），为空表示不过滤；
     * 排序用 send_time 倒序，最新文件排在最前，与文件管理列表口径一致。
     */
    @Select("""
        SELECT * FROM im_message
        WHERE session_id = #{sessionId}
          AND del_flag = '0'
          AND chat_type = 'group'
          AND content_type IN ('1', '2', '4')
          AND ext_data LIKE '%"fileUrl"%'
          AND (#{keyword} IS NULL OR ext_data ILIKE ('%' || #{keyword} || '%'))
        ORDER BY send_time DESC, create_time DESC
        LIMIT #{limit} OFFSET #{offset}
        """)
    List<ImMessagePO> selectFileMessagesBySessionIdPage(@Param("sessionId") String sessionId,
                                                        @Param("keyword") String keyword,
                                                        @Param("offset") int offset,
                                                        @Param("limit") int limit);

    /**
     * 群附件消息总数（与分页查询同条件）。
     */
    @Select("""
        SELECT COUNT(*) FROM im_message
        WHERE session_id = #{sessionId}
          AND del_flag = '0'
          AND chat_type = 'group'
          AND content_type IN ('1', '2', '4')
          AND ext_data LIKE '%"fileUrl"%'
          AND (#{keyword} IS NULL OR ext_data ILIKE ('%' || #{keyword} || '%'))
        """)
    long countFileMessagesBySessionId(@Param("sessionId") String sessionId,
                                      @Param("keyword") String keyword);

    /**
     * P1-5：关键词搜索（文本类消息；ILIKE）
     * keywordPattern 由调用方拼好，如 %foo%
     */
    List<ImMessagePO> selectSearch(@Param("userId") String userId,
                                   @Param("viewerId") String viewerId,
                                   @Param("sessionId") String sessionId,
                                   @Param("keyword") String keyword,
                                   @Param("fromUserId") String fromUserId,
                                   @Param("startTime") java.time.LocalDateTime startTime,
                                   @Param("endTime") java.time.LocalDateTime endTime,
                                   @Param("limit") int limit,
                                   @Param("offset") int offset);

    /**
     * P1-5：关键词搜索总数（与 selectSearch 同条件）
     */
    long countSearch(@Param("userId") String userId,
                     @Param("viewerId") String viewerId,
                     @Param("sessionId") String sessionId,
                     @Param("keyword") String keyword,
                     @Param("fromUserId") String fromUserId,
                     @Param("startTime") java.time.LocalDateTime startTime,
                     @Param("endTime") java.time.LocalDateTime endTime);
}
