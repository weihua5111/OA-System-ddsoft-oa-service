package org.flowengine.im.dto;

/**
 * Sync request DTO
 *
 * @author 陈伟华
 * @date 2026-05-10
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
