package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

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
    /**
     * 20261109-chenweihua：群消息所属群ID（单聊为 null）。
     * 群消息的 to_user_id 在库里为 NULL、会话ID即群ID；前端历史消息归一化只认 groupId，
     * 缺这个字段时会退化成用发送人ID当群ID，进而请求群成员接口拿到「您不是该群成员」。
     */
    private String groupId;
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
    /**
     * 20261106-chenweihua：被@用户 ID 列表（仅群聊有值）。
     * 「是否@到我」由接收端用自身 ID 比对得出，服务端不写 per-recipient 字段：
     * 群消息推送体是一次构造、多端广播，无法在共享载荷里表达"对某个接收者的判定"。
     */
    private List<String> atUserIds;
    /** 20261106-chenweihua：是否@所有人 */
    private Boolean atAll;

    // ====== fromId 显式访问器（避免 Windows 下 Lombok 与 getFromid 冲突） ======
    public String getFromId() {
        return fromId;
    }

    public void setFromId(String fromId) {
        this.fromId = fromId;
    }
}
