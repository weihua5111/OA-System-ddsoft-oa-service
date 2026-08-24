package org.flowengine.im.application.dto;

import lombok.Data;
import java.util.List;

/**
 * 云同步请求DTO
 */
@Data
public class CloudSyncRequestDTO {
    private String userId;
    private String deviceId;
    private String sessionId;
    private String sessionType;
    private String lastMsgId;
    private List<String> messageIds;
    private List<String> attachmentIds;

    public CloudSyncRequestDTO() {
    }

    public CloudSyncRequestDTO(String userId, String deviceId, String sessionId, String sessionType,
                               String lastMsgId, List<String> messageIds, List<String> attachmentIds) {
        this.userId = userId;
        this.deviceId = deviceId;
        this.sessionId = sessionId;
        this.sessionType = sessionType;
        this.lastMsgId = lastMsgId;
        this.messageIds = messageIds;
        this.attachmentIds = attachmentIds;
    }
}
