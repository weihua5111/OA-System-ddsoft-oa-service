package org.flowengine.im.application.dto;

import lombok.Data;
import java.util.List;

/**
 * 云同步响应DTO
 */
@Data
public class CloudSyncResponseDTO {
    private boolean success;
    private List<Object> messages;
    private int uploadedCount;
    private int downloadedCount;
    private String lastMsgId;
    private String message;

    public CloudSyncResponseDTO() {
    }

    public CloudSyncResponseDTO(boolean success, List<Object> messages, int uploadedCount,
                                int downloadedCount, String lastMsgId, String message) {
        this.success = success;
        this.messages = messages;
        this.uploadedCount = uploadedCount;
        this.downloadedCount = downloadedCount;
        this.lastMsgId = lastMsgId;
        this.message = message;
    }

    public static CloudSyncResponseDTO success(List<Object> messages, int uploadedCount,
                                               int downloadedCount, String lastMsgId) {
        return new CloudSyncResponseDTO(true, messages, uploadedCount, downloadedCount, lastMsgId, null);
    }

    public static CloudSyncResponseDTO fail(String message) {
        return new CloudSyncResponseDTO(false, List.of(), 0, 0, null, message);
    }

    public boolean success() {
        return success;
    }

    public List<Object> messages() {
        return messages;
    }

    public int uploadedCount() {
        return uploadedCount;
    }

    public int downloadedCount() {
        return downloadedCount;
    }

    public String lastMsgId() {
        return lastMsgId;
    }

    public String message() {
        return message;
    }
}
