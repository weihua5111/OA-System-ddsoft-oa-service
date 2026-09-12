package org.flowengine.infrastructure.im.layim.msg.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * LayIM消息DTO - 兼容前端数据结构
 * P2-14: 前端已迁移到V2，此类不再使用
 * @note 支持多种消息类型，包括好友消息、群组消息、系统消息等
 * @deprecated 前端已迁移到 /fe/im/* 接口
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Deprecated
public class Message implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 消息ID */
    private String msgId;

    /** 发送者用户ID */
    private String fromId;

    /** 发送者用户名 */
    private String username;

    /** 发送者头像 */
    private String avatar;

    /** 消息内容 */
    private String content;

    /** 消息类型: 0-系统消息 1-用户消息 */
    private Integer type;

    /** 接收者ID */
    private String toId;

    /** 时间戳（毫秒） */
    private Long timestamp;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 是否系统消息 */
    private Boolean isSystem;

    /** 来源（Web/iOS/Android） */
    private String source;

    /** 扩展字段（JSON） */
    private String ext;
}
