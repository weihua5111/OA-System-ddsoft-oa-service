package org.flowengine.im.dto;

/**
 * Sync request DTO
 *
 */
public record SyncRequestDTO(
    Long userId,
    String deviceId,
    String sessionType,
    String lastSyncMsgId,
    String syncType,
    String syncData
) {
}
