package org.flowengine.im.application.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 监控会话 DTO
 * 用于返回监控会话信息
 *
 * @author 陈伟华
 */
@Data
public class MonitoringSessionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;

    private String userId;

    private String targetUserId;

    private String targetUserName;

    private String targetUserAvatar;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime lastMessageTime;

    private LocalDateTime expireTime;

    private String remark;
}
