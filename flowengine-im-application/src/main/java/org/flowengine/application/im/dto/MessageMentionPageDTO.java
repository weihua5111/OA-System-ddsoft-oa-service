package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261106-chenweihua：「提及我的消息」分页结果（GET /fe/im/message/mention/list）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageMentionPageDTO {
    private long totalCount;
    private int page;
    private int pageSize;
    private boolean onlyUnread;
    private List<MentionItemDTO> results;

    /**
     * 提及条目：消息本体仍是 MessageDTO 原样结构，提及元数据独立承载，
     * 避免把「某条提及是否已读」这类 per-user 状态混进全局消息模型。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MentionItemDTO {
        private String mentionId;
        /** USER=@某人，ALL=@所有人 */
        private String mentionType;
        /** 0=未读，1=已读 */
        private String readState;
        private LocalDateTime mentionTime;
        /**
         * 会话定位三件套：「提及我的消息」是跨会话的全局列表，点一条要能跳回它所在的会话。
         * 群聊消息的 im_message.to_user_id 为空（群 ID 是十六进制串，落不进 bigint 列），
         * 所以这里用提及行自带的 session_id / group_id / chat_type 定位，不去猜消息字段。
         */
        private String sessionId;
        private String groupId;
        private String chatType;
        private MessageDTO message;
    }
}
