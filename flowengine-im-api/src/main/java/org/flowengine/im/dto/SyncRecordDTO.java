package org.flowengine.im.dto;

import java.time.LocalDateTime;

/**
 * Synchronization record DTO
 *
 */
public record SyncRecordDTO(
    Long syncId,
    Long userId,
    String deviceId,
    String sessionType,
    String lastSyncMsgId,
    LocalDateTime lastSyncTime,
    String syncStatus,
    String syncType,
    String syncData,
    String errorMessage,
    LocalDateTime createTime
) {
}
