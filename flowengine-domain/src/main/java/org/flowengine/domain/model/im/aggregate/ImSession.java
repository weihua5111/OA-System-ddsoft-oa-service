package org.flowengine.domain.model.im.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM会话实体
 * 管理用户之间的单聊会话
 *
 * @author 陈伟华
 * @since JDK 25
 * @note 20260409-AI优化：移除 MyBatis-Plus 注解，保持领域模型纯净
 */
@Data
public class ImSession implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 会话ID */
    private String id;

    /** 会话类型: single-单聊 group-群聊 */
    private String sessionType;

    /** 会话名称(群聊时使用) */
    private String sessionName;

    /** 会话头像(群聊时使用) */
    private String avatar;

    /** 会话所有者用户ID */
    private Long ownerId;

    /** 对方用户ID(单聊时使用) */
    private Long targetUserId;

    /** 群组ID(群聊时使用) */
    private String groupId;

    /** 最后一条消息ID */
    private String lastMessageId;

    /** 最后一条消息内容 */
    private String lastMessageContent;

    /** 最后一条消息类型 */
    private String lastMessageType;

    /** 最后消息时间 */
    private LocalDateTime lastMessageTime;

    /** 未读消息数量 */
    private Integer unreadCount;

    /** 会话置顶: 0-否 1-是 */
    private String isTop;

    /** 会话免打扰: 0-否 1-是 */
    private String isMuted;

    /** 会话状态: 0-正常 1-隐藏 */
    private String status;

    /** 会话扩展信息(JSON格式) */
    private String extData;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    private String delFlag;

    /** 备注 */
    private String remark;
}
