package org.flowengine.im.application.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 监控操作 DTO
 * 用于返回监控操作结果
 *
 * @author 陈伟华
 */
@Data
public class MonitoringOperationDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;

    private String userId;

    private String targetUserId;

    private String targetUserName;

    private String targetUserAvatar;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime expireTime;

    private boolean success;

    private String message;

    public static MonitoringOperationDTO success(String userId, String targetUserId, String targetUserName, String targetUserAvatar) {
        MonitoringOperationDTO dto = new MonitoringOperationDTO();
        dto.setUserId(userId);
        dto.setTargetUserId(targetUserId);
        dto.setTargetUserName(targetUserName);
        dto.setTargetUserAvatar(targetUserAvatar);
        dto.setSuccess(true);
        dto.setMessage("操作成功");
        dto.setCreateTime(LocalDateTime.now());
        return dto;
    }

    public static MonitoringOperationDTO fail(String message) {
        MonitoringOperationDTO dto = new MonitoringOperationDTO();
        dto.setSuccess(false);
        dto.setMessage(message);
        return dto;
    }
}
