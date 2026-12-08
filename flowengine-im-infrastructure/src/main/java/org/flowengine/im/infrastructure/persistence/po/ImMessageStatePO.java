package org.flowengine.im.infrastructure.persistence.po;


import org.flowengine.im.domain.model.row.ImMessageState;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P0-1: 消息状态持久化对象
 * <p>
 * 对应数据库表 im_message_state
 *
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImMessageStatePO implements ImMessageState {

    /**
     * 主键ID
     */
    private String id;

    /**
     * 消息ID
     */
    private String msgId;

    /**
     * 状态类型
     * SENDING - 发送中
     * SENT - 已发送
     * DELIVERED - 已送达
     * READ - 已读
     */
    private String state;

    /**
     * 状态时间
     */
    private LocalDateTime stateTime;

    /**
     * 设备ID（可选）
     */
    private String deviceId;

    /**
     * 用户ID（可选）
     */
    private Long userId;

    /**
     * 实例ID（多实例部署时记录）
     */
    private String instanceId;

    /**
     * 扩展数据（JSON格式）
     */
    private String extraData;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
