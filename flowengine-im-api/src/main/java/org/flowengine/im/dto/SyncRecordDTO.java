package org.flowengine.im.dto;

import java.time.LocalDateTime;

/**
 * Synchronization record DTO
 *
 * @author 陈伟华
 * @date 2026-05-10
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
