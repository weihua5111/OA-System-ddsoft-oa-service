package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 聊天消息响应 DTO（结构化实时协议，非 LayIM）
 *
 * @author ChenWeihua
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageDTO {
    private String msgId;
    /** P2-17新增：会话级序列号，用于保证消息顺序和缺口检测 */
    private Long conversationSeq;
    private String fromId;
    private String fromUsername;
    private String fromUserPhoto;
    private String toUserId;
    private String toUserName;
    private String msgSourceId;
    private String type;
    private String content;
    private String contentType;
    private String url;
    private String fileUrl;
    private String fileName;
    private Long fileSize;
    /** 语音/视频时长（秒），来自 ext_data.duration */
    private Integer duration;
    private Long timestamp;  // 前端期望毫秒时间戳
    private LocalDateTime sendTime;  // 数据库时间
    private Integer readState;
    private Integer msgReceiveType;
    private Integer msgSourceType;
    private String isShow;
    private String username;
    private String avatar;
    private boolean mine;
    private LocalDateTime createDate;
    /**
     * 被回复的消息ID（用于消息引用/回复功能）
     */
    private String replyMsgId;
    /**
     * 被回复的消息内容摘要（用于消息引用/回复功能）
     */
    private String replyContent;
    /**
     * 完整回复引用信息（支持嵌套回复）
     */
    private Object replyInfo;
    /**
     * 是否已撤回
     */
    private String isWithdrawn;

    // ====== fromId 显式访问器（避免 Windows 下 Lombok 与 getFromid 冲突） ======
    public String getFromId() {
        return fromId;
    }

    public void setFromId(String fromId) {
        this.fromId = fromId;
    }
}
